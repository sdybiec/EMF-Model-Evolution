# `emf-p2-mirror`

Compile-and-package **Maven-installable EMF runtime artifacts** by mirroring
pinned EMF bundles from the Eclipse **p2** release repository into a flat-file,
Maven-Central-shaped local repository — with curated POMs — plus an **offline
smoke verification** that resolves against it.

The tooling is two **dependency-free JDK 11 single-file programs**
([`Mirror.java`](Mirror.java), [`Verify.java`](Verify.java)) that run on any OS
with a JDK — no `bash`, `curl`, `unzip`, or even Maven required for the core
flow. (An earlier Linux-only `mirror.sh`/`verify.sh` pair has been replaced.)

## Why

The newest EMF builds are published only to the Eclipse **p2** update site
(`download.eclipse.org/modeling/emf/...`), *not* to Maven Central. Central lags
by several releases (e.g. this project otherwise pins `org.eclipse.emf.ecore`
`2.35.0`, while p2 release `2.46.0` ships `2.42.0`). A plain Maven build can't
consume p2 bundles directly. This module bridges the gap: it turns the p2 bundle
jars into ordinary `org.eclipse.emf:*` Maven artifacts you can depend on.

## What it produces

For each pinned bundle (see [`bundles.tsv`](bundles.tsv)) a Central-style entry:

```
repository/org/eclipse/emf/org.eclipse.emf.ecore/2.42.0/
    org.eclipse.emf.ecore-2.42.0.jar      # the p2 bundle jar, unchanged
    org.eclipse.emf.ecore-2.42.0.pom      # curated POM (Central-shaped deps)
    …-2.42.0.jar.sha1 / .pom.sha1         # checksums
```

The OSGi `.v<qualifier>` is stripped so consumers use plain 3-part versions
(`2.42.0`), exactly as Maven Central does. The curated POMs reproduce the
dependency graph EMF declares in its own Central POMs (inter-EMF deps point at
the mirrored versions; the optional Eclipse Platform deps use the same version
ranges), so the artifacts drop in as replacements for the Central ones.

Pinned set (EMF p2 release `2.46.0`):

| Maven artifact (`org.eclipse.emf:…`) | Version | p2 OSGi version |
|---|---|---|
| `org.eclipse.emf.common` | 2.45.0 | `2.45.0.v20260311-1301` |
| `org.eclipse.emf.ecore` | 2.42.0 | `2.42.0.v20251210-1145` |
| `org.eclipse.emf.ecore.xmi` | 2.40.0 | `2.40.0.v20251210-1145` |
| `org.eclipse.emf.ecore.change` | 2.17.0 | `2.17.0.v20250910-1205` |
| `org.eclipse.emf.codegen` | 2.28.0 | `2.28.0.v20251210-1145` |
| `org.eclipse.emf.codegen.ecore` | 2.46.0 | `2.46.0.v20260311-1301` |

## Usage

Requires a **JDK 11+** on the `PATH`. Run from this directory:

```bash
java Release.java 2.43.0                      # ONE STEP: pin bundles.tsv to EMF 2.43.0 + mirror it (with sources)
java Mirror.java                              # download from p2 + build the flat-file repo   (needs network)
java Mirror.java --sources                    # also pull each bundle's -sources.jar, where published
java Mirror.java --manifest bundles-2025-09.tsv  # read a different bundle TSV
java Mirror.java --release 2.43.0 --manifest bundles-2025-09.tsv  # mirror from a different EMF release
java Verify.java                              # portable offline smoke test                   (no network, no Maven)
java Verify.java --maven                      # also run the Maven-resolution smoke, if mvn is installed
```

`Mirror.java` is the only step that touches the network (it fetches from
`download.eclipse.org`, honouring `HTTPS_PROXY`/`NO_PROXY` and the JVM
truststore, with retry/backoff). Everything downstream is offline. Java's
single-file source launcher compiles each program in memory, so there is no
separate build step.

### Running from Eclipse

This folder is **not** a reactor module (it's standalone tooling), so it ships
its own Eclipse project metadata so the IDE will compile and run the tools:

1. **Import once:** *File → Import… → General → Existing Projects into Workspace*,
   select the `emf-p2-mirror` folder, Finish. (The top-level Maven import skips
   this folder because it isn't a `<module>`.) Eclipse now compiles `Mirror.java`
   `Verify.java`, `BundlesTsvBuilder.java`, and `Release.java` as a plain Java project.
2. **Run:** committed launch configurations appear under *Run → Run
   Configurations… → Java Application*:
   - **Mirror** — download + build the flat-file repo (needs network).
   - **Verify** — offline smoke test.
   - **Verify (with Maven check)** — adds `--maven` (needs `mvn` on the PATH;
     degrades to a "skipped" note if absent).
   - **BundlesTsvBuilder** — repin `bundles.tsv` onto Eclipse 2025-09 (needs
     network); prints the new tsv to the Console. Edit its *Program arguments* to
     target another `--repo` / `--emf-release`, add `--emit-deps` / `--list`, or
     `-o <file>` to write the output to a file instead of the Console.
   - **BundlesTsvBuilder (self-test)** — offline assertions, a safe first run.
   - **Release** — one-step build of a mirror for an EMF release (needs network);
     edit its *Program arguments* to set the version (sample `2.43.0`).

   Or right-click a `*.launch` file → *Run As*. Each launch sets the working
   directory to the project root so `bundles.tsv` resolves.

The `.project` / `.classpath` / `*.launch` files are committed; Eclipse's `bin/`
output is git-ignored. Other IDEs (IntelliJ, VS Code) can open the folder as a
plain Java project or just run `Mirror`/`Verify` `main` directly.

### Two ways to consume the mirror

1. **As a repository** (non-offline builds) — point at the flat-file repo:
   ```xml
   <repository>
     <id>emf-p2-mirror</id>
     <url>file:///path/to/emf-p2-mirror/repository</url>
   </repository>
   ```
2. **Installed into a local cache** (offline builds) — copy
   `repository/org/eclipse/emf/*` into `~/.m2/repository/org/eclipse/emf/`
   (this is exactly what `java Verify.java --maven` does). Maven's offline mode
   does not read remote repositories — even `file://` ones — so offline
   resolution requires the artifacts to live in the local repository.

Then depend on them normally:

```xml
<dependency>
  <groupId>org.eclipse.emf</groupId>
  <artifactId>org.eclipse.emf.ecore</artifactId>
  <version>2.42.0</version>
</dependency>
```

## Verification

`java Verify.java` runs two **portable, Maven-free** checks:

1. **Structural + POM consistency** — every pinned GAV has a jar + pom +
   checksums, the recorded SHA-1 matches the jar, and every inter-EMF dependency
   each POM declares resolves to a version present in the mirror.
2. **Runtime smoke** — a class loader over the mirrored `common` / `ecore` /
   `ecore.xmi` jars initialises `EcorePackage`, creates and mutates a model
   element, and links the XMI resource factory.

With `--maven` it additionally installs the mirror into the local cache and runs
[`smoke/`](smoke) — a tiny standalone Maven project (deliberately **not** in the
main reactor) — with `mvn -o`, which builds a dynamic metamodel and round-trips
it through XMI. That proves the curated POMs resolve. It is **skipped with a
note** if no `mvn`/`mvn.cmd` is on the `PATH`, so the default flow stays
portable. Because the pinned versions are not on Maven Central, a green run is
proof the mirror supplied them.

## Configuration knobs

All overridable via environment variables:

| Var | Default | Meaning |
|---|---|---|
| `P2_RELEASE` | `2.46.0` | Eclipse EMF p2 release the default source URL points at (overridable by `--release`) |
| `P2_BASE` | `…/builds/release/${P2_RELEASE}/plugins` | **default** p2 `plugins/` base URL; a bundle can override it via the `bundles.tsv` 4th column |
| `REPO_DIR` | `./repository` | output flat-file repo |
| `DOWNLOAD_DIR` | `./downloads` | jar download cache |
| `LOCAL_CACHE` | `~/.m2/repository` | local repo `--maven` verify installs into |
| `MIRROR_HOME` | auto-detected | module dir holding `bundles.tsv` (else CWD or `./emf-p2-mirror`) |
| `HTTPS_PROXY` / `HTTP_PROXY` / `NO_PROXY` | — | curl-style proxy for the download step |

`Mirror.java` also takes command-line options (`java Mirror.java --help` lists them):

- `--release <version>` — the EMF p2 release the default source URL points at
  (`.../builds/release/<version>/plugins`), default `2.46.0`, e.g. `--release 2.43.0` for the EMF that ships
  in Eclipse 2025-09. Overrides `P2_RELEASE`; `P2_BASE` (whole URL) and a `bundles.tsv` 4th column still win.
  Pair it with a `--manifest` repinned to that release (see [re-basing](#re-basing-bundlestsv-onto-another-eclipse--emf-release)).
- `--manifest <file>` — read a bundle TSV other than the default `bundles.tsv` (absolute, or relative to the
  current directory), e.g. to keep a per-release `bundles-2025-09.tsv` alongside the default. When given,
  outputs anchor at `MIRROR_HOME` if set, otherwise at the manifest's own directory, so a stand-alone
  manifest works without a `bundles.tsv` present.
- `--sources` — also mirror each bundle's source bundle as a `-sources.jar` classifier artifact beside the
  main jar (where the p2 site publishes one), so IDEs can attach sources.

### One step: build a mirror for an EMF release

The two-step "pin then mirror" flow above is common enough to have a wrapper. **`Release.java`** does both for
a given EMF release:

```sh
java Release.java 2.43.0                # pin bundles.tsv -> bundles-2.43.0.tsv, then mirror it (with sources)
java Release.java 2.43.0 --no-sources   # same, without the -sources.jars
```

It is a thin orchestrator (same JDK-only, source-launch style) that runs, in order:

1. `BundlesTsvBuilder --emf-release <version> --repin bundles.tsv -o bundles-<version>.tsv`
2. `Mirror --release <version> --manifest bundles-<version>.tsv [--sources]`

streaming each tool's own report live and stopping if step 1 fails. The generated `bundles-<version>.tsv`
is left beside `bundles.tsv` for review/reuse. Satellite rows on their own sites are mirrored at their
existing pins (step 1's repin only touches rows served by the release site — re-pin those per-site if
needed). Then `java Verify.java` as usual.

### Re-basing `bundles.tsv` onto another Eclipse / EMF release

Rather than hand-reading `artifacts.jar`, **`BundlesTsvBuilder.java`** reads a p2 repo's metadata and
emits the exact versions for a target release (same zero-dependency, source-launch style as `Mirror.java`;
JDK 11+). It handles both a **simple** repo (EMF's own release site, with a flat `plugins/`) and a
**composite** repo (a SimRel train such as `releases/2025-09`, whose `compositeContent.jar` points at
child repos), following the composite to its children and keeping every unit that provides an
`osgi.bundle` artifact.

**Repin (default)** — re-emit the current `bundles.tsv` with each row's versions updated to the target
repo, *preserving all comments, grouping, and structure*. Only rows served from the target repo are
touched; a satellite row pinned to its own 4th-column site is left as-is and reported (repin those with a
second run against that site). Output is the new tsv on **stdout** (redirect it, or use `-o <file>`); the
change report is on **stderr**. It never edits the file in place — review the diff, then replace and re-run
`java Mirror.java`:

```sh
# Target the Eclipse 2025-09 (4.37) train:
java BundlesTsvBuilder.java --repo https://download.eclipse.org/releases/2025-09/ \
     --repin bundles.tsv > bundles-2025-09.tsv
# ...review the diff and the stderr report, then:
mv bundles-2025-09.tsv bundles.tsv && java Mirror.java

# Or pin an EMF point-release from EMF's own (simple) site:
java BundlesTsvBuilder.java --emf-release 2.46.0 --repin bundles.tsv > bundles.tsv
```

**Emit-deps** — `--emit-deps` closes the other hand-curated gap: the dependency **ranges** in
`Mirror.depsFor`. It reads each mirrored bundle's p2 `<requires>` and prints ready-to-paste
`case "<id>": …` blocks — EMF→EMF ranges use the mirrored Maven version from `bundles.tsv`
(`[<version>,3.0.0)`), Platform/JDT ranges use `Mirror.java`'s existing constants, **optionality is read
from the manifest**, and a `com.google.common` import injects the pinned Guava dependency. Repin first,
then regenerate the deps against the same repo, and paste both:

```sh
java BundlesTsvBuilder.java --repo <p2-repo> --repin bundles.tsv > bundles-new.tsv   # 1. versions
# ...review, then: mv bundles-new.tsv bundles.tsv
java BundlesTsvBuilder.java --repo <p2-repo> --emit-deps > depsfor-cases.txt          # 2. dep ranges
# ...paste the case blocks over the matching ones in Mirror.depsFor.
```

Only bundles present in the queried repo get a case (satellites on their own sites are reported and left
for a per-site run). Validated against EMF 2.46.0: 15 of the 18 core/same-site cases reproduce the
hand-curated `depsFor` exactly, and the 3 differences are the generated output being **more faithful to the
OSGi manifests** (two deps the manifest marks `resolution:=optional`, one direct-but-transitive edge). Note
that EMF's Maven Central POMs can mark optionality slightly differently than the p2 manifest, so **review the
diff** before pasting rather than replacing blind.

**List** — `--list` emits fresh rows for every discovered bundle matching `--allow`
(`org.eclipse.emf.,org.eclipse.xsd` by default; `.source`/`.tests`/`.doc`/UI excluded unless
`--include-extras`), each with the providing child repo's `plugins/` URL in the 4th column — for building a
new pinned set from scratch. `--self-test` runs offline assertions (no network).

One thing to note when repinning to a **train** like 2025-09: the versions typically go **down** (a
train ships an older EMF than the newest standalone builds this repo pins by default). Regenerate the
`Mirror.depsFor` ranges for the new set with `--emit-deps` (below) so they track the versions.

### Examples

All commands run from the `emf-p2-mirror/` directory (JDK 11+, no build needed). Stdout is the artifact
(or use `-o <file>` to write it straight to a file); the `2>` capture is the human-readable report — read it.

**1. Re-base the whole mirror onto Eclipse 2025-09 (the full bump).**
```sh
# a) versions: repin the pinned rows to the train
java BundlesTsvBuilder.java --repo https://download.eclipse.org/releases/2025-09/ \
     --repin bundles.tsv > bundles.new 2> repin.log
less repin.log && mv bundles.new bundles.tsv          # review the ~/!!/-> report, then accept

# b) dep ranges: regenerate the depsFor cases from the same train
java BundlesTsvBuilder.java --repo https://download.eclipse.org/releases/2025-09/ \
     --emit-deps > depsfor-cases.txt 2> emitdeps.log
#    paste the case blocks over the matching ones in Mirror.java's depsFor(...)

# c) mirror + verify
P2_RELEASE=2025-09 java Mirror.java && java Verify.java
```

**2. Pin an EMF point-release from EMF's own site** (a *simple* repo — the `--emf-release` shortcut):
```sh
java BundlesTsvBuilder.java --emf-release 2.46.0 --repin bundles.tsv > bundles.tsv
```

**3. Re-base a satellite that lives on its own update site.** Repin/emit-deps only touch rows served by
`--repo`; satellite rows (their own 4th-column site) are reported as skipped, so point `--repo` at that
satellite's p2 site and repin again:
```sh
# EMF Compare's own update site (a composite; the tool follows it):
java BundlesTsvBuilder.java \
     --repo https://download.eclipse.org/modeling/emf/compare/updates/releases/3.3/R202401051648/core/ \
     --repin bundles.tsv > bundles.tsv
```

**4. See what a release actually ships, without changing anything** (discovery). `--list` prints every
matching bundle with its exact version and provenance:
```sh
java BundlesTsvBuilder.java --repo https://download.eclipse.org/releases/2025-09/ --list \
  | grep -E 'emf\.(ecore|codegen|compare)\b'
# org.eclipse.emf.ecore   2.40.0.v20250803-1633   2.40.0   https://.../202509101001/plugins
```

**5. Build a brand-new pinned set from scratch** — widen the allow-list and keep everything, then curate:
```sh
java BundlesTsvBuilder.java --repo <p2-repo> --list --allow org.eclipse.emf.,org.eclipse.xsd \
     --include-extras > all-bundles.tsv
```

**6. Sanity-check the tool offline** (no network — an embedded fake composite repo):
```sh
java BundlesTsvBuilder.java --self-test        # prints ok/FAIL per assertion; exits non-zero on failure
```

**7. Behind a proxy** — same curl-style env vars as `Mirror.java`:
```sh
HTTPS_PROXY=http://proxy.corp:3128 NO_PROXY=.corp.example \
  java BundlesTsvBuilder.java --repo https://download.eclipse.org/releases/2025-09/ --repin bundles.tsv > bundles.tsv
```

The manual fallback still works: pick a release from
`https://download.eclipse.org/modeling/emf/emf/builds/release/`, read its `artifacts.jar` for the exact
`id_version` of each bundle, update [`bundles.tsv`](bundles.tsv) and `P2_RELEASE`, then re-run
`java Mirror.java`.

## Adding more bundles

`bundles.tsv` is tab-separated: `bundleId  osgiVersion  mavenVersion  [sourceBase]`. It
ships the 6 core bundles active, plus **commented, ready-to-uncomment groups** covering
the common needs beyond runtime + codegen:

| Group | Bundles | Source | State in `bundles.tsv` |
|---|---|---|---|
| 1 — Edit (headless) | `edit`, `ecore.edit`, `ecore.change.edit` | EMF-core site | pinned, uncomment |
| 2 — Importers / converters | `converter`, `importer`, `importer.ecore`, `importer.java`, `mapping.ecore2xml` | EMF-core site | pinned, uncomment |
| 4 — XSD interop | `org.eclipse.xsd`, `xsd.edit`, `mapping`, `mapping.xsd2ecore` | EMF-core site | pinned, uncomment (mapping needs Group 1) |
| 5 — Validation / Transaction | `validation`, `transaction`, `workspace` | own sites (satellite) | pinned, uncomment (+ Group 1) |
| 6 — Query | `query` (not `query.ocl`) | own site (satellite) | pinned, uncomment |
| 7 — Compare (diff/merge) | `compare` | own site (satellite) | pinned, uncomment |

- **Same-site groups (1, 2, 4)** are pinned to the EMF `2.46.0` release and their curated
  POM deps are in `Mirror.depsFor` — just uncomment the rows and re-run `java Mirror.java`.
- **Satellite groups (5, 6, 7)** live on their own update sites. Their rows carry a **4th
  column** — the p2 `plugins/` URL to fetch from — so they mirror without a second global
  site. When a bundle uses an override source, `Mirror.java` prints it (`… from <sourceBase>`).
  - **Group 7 (Compare) is pinned live** to `org.eclipse.emf.compare` `3.5.3` — the
    headless diff/merge engine from the latest 3.3.x maintenance build
    (`releases/3.3/R202401051648/core`). Its `Require-Bundle` is just `ecore` + `ecore.xmi`
    (both mirrored) and it Import-Packages Guava (pulled from Central); those curated deps
    are in `Mirror.depsFor`, so it's uncomment-and-run like 1/2/4. Only the **core** engine
    is mirrored — the `.rcp`/`.ide`/`.ui`/`.diagram` bundles pull the Platform UI tree and
    are excluded. (Compare's own p2 layout is a composite of dated builds, each split into
    `core`/`extras`; the 4th-column URL points at the `core` child's `plugins/`.)
  - **Group 5 (Validation / Transaction) is pinned live** to the latest `R202605251143`
    (May 2026) builds: `org.eclipse.emf.validation` `1.9.1`, `org.eclipse.emf.transaction`
    `1.10.0`, `org.eclipse.emf.workspace` `1.6.0` (validation and transaction on their own
    update sites, workspace alongside transaction). Curated deps are in `Mirror.depsFor`.
    These bundles **reexport EMF Edit**, so **also uncomment Group 1** (`edit`) — validation
    needs edit, transaction needs validation, workspace needs transaction. Their Platform
    deps (`core.runtime`/`resources`/`expressions`/`commands`/`filesystem`) resolve from
    Central. Only the headless core bundles are pinned; the `.ui` variants are excluded.
  - **Group 6 (Query) is pinned live** to `org.eclipse.emf.query` `1.7.0` — the core
    declarative-query engine from the last release (`R202208101410`, Aug 2022; the project
    is semi-dormant but still consumable). It only needs `ecore` (curated in
    `Mirror.depsFor`), so it's uncomment-and-run. The `.ocl` companion is **omitted** — it
    reexports `org.eclipse.ocl`, the separate MDT OCL runtime that lives outside this
    mirror's EMF scope.

UI/editor bundles (the `.ui`/editor variants) are intentionally excluded — they pull the
Eclipse Platform UI tree, which defeats the lightweight-Maven purpose.

## Notes & limits

- **Not committed:** `downloads/`, `repository/`, and `smoke/target/` are
  generated and git-ignored. The checked-in inputs are `bundles.tsv`, the two
  Java programs, and the smoke project — re-run `java Mirror.java` to reproduce
  the binary repo (needs network once).
- **Codegen transitives:** `codegen` / `codegen.ecore` require JDT
  (`org.eclipse.jdt.core`, `…launching`) and a few Platform bundles. Those *are*
  on Central; the curated POMs reference them by the same ranges EMF uses, so
  they resolve from Central/`~/.m2`. The offline smoke test covers the runtime
  trio (`common`/`ecore`/`xmi`), whose only required deps are each other.
- **Provenance:** the mirrored jars are the exact, unmodified OSGi bundles from
  the Eclipse p2 site; only a Maven POM is added alongside each.
