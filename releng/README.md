# EModel Eclipse Tooling — release engineering (Tycho)

Builds the **p2 feature + update site** for the EModel Eclipse tooling. This tree is separate from
the main (Maven-Central, `maven-bundle-plugin`) reactor on purpose: the default build stays
Central-only and portable, and this Tycho build is opt-in and runs in a Tycho-capable, networked
environment (it resolves the Eclipse platform + EMF SDK from a p2 repository).

## What it produces

- **`com.humanfactor.emf.emodel.feature`** (category **EModel Tooling**) — the IDE tooling feature,
  bundling `com.humanfactor.emf.tools` (the dependency-free engine) and `com.humanfactor.emf.emodel.ui`
  (nature, builder/markers + quick-fixes, wizards, Lineage view, batch-upgrade launch).
- **`com.humanfactor.emf.emodel.runtime.feature`** (category **EModel Runtime**) — the framework
  runtime feature, bundling the OSGi bundles a scaffolded project depends on at runtime:
  `com.humanfactor.emf.emodel` (core), `…evolutionbuilder`, `…evolutionbuilder.projectmap`,
  `…util.projectmap`, and `…util.projectmap.standalone`. Add this to a **project's target platform**;
  it is not needed to run the IDE tooling itself.
- **`com.humanfactor.emf.emodel.repository`** — a **p2 update site** categorizing both features. The
  built repository lands in `com.humanfactor.emf.emodel.repository/target/repository/`.

## How the bundles get in

The plug-ins and framework bundles are built by the main reactor with `maven-bundle-plugin` (OSGi
jars). Tycho folds them into its target platform via `<pomDependencies>consider</pomDependencies>`
(see `pom.xml`) — the concrete list is the `<dependencies>` in
`com.humanfactor.emf.emodel.repository/pom.xml` — so they must be installed to the local Maven repo
first. A single `mvn -Peclipse-ui install` from the repo root installs both the runtime framework
bundles (default reactor) and the UI bundle (the `-Peclipse-ui` profile).

### The log4j prerequisite (EModel Runtime)

The runtime framework bundles have a **mandatory `org.apache.log4j` package import** (log4j 1.2), which
the Eclipse platform and the EMF SDK do **not** provide. It is therefore an **external install-time
prerequisite**, not shipped in this repository:

- At **build** time it is folded into Tycho's target platform (the `log4j:log4j:1.2.17` entry in the
  repository `pom.xml`) purely so the runtime bundles resolve. Because it is not listed in any feature
  or category, it is **not published** into `target/repository/`.
- At **install** time, whoever installs the **EModel Runtime** feature must have a bundle exporting
  `org.apache.log4j` on their target platform (e.g. from **Eclipse Orbit**, which publishes
  `org.apache.log4j`). Without it, p2 reports a missing `org.apache.log4j` requirement.

> **Note:** log4j 1.2.x is end-of-life. It is the framework's current logging dependency; it is kept
> external here so this repository ships no EOL bundle and the choice of a log4j provider (or a
> replacement fragment) stays with the installer.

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

- **EModel Tooling** — install into the Eclipse you author in. Requires an Eclipse with the **EMF SDK**
  (the Ecore/GenModel editors + codegen the tooling reuses).
- **EModel Runtime** — add to a **project's target platform** so a scaffolded project compiles/runs
  against the framework. Requires the **EMF runtime** and a bundle exporting **`org.apache.log4j`**
  (log4j 1.2, e.g. from Eclipse Orbit) on that target — see *The log4j prerequisite* above.

You don't need the runtime feature to run the tooling, and you don't need the tooling to consume the
runtime — install whichever a given target needs.

## PNG icon fallbacks (older Eclipse)

The plug-in ships **SVG** icons (view + wizards) and SVG wizard banners, which recent Eclipse renders
natively. If you target an older Eclipse without SVG image support, generate PNG fallbacks **before**
the Tycho build:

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
- Each feature lists only EModel's own bundles; the Eclipse platform + EMF come from the target Eclipse
  at install time (assumption §8 of the tooling spec), and the runtime feature's `org.apache.log4j` is
  an external prerequisite (above).
- This scaffolding is validated for structure (well-formed feature/category/poms, and feature plugin
  ids matched against the built bundle symbolic-names); producing and installing the p2 site is done in
  the Tycho environment above.
