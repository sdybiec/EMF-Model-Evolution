# EModel Eclipse Tooling — release engineering (Tycho)

Builds the **p2 feature + update site** for the EModel Eclipse tooling. This tree is separate from
the main (Maven-Central, `maven-bundle-plugin`) reactor on purpose: the default build stays
Central-only and portable, and this Tycho build is opt-in and runs in a Tycho-capable, networked
environment (it resolves the Eclipse platform + EMF SDK from a p2 repository).

## What it produces

- **`com.humanfactor.emf.emodel.feature`** — the feature bundling the two plug-ins:
  `com.humanfactor.emf.tools` (the dependency-free engine) and `com.humanfactor.emf.emodel.ui`
  (nature, builder/markers + quick-fixes, wizards, Lineage view, batch-upgrade launch).
- **`com.humanfactor.emf.emodel.repository`** — a **p2 update site** categorizing the feature. The
  built repository lands in `com.humanfactor.emf.emodel.repository/target/repository/`.

## How the bundles get in

The two plug-ins are built by the main reactor with `maven-bundle-plugin` (OSGi jars). Tycho folds
them into its target platform via `<pomDependencies>consider</pomDependencies>` (see `pom.xml`), so
they must be installed to the local Maven repo first.

## Build

```bash
# 1. build + install the OSGi bundles (from the repo root)
mvn -Peclipse-ui install

# 2. build the feature + p2 site (Tycho)
mvn -f releng/pom.xml clean verify
```

The update site is then `releng/com.humanfactor.emf.emodel.repository/target/repository/`.

## Install into Eclipse

Help ▸ Install New Software… ▸ Add… ▸ **Local…**, point at the `target/repository` folder (or host it
and use its URL), pick **EModel Tooling**, and finish. Requires an Eclipse with the **EMF SDK** (the
Ecore/GenModel editors + codegen the tooling reuses).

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
- The feature lists only the two own plug-ins; the Eclipse platform + EMF come from the target Eclipse
  at install time (assumption §8 of the tooling spec).
- This scaffolding is validated for structure (well-formed feature/category/poms, consistent
  bundle-symbolic-names); producing and installing the p2 site is done in the Tycho environment above.
