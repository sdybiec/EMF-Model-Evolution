# EModel Design: Out-of-Core Migration with Tessera

> **Migrate a large model one partition at a time.** [Tessera](https://sdybiec.github.io/EMF-Model-Partitioning/)
> stores an EMF model as many XMI files, one per partition, each a complete piece of the containment tree, with
> references between partitions written as URIs built from stable IDs. A partition therefore carries its own
> version (its nsURI) and can be upgraded on its own while the rest of the model stays on disk. Peak memory
> becomes about twice the **largest partition**, not twice the whole model. This page designs that path: what
> stays partition-local, what does not, how the engine and the batch runner change, and how the result is
> committed atomically.

**Status: proposal.** Nothing here is implemented. It is the design for roadmap
[PR-6](EModel-Production-Readiness-Roadmap.md#pr-6--large-model--streaming--out-of-core-support--p1--done-cut-a-safety--predictability-out-of-core-deferred-cut-bc)
cut B, the "partitioned / fragmented resources" option that [Large models](EModel-Large-Models.md#the-ceiling--and-out-of-core-follow-up)
names as the way past the current ceiling. Where it depends on Tessera, it cites
[Tessera's specification](https://sdybiec.github.io/EMF-Model-Partitioning/emf-model-partitioning-spec/) by
section (§n). The claims about memory are hypotheses until the spike in §10 measures them.

## 1. Problem: why the current engine has a ceiling

A migration step is a copy. `CopierMigrator.upgrade` runs the step's `VersionCopier`, which is an
`EcoreUtil.Copier`: it copies every object of the source tree into the next version's classes, then
`copyReferences` resolves each reference through the copier's map from source object to copy, then
`copyXMIIDs` carries the XMI IDs over. The map, the source tree and the target tree are all resident at once,
so each step peaks at roughly **2× the model's resident size**, itself several times the serialized size
([Large models](EModel-Large-Models.md#the-memory-model)).

Cut A made that safe: a pre-flight size guard (`ResourceBudget`, `--max-bytes`), heap measurement and
cancellation. It did not raise the ceiling. PR-6's acceptance, *"a model an order of magnitude larger than a
heap-full DOM upgrades within a bounded heap"*, needs a migration that never holds the whole model, and the
whole-graph copier cannot do that.

## 2. What Tessera provides

Tessera is a separate EPL-2.0 framework for partitioning EMF models
([repository](https://github.com/sdybiec/EMF-Model-Partitioning)). This design relies on these parts of it:

| Tessera | What it gives a migration |
|---|---|
| **File per partition** (§9.1). A *fragmenting* containment reference, designated by the annotation `http://humanfactor.com/emf/partitioning` (`fragments=true`) in the `.ecore` or through `PartitioningStrategy` (§4), starts a new partition at each child. Each partition is an ordinary `XMIResource`: `partitions/{fragmentRootId}.xmi`, plus `model.root.xmi`. | A partition is a resource Cambium can load, version-detect (its root carries the package nsURI) and save on its own. |
| **Stable IDs and self-describing proxy URIs** (§9.2, §9.3). Every object referenced across a boundary has a stable, globally unique ID; a reference into another partition is the proxy `<base>/partitions/<targetFragmentRootId>.xmi#<targetObjectId>`. | A reference into another partition is a URI, not an object. It stays valid as long as the target keeps its ID and its partition, whatever happens to the target's class. |
| **Lazy loading and eviction** (§7). Partitions load on demand through EMF proxy resolution; an `EvictionManager` unloads the least recently used under a count or byte budget, installed with `PartitionManager.installEviction`; a whole-model traversal respects the budget (§8.2). | Reading beyond one partition stays bounded. |
| **Reverse-reference index** (§9.4). A sharded sidecar (`xref-index-*.properties`) records which partitions reference which objects. | When a migration moves an object to another partition, the partitions that point at it can be found without loading the model. |
| **Atomic multi-partition commit** ([ADR 0007](https://github.com/sdybiec/EMF-Model-Partitioning/blob/main/docs/adr/0007-manifest-single-cas-commit.md)). `ManifestCommit` stages new partition versions, then publishes them with a single compare-and-set of one manifest; `LocalManifestCommit` does the same on a local file system. | A migrated model becomes visible all at once, or not at all. A reader never sees half the partitions at the new version. |
| **Store backends** (§13). Partitions go through the `ResourceSet`'s URI handling, so they can live on an object store as well as on disk. | The same migration works for remote models. |

Two Tessera requirements become requirements on migrated models (§7 below): **stable IDs** on every object
referenced across a boundary, and, for generated models, **`containmentProxies="true"`** in the genmodel, so the
fragmenting lists can hold a child in another resource. Without it Tessera fails fast rather than dropping the
link (§5.2).

Tessera builds on the same EMF train as Cambium (`common` 2.43.0, `ecore` 2.40.0, `ecore.xmi` 2.39.0).

## 3. The key observation: a partition is a migratable unit

Put §2's facts together:

- A partition's root carries the package nsURI, so Cambium's content handlers can tell its version exactly as
  they do for a whole instance.
- `VersionCopier` already preserves XMI IDs, so a migrated object keeps the ID that Tessera's proxy URIs name.
- A reference out of the partition is a URI made of the target partition's root ID and the target's ID. If the
  migration keeps both, the URI written before the migration is still right after it.

So for a migration that does not move objects between partitions, each partition can be migrated **without
loading any other partition**: load it, run the version chain on it, write it, drop it.

```mermaid
flowchart LR
    M[("model, version n<br/>partitions/*.xmi")] --> E["enumerate partitions<br/>(manifest or directory)"]
    E --> P1["partition A<br/>load · migrate n→n+k · write"]
    E --> P2["partition B<br/>load · migrate · write"]
    E --> P3["… one at a time,<br/>or several in parallel"]
    P1 --> S[("staged partitions,<br/>version n+k")]
    P2 --> S
    P3 --> S
    S --> C{"all migrated<br/>and valid?"}
    C -- yes --> F["manifest compare-and-set:<br/>the new version becomes visible"]
    C -- no --> X["abort: drop the staged files;<br/>version n is untouched"]
```

Peak memory is about 2× the largest partition, plus the engine's fixed overhead. Tessera's adaptive granularity
(§14) can bound partition size, which turns that into a configurable cap. Partitions are independent, so they can
also run in parallel, trading memory for time.

## 4. Classifying migrations by locality

Whether a step can run partition by partition depends on what the migrator does, so the design classifies
migrators. A migrator **declares** its class; one that does not is treated as the most demanding (L3), which the
out-of-core path refuses (§5.4), so an undeclared migrator can never silently produce a wrong model.

| Class | The step… | Examples | How it runs |
|---|---|---|---|
| **L0 · local** | reads and writes only the partition it is given | renamed class or feature, changed attribute type, added or removed feature, enum literal mapping, default values | one partition at a time (§5.1) |
| **L1 · reads beyond** | writes only its own partition, but reads objects in others | a new attribute computed from a referenced object's values; a check against a referenced object | one partition at a time, with read access to other partitions through Tessera's lazy loading under an eviction budget (§5.4) |
| **L2 · re-partitions** | changes which partition an object belongs to | a fragmenting reference renamed, added or removed; an object moved under a different parent; containment restructured | two phases: plan the new layout, then migrate and re-home (§5.3) |
| **L3 · global** | creates, merges or splits objects across partitions, or derives values from the whole model | merging duplicate objects from different partitions; a value aggregated over the whole model | not out-of-core in this design; runs full-DOM within the heap, or is redesigned as L1/L2 steps (§5.4) |

A chained upgrade's class is the most demanding of its steps. A chain of L0 steps is the common case and the one
that gives the bounded-memory guarantee outright.

How a migrator declares its class is an API decision (§11): a method on `IMigrator` with a conservative default,
or an annotation on the `CopierMigrator` subclass that `ClasspathMigratorScanner` reads. The `new-migrator`
scaffolding should generate the declaration, defaulting to L0 only when the step's generated copier is purely
name-matching.

## 5. Engine design

### 5.1 A partition-scoped copier

The copier's map is the reason memory grows with the model, so the out-of-core path gives each partition its own
copier, discarded when the partition is written. Within the partition everything works as today: `copy`,
`copyReferences` and `copyXMIIDs` see a complete tree, and the step's `finalize` hook runs per partition.

Everything that leaves the partition needs new handling, and the first requirement is that the copier **never
resolves a proxy**. `VersionCopier` builds on `EcoreUtil.Copier`, which by default resolves proxies as it reads
features. In a partitioned model that is exactly the wrong behaviour, in two places:

- **Containment.** A fragmenting containment list holds its children as proxies to their own partitions.
  `Copier.copy` walks containment through `eGet`, which resolves, so copying a partition would load every partition
  beneath it, and theirs, until the whole subtree was resident. The out-of-core copier reads fragmenting
  containment **without resolving** (`eGet(reference, false)`, or the list's basic view), and gives the copy a
  proxy child in place of each proxy child it finds.
- **Cross-references.** `Copier.copyReference` reads through `eGet(reference, resolveProxies)`, and
  `resolveProxies` is `true` unless the copier is constructed otherwise. The out-of-core copier is constructed with
  `resolveProxies = false`, so a reference into another partition is read as the proxy it is.

Then each proxy must be **translated**. In the source partition a proxy is an object of the *old* version's class
with an `eProxyURI`. Left to itself, `copyReference` finds no copy for it in the map and, with
`useOriginalReferences` on, keeps the old proxy object. Saved, that writes the right URI, but the reference now
holds an object of the old version's class, and XMI may record that class's type, and with it the old nsURI, in the
`href`. The out-of-core copier instead creates a proxy of the *corresponding* class in the next version, found by
the same name matching the copier uses for real objects (`getMatchingTargetEClass`), with the same `eProxyURI`.
Translation needs only the proxy's class and URI, never the target partition.

This is engine work, not configuration: a variant of `VersionCopier` (or a mode of it) that keeps a per-partition
map, never resolves, and translates proxies, used only by the out-of-core path, so the full-DOM path is unchanged.
A test that fails if copying a partition loads any other partition (counting the `ResourceSet`'s resources) guards
the first requirement.

### 5.2 The partitioned driver

A driver alongside `BatchUpgrader` runs a partitioned model:

1. **Enumerate** the partitions from Tessera's manifest, or the partition directory for a local model.
2. **Detect** each partition's version with the evolution's content handlers. A model whose partitions disagree
   is mixed-version (§6.2); the driver migrates each from its own version.
3. **Guard** each partition with `ResourceBudget` (per partition, not per model), refusing or warning as today.
4. **Migrate** each partition through the version chain with the partition-scoped copier, in its own
   `ResourceSet`, and **write** it to a staging base, then drop it.
5. **Commit** with `ManifestCommit` (§6.1), or abort and drop the staged files.

It reuses `BatchUpgrader`'s operational options per partition: `dryRun`, `resume` (skip partitions already
staged), `deadLetterDir`, `abortOnFailure`, the audit and manifest files, and the `Monitor` for cancellation
between partitions. The `MigrationMetrics` and `--measure-heap` reporting extend to a per-partition peak and the
run's overall peak, which is the number the acceptance test checks.

### 5.3 Steps that move objects between partitions (L2)

When a step changes partition membership, the URIs of the moved objects change, and every reference to them must
be rewritten. Two designs:

- **Plan, then migrate (recommended).** A planning pass streams the partitions' containment structure, without
  copying anything, and computes, for each object whose partition changes, its new fragment root. The result is a
  map from object ID to new partition ID, small compared with the model. The migration pass then writes each
  object into its new partition and writes every outgoing proxy with the target's *new* partition. Partitions that
  point at a moved object are found through Tessera's reverse-reference index (§9.4), so only they need
  rewriting.
- **Migrate, then let Tessera re-home.** Migrate partition by partition as if nothing moved, then open the result
  with Tessera and let its maintenance and move semantics (§6, §9.4) re-home objects and rewrite proxies. This
  reuses Tessera's code, but its maintenance is driven by change notifications on a loaded model, and a
  restructure that touches many partitions loads many of them.

A renamed fragmenting reference is the simplest L2 case: membership is unchanged, only the annotation moves to the
new feature, and the step is effectively L0 provided the new version's `.ecore` carries the annotation (§7).

### 5.4 Steps that read beyond their partition (L1) or are global (L3)

An L1 step runs the partition-scoped copier in a `ResourceSet` managed by Tessera's `PartitionManager`, with
eviction installed: reading a referenced object resolves its partition, which the budget later evicts. Memory
stays bounded, at the cost of loading partitions repeatedly. The step must only *read* other partitions; writing
them would need the L2 machinery.

L3 steps are out of scope for the out-of-core path. The driver refuses a chain that contains one, naming the step,
and the model can still be migrated full-DOM if it fits the heap. A step that is L3 only because it aggregates
over the model can often be split: an index-building pass, then an L1 step that reads the index.

## 6. Two execution modes

### 6.1 Offline bulk migration

The driver (§5.2) writes every migrated partition to a staging location beside the model, then makes the whole
new version visible with one manifest compare-and-set (`ManifestCommit`, or `LocalManifestCommit` on a local file
system). Until the commit, readers see version *n*; after it, version *n+k*; never a mixture.

- **Rollback** is free before the commit (drop the staged files) and, after it, a commit of the previous manifest,
  as long as the old partitions are kept.
- **Resume** after a crash skips partitions already staged, since each partition's migration is idempotent.
- **Validation** runs on the staged model before the commit, through Tessera's budget-aware traversal.

This is the mode to build first: it needs no change to how applications load models.

### 6.2 Upgrade on load, partition by partition

Cambium already upgrades on load at the level of a single resource: `UpgradingResourceSet` installs an
`UpgradingURIConverter`, which hands the loader an upgraded stream from
`EModelEvolutionModelUpgrader.upgradeModel(InputStream, …)`. Tessera loads each partition as its own resource, so
composing the two (Tessera's URI handling and store, with Cambium's upgrading converter in front of it) upgrades
each partition as it is first touched. There is no big-bang migration; a model converges as it is used, and a
background job can drain the rest.

This mode has costs the offline mode does not:

- **Mixed versions at rest.** Until drained, the model on disk holds partitions at several versions. In memory
  everything is the latest version; the proxies between them are fine, because their URIs do not depend on the
  version.
- **L0 and L1 only.** A step that moves objects between partitions cannot run while partitions load one at a time.
- **Write-back.** An upgraded partition is saved at the new version the next time it is saved, or by the drain job;
  reads alone do not rewrite it. Progress must be reportable: how many partitions remain at which versions.

| | Offline bulk | On load |
|---|---|---|
| When the model is at the new version | at the commit | gradually, then after the drain job |
| Downtime or exclusive access | yes, or a frozen snapshot | no |
| Step classes | L0, L1, L2 | L0, L1 |
| Rollback | drop the staging files, or commit the old manifest | per partition, from backups |
| Build first | **yes** | after offline bulk works |

## 7. Requirements on models and tooling

- **Stable IDs.** Every object referenced across a partition boundary carries a stable, unique ID, preserved by
  every migration step. `copyXMIIDs` already preserves XMI IDs; the out-of-core path must also check that each
  partition root and each cross-referenced object *has* one, and fail naming the object if not.
- **`containmentProxies="true"`** in the genmodel of **every** version that is partitioned, old and new. Without
  it, generated fragmenting lists cannot hold a child stored in another partition. `add-version --generated` and
  `freeze-and-bump` should write it when the source genmodel has it, and ModelForge generates the resolving list
  variant from it.
- **The fragmenting annotation survives versioning.** Each version's `.ecore` must carry
  `http://humanfactor.com/emf/partitioning` on the same features (or on their renamed successors).
  Cambium's version snapshots copy the `.ecore`, annotations included; a check should confirm that consecutive
  versions agree on which features fragment, or that the step between them is declared L2.
- **One nsURI per version**, as today, so each partition's version is detectable.

## 8. Consistency, failure and concurrency

- **Atomicity** comes from Tessera's manifest commit (§6.1): no reader sees a partial migration.
- **Crash safety**: staged partitions are never visible; a resumed run skips completed partitions; a run that
  cannot finish aborts without touching version *n*.
- **Live models**: Tessera offers per-partition locking and optimistic compare-and-set (§10). An offline migration
  needs the model frozen, or migrates a snapshot and commits only if the manifest has not moved since (the
  compare-and-set fails, and the run is redone on the newer manifest). On-load upgrade (§6.2) works on live
  models by construction.
- **Cross-partition invariants**: references with an `eOpposite` that cross partitions, and model-wide
  validation constraints, are checked after migration with a budget-aware traversal. How Tessera keeps opposite
  ends consistent across partitions is an open question (§11).

## 9. Packaging and dependencies

- **An optional module.** The out-of-core path lives in its own module (tentatively `emodel-partitioning`) that
  depends on Tessera and on `emodel`. The core engine gains only the extension points it needs (the copier variant
  and the locality declaration) and no dependency on Tessera.
- **Licensing**: both projects are EPL-2.0.
- **Where Tessera is published.** Tessera 1.0.0 is published to its repository's GitHub Packages registry, which
  needs a `read:packages` token even to read. Cambium's build resolves everything else from Maven Central, and
  ModelForge moved to Central for exactly this reason. Before the module ships, Tessera should be on Central too, or
  the module's profile must declare the registry and document the token.
- **Store backends**: by loading and saving through Tessera's `ResourceSet` and URI handling, the driver works for
  any store Tessera supports (§13), not only local files.

## 10. Verification

1. **Spike, before anything is built.** Partition the Library corpus with Tessera, migrate it partition by
   partition with a prototype of §5.1, and measure peak heap against the full-DOM migration of the same model.
   This tests §3's claim that peak memory follows the largest partition, and shows whether proxy translation
   (§5.1) is enough to keep old nsURIs out of the result.
2. **The PR-6 acceptance test**: a generated model an order of magnitude larger than fits in the test heap
   upgrades within a fixed `-Xmx`, with the peak reported.
3. **Corpus harness**: partitioned variants of the existing fixtures, migrated out-of-core and compared with the
   full-DOM result, partition by partition after re-assembly. The two must be equal.
4. **Negative tests**: an undeclared or L3 step is refused; a step that moves objects without being declared L2 is
   detected (an object whose computed partition changed); a missing ID or a non-resolving fragmenting list fails
   with a message naming the object or feature.

## 11. Phased plan

| Phase | Delivers | Depends on |
|---|---|---|
| **P0 · spike** | measured peak heap; proxy-translation approach confirmed or revised | Tessera 1.0.0 |
| **P1 · L0 offline** | partition-scoped copier, partitioned driver, manifest commit, locality declaration, the acceptance test | P0 |
| **P2 · L2** | planning pass, re-homing through the reverse-reference index | P1 |
| **P3 · on load** | `UpgradingURIConverter` composed with Tessera's loading; drain job and progress report | P1 |
| **P4 · L1** | read-beyond steps under an eviction budget | P1 |

P1 alone meets PR-6's acceptance for the common case, chains of local steps.

## 12. Open questions and risks

- **Declaring locality.** A method on `IMigrator` (simple, but it changes an interface migrators implement) or an
  annotation read by the scanner (no interface change). Either way, can the scaffolding infer L0 reliably from a
  purely name-matching copier?
- **Proxy typing in XMI.** Exactly when EMF writes a type into a cross-document `href`, and whether translating the
  proxy's class is sufficient in every case, is what P0 must establish.
- **Copying without resolving.** `EcoreUtil.Copier` copies containment through `eGet`, which resolves; the
  out-of-core copier must copy fragmenting containment from the unresolved list instead (§5.1). Whether that is an
  override of `copyContainment` or a separate copier, and how generated `.Resolving` lists expose their unresolved
  view, is a P0 question.
- **References with opposites across partitions.** Tessera's specification does not say how it keeps both ends of
  an `eOpposite` consistent across partitions; a migration that changes such a reference needs to know.
- **Partitions much larger than average.** Peak memory follows the largest partition. Models with one huge
  partition gain little until Tessera's adaptive granularity (§14) splits it.
- **Migrators' `finalize` hooks** today see the whole model. Each existing hook must be classified: if it only
  touches its own partition it is L0; otherwise it is L1 or L3.
- **Publishing Tessera on Maven Central**, or living with a token-protected dependency in an optional module.
- **Mixed versions at rest** (on-load mode) must be visible to operators and tooling, which today assume one version
  per instance.

## 13. Recommendation

Build the **offline bulk path for L0 steps first** (P0, then P1). It needs no change to how applications load
models, it reuses Tessera's atomic commit and Cambium's batch operations, and it meets PR-6's acceptance for the
migrations most lineages consist of. Treat L2, on-load upgrade and L1 as follow-ups, each scheduled when a real
model needs it, and keep L3 on the full-DOM path within its measured ceiling.
