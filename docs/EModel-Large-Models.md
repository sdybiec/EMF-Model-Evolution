# Large models — memory model, limits, cancellation

How the migration engine behaves as instances grow, what guard rails it gives you, and where the ceiling
is. This is the honest picture: the engine is **full-DOM and in-memory by design**, so it is safe and
predictable at scale but not out-of-core. If you need to migrate a model an order of magnitude larger than
a heap-full DOM, see *Out-of-core* at the end.

## The memory model

A migration loads the whole instance into memory and walks the migrator chain one version at a time:

- **Load** is full-DOM: `resource.load` builds the complete `EObject` tree.
- Each single-version **step** copies the whole tree (the name-matching copier resolves references across
  the entire graph), so a step holds the **source and target trees at once** — roughly **2× the model's
  resident size**. The previous tree is GC-able once a step completes, so a chained N-version upgrade is N
  sequential ~2× peaks, not N× resident at once.
- The resident size of a parsed model is itself a **multiple of its serialized bytes** (object headers,
  references, feature maps) — commonly several times — and varies by model.

So plan for **several times the serialized size** in heap headroom. Measure it on a representative instance
rather than guessing:

```
SingleUpgradeCli --configurer <fqcn> --input big.library --measure-heap
```

prints the run's approximate peak heap. `batch-upgrade` can also record peak heap (`BatchUpgrader` built
with `measurePeakHeap`), reported as `Peak heap: … (approximate)`.

## Guard rail: a pre-flight size limit

Rather than discover the ceiling as an `OutOfMemoryError` mid-run, set a **size guard**. It checks the
serialized input size *before* the load and either refuses or warns:

```
batch-upgrade … --max-bytes 50m --on-oversize refuse   # refuse instances over 50 MiB (default when a cap is set)
batch-upgrade … --max-bytes 50m --on-oversize warn     # log a warning and proceed
SingleUpgradeCli … --max-bytes 50m --on-oversize refuse
```

`--max-bytes` accepts a plain byte count or a `k`/`m`/`g` (power-of-1024) suffix. With **refuse**, an
oversized instance is recorded as a batch failure (so the exit code reflects it) and — if a dead-letter
directory is set — copied aside with its diagnosis; the original is never loaded. With **warn**, the run
proceeds but flags the instance. No cap is set by default, so existing behaviour is unchanged. In code this
is `BatchUpgrader.Options.budget` / `ResourceBudget`.

The limit is an **operational guard rail**, sized from measurement — not an exact OOM boundary (the
in-memory multiple varies by model).

## Cancellation

A chained upgrade of a large instance can run for a long time. The engine honours its
`org.eclipse.emf.common.util.Monitor`: call `monitor.setCanceled(true)` and it stops at its next
**checkpoint** — between single-version steps, and before load and re-serialization — throwing
`MigrationCancelledException` rather than running the rest of the chain. A batch run stops between files
when its `Options.monitor` is cancelled, and mid-file too (the monitor is threaded into the upgrade); a
cancellation is not recorded as a per-file failure. This makes an interactive or server-driven run
**promptly interruptible**.

## The ceiling — and out-of-core (follow-up)

Because the copier needs the whole graph resident, **bounded-memory migration of an arbitrarily large
single instance is not achievable with the current engine** — the guard rail and cancellation make it
*safe and predictable*, not *out-of-core*. Genuinely migrating a model an order of magnitude larger than a
heap-full DOM requires changing the migration model, which is a separate, larger effort (roadmap PR-6
cut B/C):

- **Partitioned / fragmented resources** — a model split across many resources (EMF cross-resource
  containment), migrated fragment-by-fragment so only a bounded working set is resident at a time. Requires
  fragmented input and careful cross-fragment reference handling. **Designed:**
  [Out-of-core migration with Tessera](EModel-Out-of-Core-Migration-Design.md) proposes doing this on models
  partitioned by [Tessera](https://sdybiec.github.io/EMF-Model-Partitioning/), so that peak memory follows the
  largest partition rather than the whole model. It is a proposal, not yet built, but a
  [spike](EModel-Out-of-Core-Migration-Design.md#101-the-p0-spike) has measured it: a 356,000-object model
  migrated in a 28 MB heap, where the full-DOM migration needs 384 MB.
- **A lazy-loading store** (CDO or a binary/DB-backed resource) — migrate object-by-object while the store
  pages the graph in and out.

Until then: keep instances within the measured heap budget, use the size guard to refuse what won't fit,
and split very large corpora at the source where you can.
