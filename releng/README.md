# EModel Eclipse Tooling — release engineering (Tycho)

Builds the **p2 feature + update site** for the EModel Eclipse tooling. This tree is separate from
the main (Maven-Central, `maven-bundle-plugin`) reactor on purpose: the default build stays
Central-only and portable, and this Tycho build is opt-in and runs in a Tycho-capable, networked
environment (it resolves the Eclipse platform + EMF SDK from a p2 repository).

## What it produces

- **`com.humanfactor.emf.emodel.feature`** (label + category **Cambium (EModel Tooling)**) — the IDE
  tooling feature, bundling `com.humanfactor.emf.tools` (the dependency-free engine) and
  `com.humanfactor.emf.emodel.ui` (nature, builder/markers + quick-fixes, wizards, Lineage view,
  batch-upgrade launch).
- **`com.humanfactor.emf.emodel.runtime.feature`** (label + category **Cambium (EModel Runtime)**) — the framework
  runtime feature, bundling the OSGi bundles a scaffolded project depends on at runtime:
  `com.humanfactor.emf.emodel` (core), `…evolutionbuilder`, `…evolutionbuilder.projectmap`,
  `…util.projectmap`, and `…util.projectmap.standalone`. Add this to a **project's target platform**;
  it is not needed to run the IDE tooling itself.
- **`com.humanfactor.emf.emodel.partitioning.feature`** (label **Cambium (Out-of-Core Migration)**, in the
  runtime's category; since 2.0) — `com.humanfactor.emf.emodel.partitioning`, the out-of-core driver, upgrade on
  load and the partitioner, with **Tessera** (`com.humanfactor.emf.partitioning`), the partitioning framework
  it is built on. Tessera is published to Maven Central only, so this site carries it; it imports only EMF and
  the JDK. Install it beside the runtime feature, whose bundles it uses.
- **`… .feature.source` / `… .runtime.feature.source` / `… .partitioning.feature.source`** — the matching
  **source features**, generated
  by `tycho-source-plugin:feature-source`, bundling a `<bundle>.source` bundle (the plugin's `.java`
  sources) for every plugin in each feature. Categorized alongside their binary features, so a
  developer can install **Cambium (EModel Tooling) Source** / **Cambium (EModel Runtime) Source** to
  browse and debug the framework in the IDE.
- **`com.humanfactor.emf.emodel.repository`** — a **p2 update site** categorizing the features (binary
  + source). The built repository lands in `com.humanfactor.emf.emodel.repository/target/repository/`.

## Source bundles

Each OSGi bundle module emits an **OSGi source bundle** (`<bsn>.source`, a sources jar carrying an
`Eclipse-SourceBundle` manifest header) — enabled by `skip.osgi.source=false` +
`osgi.symbolic.name` in the module and the shared `maven-source-plugin` config in the root `pom.xml`.
The releng `<dependencies>` pull these in with `classifier=sources`, so `pomDependencies=consider`
folds them into the target platform, and each feature's `feature-source` execution assembles them into
a source feature. Result: the p2 site carries `<bundle>.source_<version>.jar` for every plugin plus the
two source features.

## How the bundles get in

The plug-ins and framework bundles are built by the main reactor with `maven-bundle-plugin` (OSGi
jars). Tycho folds them into its target platform via `<pomDependencies>consider</pomDependencies>`
(see `pom.xml`) — the concrete list is the `<dependencies>` in
`com.humanfactor.emf.emodel.repository/pom.xml` — so they must be installed to the local Maven repo
first. A single `mvn -Peclipse-ui install` from the repo root installs both the runtime framework
bundles (default reactor) and the UI bundle (the `-Peclipse-ui` profile).

### The SLF4J prerequisite (EModel Runtime)

The runtime framework bundles log through **SLF4J** — a **mandatory `org.slf4j` package import** — which
the Eclipse platform and the EMF SDK do **not** provide. It is therefore an **external install-time
prerequisite**, not shipped in this repository:

- At **build** time it is folded into Tycho's target platform (the `org.slf4j:slf4j-api` entry on the
  releng parent `pom.xml`) purely so the runtime bundles resolve. Because it is not listed in any
  feature or category, it is **not published** into `target/repository/`.
- At **install** time, whoever installs the **EModel Runtime** feature must have `org.slf4j` on their
  target platform (e.g. from **Eclipse Orbit**, which publishes `org.slf4j`), plus an SLF4J **backend**
  (logback, log4j2, `slf4j-simple`, or the JUL binding) to actually emit logs. Without `org.slf4j`, p2
  reports a missing `org.slf4j` requirement; without a backend, SLF4J prints one warning and no-ops.

> SLF4J is a maintained logging **facade**: the framework depends only on the API, and the embedding
> application chooses the backend. (This replaced the framework's former end-of-life log4j 1.2
> dependency.)

## Build

```bash
# 1. build + install the OSGi bundles (from the repo root)
mvn -Peclipse-ui install

# 2. build the feature + p2 site (Tycho)
mvn -f releng/pom.xml clean verify
```

The update site is then `releng/com.humanfactor.emf.emodel.repository/target/repository/`.

## Install from the p2 site

Help ▸ Install New Software… ▸ Add… ▸ **Local…**, point at the `target/repository` folder (or host it
and use its URL). Two categories appear:

- **Cambium (EModel Tooling)** — install into the Eclipse you author in. Requires **Eclipse 2025-06+**
  (for SVG icon rendering — see below) with the **EMF SDK** (the Ecore/GenModel editors + codegen the
  tooling reuses).
- **Cambium (EModel Runtime)** — add to a **project's target platform** so a scaffolded project compiles/runs
  against the framework. Requires the **EMF runtime** and the **`org.slf4j`** API (e.g. from Eclipse
  Orbit) plus an SLF4J backend on that target — see *The SLF4J prerequisite* above.

You don't need the runtime feature to run the tooling, and you don't need the tooling to consume the
runtime — install whichever a given target needs.

> **Keep "Contact all update sites…" checked.** The tooling's icons are SVG, which SWT renders only with
> the `org.eclipse.swt.svg` fragment (first shipped in **Eclipse 2025-06 / SWT 3.130.0**, and not part of
> the base SDK). The Tooling feature *requires* that fragment, so leave **"Contact all update sites during
> install to find required software"** checked in the install wizard — that lets p2 pull the fragment (and
> its JSVG dependency) from your Eclipse release repo. Without it the install fails on the missing
> requirement; on an Eclipse older than 2025-06 the fragment does not exist and SWT throws *"Unsupported or
> unrecognized format"* on the icons (use the PNG fallback below for those).
>
> **Upgrading an existing install:** the feature version does not change on every rebuild, so p2 may treat
> a same-version feature as already installed and skip it — leaving an older copy (without the `swt.svg`
> requirement) in place. **Uninstall the current Cambium (EModel Tooling) feature first** (or install into
> a clean Eclipse) so the new requirement resolves and the fragment is pulled in.

## PNG icon fallbacks (Eclipse older than 2025-06)

The plug-in ships **SVG** icons (view + wizards) and SVG wizard banners, which Eclipse 2025-06+ renders
via the `org.eclipse.swt.svg` fragment the feature requires (see the install note above). If you must
target an **older Eclipse** without that fragment, generate PNG fallbacks **before** the Tycho build:

```bash
releng/rasterize-icons.sh          # writes a .png next to each .svg (16/32/64 for icons, 144 for banners)
mvn -f releng/pom.xml clean verify
```

The script auto-detects a rasteriser (`rsvg-convert`, `inkscape`, ImageMagick, or Python `cairosvg`).
After generating, repoint the `icon=` attributes in `com.humanfactor.emf.emodel.ui/.../plugin.xml` and
the file names in `EModelImages` to the `.png` files. To make it automatic, bind the script to the
build with `exec-maven-plugin` (`exec:exec` on `generate-resources` in the UI bundle's `-Peclipse-ui`
profile) — kept out of the box here so the default build needs no native rasteriser.

## Notes / boundary

- `tycho.version` and the `eclipse.p2.repo` (Eclipse release) are set in `pom.xml`; bump them to
  target a newer Eclipse.
- **Clean OSGi versions.** The published jars are `<id>_1.0.0.jar` (no `.SNAPSHOT`, no timestamp)
  while the Maven reactor stays `1.0.0-SNAPSHOT` for development. Two settings produce that: the root
  `pom.xml` forces each bundle's `Bundle-Version` to the numeric `major.minor.incremental` (via
  build-helper `parse-version` + the maven-bundle-plugin `Bundle-Version` instruction), and here the
  features carry a literal version with `tycho-packaging-plugin`'s `strictVersions=false` so Tycho
  accepts that clean version on a SNAPSHOT reactor.

## Releasing

The version is a single source of truth — the `release.version` property (in the root and this
`releng` pom). Dev builds are `${release.version}-SNAPSHOT`; the `release` profile drops the
`-SNAPSHOT`. The one thing that can't reference that property is the two Tycho `feature.xml` versions
(literal OSGi versions), so the **`bump` profile** (in the root `pom.xml`) rewrites the property and
the two feature versions together — keeping the Maven coordinates, the derived bundle
`Bundle-Version`s, and the p2 features all on one number. It's a plain Maven command, so it runs the
same on Windows, macOS, and Linux:

```bash
mvn -N -Pbump -Dnewversion=1.2.0 validate       # from the repo root; -N = just the root module
#   then CHANGELOG.md: [Unreleased] -> [1.2.0] — <date>, a fresh [Unreleased], fix the compare links
java tools/ReleaseGate.java --tag v1.2.0        # prove every surface agrees, the changelog included
git commit -am "Release 1.2.0" && git tag -a v1.2.0 -m "Cambium 1.2.0"
mvn -Peclipse-ui -Prelease install             # framework + tooling bundles at :1.2.0
mvn -Prelease -f releng/pom.xml clean verify   # p2 site, all _1.2.0.jar
```

As in the root [`README.md`](../README.md), this builds a release rather than publishing one: the
tag stays local until `git push origin v1.2.0`, and that push is the irreversible step. The gate is
not optional — see [`RELEASING.md`](../RELEASING.md), whose step 4 says why running it after a
successful bump is still worth the second.

(The bump edits the current `${release.version}` in place — four spots: `release.version` in the two
poms and `version="…"` in the two `feature.xml`. `-Drelease.version=1.2.3` overrides the number for a
one-off `-Prelease` build without editing anything.)
- Each feature lists only EModel's own bundles; the Eclipse platform + EMF come from the target Eclipse
  at install time (assumption §8 of the tooling spec), and the runtime feature's `org.slf4j` is an
  external prerequisite (above).
- This scaffolding is validated for structure (well-formed feature/category/poms, and feature plugin
  ids matched against the built bundle symbolic-names); producing and installing the p2 site is done in
  the Tycho environment above.
