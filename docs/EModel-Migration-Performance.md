# Migration Performance

This page explains the factors that most affect how long an upgrade takes, so you can reason about —
and measure — the cost of migrating your own models. The framework carries per-step instrumentation
(`MigrationMetrics`) and a reproducible benchmark, so the guidance here is backed by numbers you can
regenerate.

## The cost model

For one instance upgraded from a source version to a target version:

> **total work ≈ Σ over the traversed steps of ( visit every EObject × every feature ) + one
> (de)serialization per step.**

Three consequences follow:

1. **An N-version jump is N chained copies, not one transform.** Each step loads/holds the whole
   model, copies it into the next version's packages, and hands the result to the next step.
2. **Cost is roughly linear in the number of objects** — *for a well-behaved step* (see the
   FeatureMap caveat below, which can make specific operations superlinear).
3. **Steps are not equal.** A step that changes structure heavily, or works over dynamically-loaded
   (`.ecore`-only) packages via reflection, costs more than a mechanical rename over compiled
   (generated) packages.

## Measured evidence

Both tables come from `ModelVersionUpgradeTest#testMigrationPerformanceProfile` (module `test`),
which reads them from the upgrader's `MigrationMetrics`. Absolute numbers are host-dependent; the
**shapes** are the point.

**Cost is not evenly distributed across steps.** One corpus instance (≈29,770 objects) up the whole
`2.0.0 → 2.4.0` chain:

```
step                 ms
2.0.0 -> 2.1.0       2393
2.1.0 -> 2.1.5       2051
2.1.5 -> 2.2.0       2188
2.2.0 -> 2.3.0       2501
2.3.0 -> 2.4.0        301      ← ~8× cheaper
total ~9434 ms over 29,770 source objects
```

The early steps traverse **dynamically-loaded** packages with nested sub-packages (Person embedded in
Library) and heavier structural change; the final `2.3.0 → 2.4.0` step is a mechanical merge over
**compiled** (generated) classes. Same model, same object count — an ~8× per-step spread driven by
model shape and descriptor kind, not by size. This is the per-step variation that motivated this
page.

**For a clean step, cost tracks object count.** Generated `2.3.0 → 2.4.0` over instances of growing
size:

```
objects        ms
    61         1.1
   221         2.0
   841         6.0
 2081         14.3
```

34× the objects → ~13× the time — near-linear (the small cases are dominated by fixed overhead).

## The FeatureMap caveat (the superlinear trap)

The sharp edge behind "roughly linear" is **`FeatureMap`s** (mixed/`choice` content). Computing an
object's URI — `EcoreUtil.getURI` → `getURIFragment` — for an object inside a feature-map (or plain
list) containment is **O(container size)**, because `BasicFeatureMap.indexOf` is a linear scan. So
*any per-object operation that computes a URI, a fragment, or an ID over a large feature-map
container is O(n²)*.

This is exactly what we hit while building the corpus harness: a canonicalization step that sorted
objects by `EcoreUtil.getURI` inside its comparator profiled at ~75% of the test's CPU and grew with
each step; replacing it with a one-pass positional index cut the harness's wall-clock roughly in
half. The lesson generalizes: **don't compute URIs/fragments in a hot loop over a large feature-map
container** — in your own copiers' `finalize` hooks, in validation, or in equality checks.

## What you control

| Lever | Guidance |
|---|---|
| **Model shape** | Prefer plain containment references over `FeatureMap`s where the schema allows; feature maps make per-object URI/ID work superlinear on large instances. Very wide containers (one parent with tens of thousands of children) amplify the same effect. The `emodel:check-schema-shape` goal (below) flags feature-map shapes automatically. |
| **Versions traversed** | An instance jumping many versions pays every step. Periodically **re-baseline** persisted data (batch-upgrade everything to the current version) so live loads traverse few steps; use `freeze-and-bump` to collapse authoring history. |
| **Generated vs dynamic** | Generated (compiled) packages copy faster than dynamic (`.ecore`-only, reflective) ones. Ship generated packages for versions that large corpora still sit at. |
| **Copier `finalize` hooks** | Keep them O(n): avoid `EcoreUtil.getURI`, `resolveAll`, or nested scans per object. |
| **Validation policy** | `ValidationPolicy.STRICT` validates every migrated instance; use `WARN` (or off) for bulk runs where you validate separately. |
| **Stable XMI IDs** | Let the copier carry IDs across (it does by default) rather than recomputing identity. |

## Linting the schema for risky shapes

Catch the feature-map hazard at authoring time, before it reaches a large instance, with the
`check-schema-shape` goal — it scans a version's Ecore for feature-map-backed shapes (mixed content,
XSD `group`/wildcard) and warns:

```
mvn com.humanfactor.emf:emodel-maven-plugin:check-schema-shape \
    -Demf.modelName=Library -Demf.targetVersion=2.4.0 \
    -Demf.modelDirectory=src/main/resources/model            # add -Demf.failOnFinding=true to gate CI
```

Pass `-Demf.sourceVersion=<prev>` too and it reports only the shapes the new version *adds*, so it
fits a per-version gate next to `check-coverage` / `check-lineage`. It deliberately flags only
feature-map shapes — not every unbounded container — to stay signal, not noise.

## Measuring your own migration

**Per-step timing (built in).** Every upgrade records `MigrationMetrics` on the upgrader:

```java
EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(evolution);
// … drive an upgrade through the UpgradingURIConverter …
MigrationMetrics m = upgrader.getLastRunMetrics();
System.out.println(m.render());          // per-step ms, total, source object count
m.getSlowestStep();                       // which transition dominates
```

Metrics are collected always (a few `nanoTime` reads plus one object count — negligible) and logged
at DEBUG; the batch/benchmark tools print them explicitly. `BatchUpgradeReport` additionally records
per-file wall-clock (`getDurationsMillis()`), so a `batch-upgrade` run shows the slowest files.

**Test data.** The benchmark needs valid instances of growing size. The corpus hand-writes
`GeneratedLibraryFactory.generateSized`, but you don't have to: `SampleInstanceEngine.generateSized(
ecoreXml, rootClass, size, seed)` (in `emodel-tools-core`) derives a deep, reference-populated,
**deterministic** instance straight from your Ecore — enough objects to exercise the migration,
reproducible by seed. (Single-package models are covered directly; a feature typed in another Ecore
is left for you to fill.)

**The benchmark.** `ModelVersionUpgradeTest#testMigrationPerformanceProfile` produces the two tables
above; copy it as a template to characterize your own model:

```
mvn -pl test test -Dtest='ModelVersionUpgradeTest#testMigrationPerformanceProfile'
```

**Profiling a hot migration.** Run under Java Flight Recorder and look for the frames that dominate:

```
-XX:StartFlightRecording=filename=migration.jfr,settings=profile,dumponexit=true
-Xlog:gc:file=gc.log:time,uptime
```

Usual suspects in `jdk.ExecutionSample`: `BasicFeatureMap.indexOf` / `getURIFragment` (the FeatureMap
trap), `VersionCopier.copyReferences`, and — if it dominates — GC pressure from holding several
versions of a large model in memory at once (a symptom of chaining many steps over a big instance;
re-baseline to shorten the chain).

## See also

- [Migration Memory & Leaks](EModel-Migration-Memory.md) — the heap companion: peak-heap model,
  what's retained by design, developer leak hazards, and a leak-detection template.
- [Glossary & Object Model](EModel-Glossary.md) — `VersionCopier`, `Migrator`, the runtime lifecycle.
- [SE Runtime Integration](EModel-Runtime-Integration-SE-Tutorial.md) — wiring, and the classpath
  scan-vs-read trade-off (a *startup* cost, distinct from *migration* cost).
- [Architecture & Module Map](EModel-Architecture.md).
