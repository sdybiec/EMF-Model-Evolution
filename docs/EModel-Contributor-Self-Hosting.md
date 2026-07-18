# Running the Cambium tooling from source (F5 self-hosting)

This guide gets a contributor to a **runtime Eclipse with the Cambium tooling loaded from this
repository** — the nature, incremental builder + markers/quick-fixes, the authoring wizards, and the
Lineage view — so you can set a breakpoint, launch, and exercise the plug-in against a scratch project.

Two committed artifacts do the heavy lifting, both under [`releng/self-hosting/`](../releng/self-hosting):

| File | What it is |
|------|-----------|
| `cambium.target` | A **target-platform definition** pinning the Eclipse platform + EMF SDK to the **same 2024-06 release** the Tycho releng build resolves against (`releng/pom.xml` → `eclipse.p2.repo`), so a source launch behaves like the shipped feature. |
| `Cambium Tooling.launch` | An **Eclipse Application** (runtime-workbench) launch configuration. It starts a second Eclipse containing the platform, the EMF SDK, and the Cambium tooling bundles. |

## Prerequisites

- **JDK 17+** (the whole reactor compiles with `--release 17`).
- An Eclipse **2024-06** *for RCP and RAP Developers* (or any 2024-06 with **PDE** + the **EMF SDK**);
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
`download.eclipse.org/releases/2024-06/` — the first resolve downloads, later launches are cached.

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
