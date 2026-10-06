# Running the Cambium tooling from source (F5 self-hosting)

This guide gets a contributor to a **runtime Eclipse with the Cambium tooling loaded from this
repository** — the nature, incremental builder + markers/quick-fixes, the authoring wizards, and the
Lineage view — so you can set a breakpoint, launch, and exercise the plug-in against a scratch project.

Two committed artifacts do the heavy lifting, both under [`releng/self-hosting/`](../releng/self-hosting):

| File | What it is |
|------|-----------|
| `cambium.target` | A **target-platform definition** pinning the Eclipse platform + EMF SDK to the **same 2025-09 release** the Tycho releng build resolves against (`releng/pom.xml` → `eclipse.p2.repo`), so a source launch behaves like the shipped feature. You then hand-add a Directory location per built module. |
| `Cambium Tooling.launch` | An **Eclipse Application** (runtime-workbench) launch configuration. It starts a second Eclipse containing the platform, the EMF SDK, and the Cambium tooling bundles. Clears its workspace each run (a clean-room launch). |
| `cambium-maven.target` | Same platform + EMF SDK, but pulls **every Cambium bundle (plus `org.slf4j`) into the target by Maven coordinate** from your local Maven repo via the m2e-PDE *Maven* location — no per-module Directory clicks. See *Faster iteration* below. |
| `Cambium Tooling (hot).launch` | A **hot** variant of the launch that **keeps** its scratch workspace between runs (your test project + editors survive a relaunch) and validates the plug-in set before starting. See *Faster iteration* below. |

> **Four files, and this table is all of them.** It used to list four of the *seven* the directory then
> held, and the one it omitted — a Maven-location variant pinned to Eclipse 2024-06 — sat a release
> behind for several releases with nobody looking at it, because nothing pointed at it. Three files are
> gone since: both 2024-06 targets, because Cambium supports Eclipse **2025-09** only and a committed
> target platform for an unsupported release is an invitation to develop against it; and
> `cambium-2025-09.target`, which was **byte-identical to `cambium.target`**, down to the same
> `<target name>`, so PDE offered two targets with one name and nothing to choose between them.
>
> **One target per job is the rule the deletions leave behind:** `cambium.target` for Directory
> locations, `cambium-maven.target` for Maven coordinates, both on 2025-09. A copy under a
> version-stamped name is how the first one goes stale while the second is the one people open —
> that is the whole story of the 2024-06 Maven variant, and the reason not to keep a spare.
> `java tools/ReleaseGate.java` checks every `.target` in here and `mvn -Pbump` writes every one, both
> by walking the directory rather than by naming files, so a file added later is covered by both
> without an edit; a row here is the third place that stops it from being invisible.

## Prerequisites

- **JDK 17+** (the whole reactor compiles with `--release 17`).
- An Eclipse **2025-09** *for RCP and RAP Developers* (or any 2025-09 with **PDE** + the **EMF SDK**);
  PDE provides the target-platform editor and the Eclipse Application launcher.
- **m2e** (Eclipse Maven integration) to import the reactor.
- One command-line Maven build (below) — this repo's plug-ins build with `maven-bundle-plugin`, so a
  build is what produces the OSGi manifest the launch consumes (see *Why a build first?* below).

## One-time setup

**1. Build + install the OSGi bundles once (from the repo root):**

```bash
mvn -Peclipse-ui install
```

This compiles `emodel-tools-core` and `com.humanfactor.emf.emodel.ui`, generates each bundle's
`META-INF/MANIFEST.MF`, and installs the jars to your local Maven repository. Each module's
`target/` now holds a **complete OSGi bundle** (manifest + `plugin.xml` + resources + classes).

**2. Import the reactor into Eclipse:** *File ▸ Import ▸ Existing Maven Projects*, pick the repo root,
finish. The modules import as Java/Maven projects (m2e), including `com.humanfactor.emf.emodel.ui`.

**3. Set the target platform:** open
[`releng/self-hosting/cambium.target`](../releng/self-hosting/cambium.target) and click **Set as
Active Target Platform** (top-right of the editor). Eclipse resolves the platform + EMF SDK from
`download.eclipse.org/releases/2025-09/` — the first resolve downloads, later launches are cached.

In the same target editor, **add the two built tooling bundles** so the runtime Eclipse can load them:
*Add… ▸ Directory ▸* point at `com.humanfactor.emf.emodel.ui/target`, finish; repeat for
`emodel-tools-core/target`. (A Directory location contributes any bundle jars it finds; the `-sources`
jars alongside are harmless.) **Apply and Close.**

**4. Import the launch configuration:** *Run ▸ Run Configurations… ▸* right-click **Eclipse
Application ▸ Import…*, or simply *File ▸ Import ▸ Run/Debug ▸ Launch Configurations* and select
[`releng/self-hosting/Cambium Tooling.launch`](../releng/self-hosting/Cambium%20Tooling.launch).

## Launch

Select **Cambium Tooling** under *Run ▸ Run Configurations… ▸ Eclipse Application* and press **Run**
(or **Debug** to hit breakpoints). A second Eclipse starts with the tooling installed. Verify:

- *File ▸ New ▸ Other… ▸ **Cambium*** lists the five wizards (EModel Project, Version, Migrator,
  Freeze-and-Bump, Adopt).
- *Window ▸ Show View ▸ Other… ▸ Cambium ▸ **Cambium Lineage*** opens the dashboard.
- Create an **EModel Project** (or run the *Adopt and evolve…* cheat sheet) and confirm the builder
  reports markers and offers the quick-fixes.

The launch uses `automaticAdd=true` + `default=true`, so it includes every enabled target bundle
(platform, EMF, and the two Cambium bundles you added in step 3) — you don't maintain a plug-in list.

## Iterating

Because the plug-ins build with `maven-bundle-plugin` (not PDE), the reliable edit loop rebuilds the
bundle and relaunches:

```bash
# after editing Java or plugin.xml, rebuild just the tooling (offline, quick):
mvn -Peclipse-ui -o -pl com.humanfactor.emf.emodel.ui -am -DskipTests install
```

Then relaunch **Cambium Tooling**. In **Debug** mode, pure-Java edits within a running session are
hot-swapped by the JVM; changes to `plugin.xml`, `plugin.properties`, or `messages.properties` (the
`META-INF`/extension wiring) always need the rebuild + relaunch above.

## Faster iteration: the Maven-location target + hot launch

Two extra committed artifacts remove the manual steps and keep more state between runs. They are
alternatives to steps 3–4 above, not replacements for the one-time `mvn -Peclipse-ui install`.

**`cambium-maven.target` — pull the bundles in by Maven coordinate.** Instead of *Add… ▸ Directory*
once per module, this target uses the **m2e-PDE *Maven* location** (`org.eclipse.m2e.pde.target`) to
resolve every Cambium bundle — the two tooling bundles, the five runtime framework bundles, and
`org.slf4j` — straight from your **local Maven repo** by GAV. Open it and **Set as Active Target
Platform**. Requirements:

- the **m2e-PDE integration** (ships with the *Eclipse for RCP and RAP Developers* package; otherwise
  install *"PDE Maven target"* / `org.eclipse.m2e.pde`), and
- the bundles present in `~/.m2` — i.e. you have run `mvn -Peclipse-ui install` at least once.

It includes the **runtime framework bundles + `org.slf4j`** on purpose: the `cambium.target` set runs
the nature/builder/wizards/view, but **Write Evolution** and **Batch Upgrade** launch a JVM whose
classpath is assembled from `Platform.getBundle("com.humanfactor.emf.emodel")` &c., so those bundles
must be installed to exercise those features — and they import `org.slf4j`, which the platform and EMF
SDK do not provide.

> ⚠️ **Version-pinning gotcha — don't use this target while bumping the version.** A Maven location
> pins **exact** versions; it cannot interpolate `${revision}`. The `<version>`s in the file are frozen
> at `1.6.0-SNAPSHOT`. If you bump `release.version` (say to `3.8.0`) and forget to hand-edit every
> `<version>` here, the target keeps resolving the **old `1.6.0-SNAPSHOT`** bundles — so Eclipse runs
> **stale tooling no matter how often you `mvn install`**, and any project it scaffolds references the
> pinned `1.6.0-SNAPSHOT` (symptom: *"Could not find artifact …:jar:1.6.0-SNAPSHOT"* in the generated
> reactor). **If you are actively bumping the version, use `cambium.target` instead** — its Directory
> locations point at each module's `target/` and are version-agnostic, so they always load whatever you
> just built. Reserve `cambium-maven.target` for pinning a fixed release. When you do bump, keep every
> `<version>` in this file in lockstep with `release.version` **by hand** (the `bump` profile edits the
> poms, not this target).

**`Cambium Tooling (hot).launch` — keep your scratch project between runs.** Same runtime workbench,
but `clearws=false` (the base launch clears its workspace each run), its own
`runtime-Cambium-hot` location (so the clean launch never wipes it), and `automaticValidate=true`
(a missing/broken bundle is reported before launch, not at runtime). Import it the same way as the
base launch and run it in **Debug**.

### The edit loops, fastest first

| You changed… | Do this |
|---|---|
| a **method body** | nothing — run in **Debug**, the JVM hot-swaps it live |
| **Java structure** (new class/method/field), `plugin.xml`, `*.properties`, icons | `mvn -Peclipse-ui -o -pl com.humanfactor.emf.emodel.ui -am -DskipTests install`, then **relaunch** |

The middle rebuild is needed because the Maven location loads the **built jar** from `~/.m2`.

### Optional: zero-rebuild source iteration

To drop even the `install` for structural edits, load the UI bundle from **JDT's incremental output**
instead of a jar. After one `mvn -Peclipse-ui -o process-classes`, `com.humanfactor.emf.emodel.ui/target/classes/`
is a valid bundle root (generated `META-INF/MANIFEST.MF` + `plugin.xml` + resources). In the target
editor, replace the UI entry of the **Maven** location with a **Directory** location pointing at the
parent of that `target/classes` (repeat for `emodel-tools-core`). m2e/JDT then compiles edits straight
into `target/classes`, and a **relaunch** (no Maven) picks them up; in **Debug**, method-body edits
still hot-swap with no relaunch at all. This is the finickier end of the spectrum (it mixes a Directory
bundle root with the Maven-resolved rest) — most contributions are fine with the `-o … install` loop.

## Why a build first? (the layout note)

This module deliberately builds as a **Maven** artifact, not a PDE project: `maven-bundle-plugin`
*generates* `META-INF/MANIFEST.MF` into `target/` from the bnd instructions in
`com.humanfactor.emf.emodel.ui/pom.xml`, and `plugin.xml`, `plugin.properties`, `icons/`,
`cheatsheets/`, and `contexts.xml` live under `src/main/resources/` (copied into `target/classes/` at
build time). PDE, by contrast, expects a hand-maintained manifest and `plugin.xml` at the *project
root*. Rather than duplicate and risk drift between the two, the source launch consumes the **built**
bundle from `target/` — hence the one-time `mvn -Peclipse-ui install` and the Directory locations in
the target. This keeps a single source of truth (the pom's bnd instructions) for the manifest.

### Advanced: true PDE hot self-hosting

If you want the UI module to load as a **workspace** plug-in (JDT compiling straight into the runtime,
no per-change Maven rebuild), give PDE a bundle root it recognizes: after `mvn -Peclipse-ui
process-classes`, `com.humanfactor.emf.emodel.ui/target/classes/` is a valid bundle root (manifest +
`plugin.xml` + resources). Point a PDE bundle at it (Target editor *Add… ▸ Directory ▸* the parent of
`target/classes`, or convert with the *Plug-in from existing JAR archives* wizard). This is optional
and finickier than the build-and-relaunch loop above; most contributions don't need it.

## Changing the target Eclipse

Bump the release in **both** places together so source and CI agree: the `<repository location=…>` in
`cambium.target` and `eclipse.p2.repo` in `releng/pom.xml`.
