# `emodel-tools-compare`

An **EMF Compare-backed `RenameDetector`** — a proximity/similarity matcher over two Ecore
versions that pairs renamed classifiers and features, feeding the framework's declared rename maps
(see the [on-ramp §3](../docs/EModel-Developer-On-Ramp.md)).

## Why it's a separate, profile-gated module

The built-in `heuristic` detector (in `emodel-tools-core`) is dependency-free DOM code that pairs
removed/added members only when their signature matches **exactly** and 1:1. EMF Compare's matcher
instead scores **content similarity**, so it pairs members whose name *and* type changed, or that
the exact rule leaves ambiguous — the renames the heuristic misses. (It is not strictly better: a
class renamed with an identical feature set but a very different name can fall below EMF Compare's
similarity threshold, where the heuristic still catches it. The two are **complementary**, which is
why `RenameDetector.forName("heuristic"|"compare")` keeps both.)

EMF Compare (`org.eclipse.emf.compare`) is published **only to the Eclipse p2 site, not Maven
Central**, so this module is gated behind the **`emf-compare` Maven profile**. The default reactor
build (`mvn install`) stays Central-only and green; this module is built only with
`mvn -Pemf-compare install`.

## Prerequisite: mirror EMF Compare into `~/.m2`

`org.eclipse.emf:org.eclipse.emf.compare:3.5.3` and `com.google.guava:guava:33.4.0-jre` must be in
the local repository first:

```bash
# 1. Group 7 is enabled in emf-p2-mirror/bundles.tsv; fetch it (needs network, once):
cd emf-p2-mirror && java Mirror.java
# 2. install the mirrored compare artifact into ~/.m2 (java Verify.java --maven does this, or copy):
cp -r repository/org/eclipse/emf/org.eclipse.emf.compare ~/.m2/repository/org/eclipse/emf/
# 3. guava resolves from Central automatically on the next online build.
```

See [`../emf-p2-mirror/README.md`](../emf-p2-mirror/README.md). The mirrored jar is the exact,
unmodified p2 bundle; only a curated Maven POM is added alongside it.

## Using the `compare` matcher

The detector is discovered by `java.util.ServiceLoader`. To make it available to the
`emodel-maven-plugin` goals (`new-migrator -Demf.matcher=compare`), add this module to the plugin's
`<dependencies>` in the consuming build:

```xml
<plugin>
  <groupId>com.humanfactor.emf</groupId>
  <artifactId>emodel-maven-plugin</artifactId>
  <dependencies>
    <dependency>
      <groupId>com.humanfactor.emf</groupId>
      <artifactId>emodel-tools-compare</artifactId>
      <version>${project.version}</version>
    </dependency>
  </dependencies>
</plugin>
```

Without it, only the `heuristic` matcher is on the classpath and `-Demf.matcher=compare` fails with
a message pointing here. Programmatically, `RenameDetector.forName("compare").detect(source, target)`
returns a `DetectedRenames` you can `applyTo(MigratorSpec)`.

## What it produces

`CompareRenameDetector` loads both `.ecore` files as `EPackage`s, runs `EMFCompare` with a
`UseIdentifiers.NEVER` proximity matcher, and walks the match tree (`EPackage → EClass →
EStructuralFeature`) — a matched pair whose names differ is a rename. Because the walk is
hierarchical, a feature that jumped classes surfaces as add+remove (a *move*, handled transparently
by name-matching) rather than a false rename.
