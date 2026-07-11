# Migration Memory & Leaks

Migrations run between **in-memory** model instances, so heap behavior matters. This page explains
what to budget for, what the framework retains (by design vs transiently), the developer-side leak
hazards, and how to measure your own migration. It is the memory companion to
[Migration Performance](EModel-Migration-Performance.md).

## The peak-heap model

A migration copies a source instance into the next version's packages. During one step, several
things coexist:

- the **source** object tree,
- the **target** (copied) object tree,
- the copier's **identity map** — `VersionCopier` is an `EcoreUtil.Copier`, i.e. a `LinkedHashMap`
  holding one source→target entry per object, for the life of the step, and
- at the end of the whole upgrade, a **re-serialization byte buffer** (the result is written to a
  `ByteArrayOutputStream` and handed back as a stream).

So the rule of thumb is:

> **Peak heap ≈ (source + target trees + the copier's O(n) map) for the *largest single step*, plus
> one re-serialization buffer — not the sum over all versions.**

A chained upgrade does not accumulate: each step loads into a throwaway resource set and, as
`sourceEObject` is reassigned to the step's output, the previous step's tree and copier become
collectible. Peak is therefore driven by the biggest step, **provided you do not retain intermediate
roots**.

## Measured evidence

From `ModelVersionUpgradeTest#testMigrationMemoryProfile` (module `test`), which reads peak from
`HeapUsage` and asserts the leak invariants. Numbers are host- and GC-dependent; the trends are the
point.

**Peak grows ~linearly with object count** (generated `2.3.0 → 2.4.0`, peak above a settled baseline):

```
objects        peak heap
    61          8.6 MB
   841         16.6 MB
 2081          29.8 MB
```

**No leak across repeated upgrades** — 30 upgrades of one instance:

```
Leak guard: 30 upgrades — registry 9->9, shared resources 0->0, heap 8.7 MB -> 8.7 MB (delta 0.0 MB)
```

The two deterministic checks are the important ones: the global migrator **registry does not grow**
and the shared **resource set does not grow**. Used-heap being flat is a (noisier) corroboration that
each migration's working set is fully released.

## What the framework retains — by design

These are resident for the life of the JVM and are **not** leaks:

- **Static registries.** `IMigrator.Registry.INSTANCE` holds one migrator per step; each migrator
  references its `nextEModel`, so the whole `EModelEvolution` graph — and the **EPackages** it loaded
  — stays reachable. That is intentional: the lineage is the thing you upgrade against. Reading the
  lineage from a `.evolution` file instead of a full classpath scan keeps fewer package descriptors
  resident (see the [SE Runtime tutorial](EModel-Runtime-Integration-SE-Tutorial.md)).
- **The evolution's loaded EPackages.** One copy per version, loaded once and reused.

Build the evolution **once** and reuse it; rebuilding it per upgrade re-loads all of that.

## Developer leak hazards (and how to avoid them)

The migration path itself is clean; the classic EMF leaks come from how a resource set is used
around it:

| Hazard | Avoid it by |
|---|---|
| **Accumulating resources in a reused resource set.** Calling `getResource(oldUri, true)` for many files on one long-lived `UpgradingResourceSet` keeps every loaded (and upgraded) resource reachable. | After each load, `resource.unload()` **and** `resourceSet.getResources().remove(resource)` — the pattern the corpus tests use. Or use a fresh resource set per instance. Install `ResourceSetLeakWatch` (below) to be warned if the set grows past a ceiling. |
| **Holding the source root across the upgrade.** Keeping a reference to the pre-upgrade objects pins that tree (and can pin the copier). | Let the source go out of scope once the upgrade returns; don't cache pre-migration roots. |
| **Rebuilding the evolution per call.** Re-running the evolution builder reloads every version's EPackages. | Build one `EModelEvolution` (or one `<Model>Upgrade` facade) and reuse it. |
| **Bulk upgrades.** Loading a whole directory into one resource set. | `BatchUpgrader` already streams **file-by-file** to disk, isolating failures and releasing each file's working set before the next. |

## Measuring your own migration

**Peak heap (built in, approximate).** `HeapUsage` samples heap via the memory MX beans:

```java
HeapUsage.resetPeak();
// … run the upgrade …
long peak = HeapUsage.peakUsedBytes();      // HeapUsage.formatBytes(peak) -> "29.8 MB"
```

`BatchUpgrader` can record the run's peak into its report (opt-in, because it resets the JVM-wide
peak counter):

```java
BatchUpgradeReport report = new BatchUpgrader(converter, targetContentType, /*measurePeakHeap=*/true)
        .upgrade(inputDir, outputDir, "library");
report.getPeakHeapBytes();   // and report.render() prints a "Peak heap: … (approximate)" line
```

These figures are order-of-magnitude signals, not precise accounting — JVM heap is GC-dependent.

**Leak checking.** `testMigrationMemoryProfile` is a copyable template: warm up, snapshot the
registry/resource-set sizes and used heap, run N upgrades, and assert nothing grew. Prefer the
**deterministic** checks (registry size, `resourceSet.getResources().size()`) over raw heap deltas,
which flake. For the instances it upgrades, generate them from your Ecore with
`SampleInstanceEngine.generateSized(...)` (size-parameterized, seeded) rather than hand-writing a
factory.

**Runtime leak detection (`ResourceSetLeakWatch`).** The accumulating-resource-set hazard is the
common one, and you can catch it without a profiler. Install an opt-in watch on the resource set you
upgrade through; it logs a WARN once the resource count crosses a ceiling you choose, and again each
further threshold's growth:

```java
ResourceSetLeakWatch.install(resourceSet, 500);   // warn past 500 resources
// … your many getResource(oldUri, true) / batch loads …
```

It is an EMF adapter on the resource set, so it costs nothing until the threshold is hit. A healthy,
well-behaved loop (unload + remove after each instance) never trips it; a run that forgets to release
resources warns you with the fix in the message. It is opt-in because a legitimately large resource
set is not a leak — only you know a sensible ceiling.

## Reading a heap dump

When a number looks wrong and you need "what is retaining this?", capture a dump and read the
**dominator tree** (Eclipse MAT, VisualVM, or `jmap`/`jhat`):

```
-XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=heap.hprof     # dump on OOM
jcmd <pid> GC.heap_dump heap.hprof                              # or dump on demand
-Xlog:gc*:file=gc.log:time,uptime                              # watch the live set settle after GC
```

What the dominator tree should — and should not — show:

| Entry | Verdict |
|---|---|
| A single `EModelEvolution` graph (its `EModel`s, `Migrator`s, `ResourceDescriptor`s) retained via `IMigrator.Registry` / your `<Model>Upgrade` facade | **Expected.** The lineage you upgrade against, resident by design — one copy. |
| One `EPackage` per version under that graph | **Expected.** Each version's schema, loaded once and reused. |
| A `VersionCopier` (a `LinkedHashMap`) retaining two full object trees | **Expected only mid-step.** After an upgrade returns it must be gone; if a copier survives, something is pinning a source/target root (see the hazards). |
| A `ResourceSet` whose `resources` list keeps **growing** run over run, retaining many instance trees | **Leak.** The accumulating-resource-set hazard — unload + remove, or use a fresh set. `ResourceSetLeakWatch` flags this live. |
| **Duplicate** `EModelEvolution` graphs or a `Migrator` count that climbs each upgrade | **Leak.** The evolution is being rebuilt per call, or migrators re-registered — build/reuse one evolution. |

Rule of thumb: after a few GCs at rest between upgrades, the live set should return to a flat
baseline (the lineage + EPackages). A baseline that ratchets upward across upgrades is the leak; the
dominator tree names the retaining root.

## See also

- [Migration Performance](EModel-Migration-Performance.md) — the time companion (cost model, per-step
  timing, the FeatureMap O(n²) trap).
- [Glossary & Object Model](EModel-Glossary.md) — `VersionCopier`, the runtime lifecycle.
- [Architecture & Module Map](EModel-Architecture.md).
