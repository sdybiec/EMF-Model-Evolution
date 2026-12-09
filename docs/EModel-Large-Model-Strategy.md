# Choosing a strategy for a large model

Cambium can upgrade a model in three ways. This page helps you pick one, or a combination, for a model too large to
treat casually.

| Strategy | What it is | Memory | When it runs |
|---|---|---|---|
| **Full-DOM** | `EModelEvolutionModelUpgrader` (or `UpgradingURIConverter`) loads the whole model, migrates it step by step, and saves it. | The whole model, several times its XMI size | Whenever the model is loaded or a batch job runs |
| **The driver, offline** | `PartitionedMigrationDriver` (or its CLI or Maven goal) migrates a [partitioned](EModel-Partitioned-Migration.md) model one partition at a time, verifies it, and publishes every partition at once. | The largest partition, and a bounded number of others | A batch run, before the application uses the new version |
| **Upgrade on load** | `OnLoadUpgrade` migrates each partition as the application's Tessera manager loads it; a drain brings the files on disk to the target. | The application's own working set | As the application runs; the drain whenever you choose |

## Decide

```mermaid
flowchart TD
    A[Does the model, migrated full-DOM, fit the heap you can give it, with headroom?] -->|yes| F[Full-DOM]
    A -->|no| B[Is it partitioned with Tessera, or can it be?]
    B -->|no| X[A larger heap, a model split at the source, or partition it: see Large models]
    B -->|yes| C[Is any step L3, working on the whole model?]
    C -->|yes| Y[Recast the step as L1 or L2, or run it full-DOM once, then partition]
    C -->|no| D[Can the application stop while the model migrates?]
    D -->|yes| R[The driver, offline]
    D -->|no| E[Does the chain hold an L2 step the model has not passed yet?]
    E -->|no| L[Upgrade on load]
    E -->|yes| G[Is the model on the local disk?]
    G -->|yes| H[Upgrade on load: install runs the driver for the L2 step, as a first start that waits]
    G -->|no, in a store| R2[The driver on a local copy for the L2 step, then upgrade on load]
```

The first two questions are the [Large models](EModel-Large-Models.md#does-it-fit-full-dom-or-out-of-core) guide's:
measure the full-DOM peak, and check that the model is, or can be, partitioned. The rest of this page is about the
choice between the driver and upgrade on load.

## The driver, or upgrade on load

| | The driver, offline | Upgrade on load |
|---|---|---|
| **Downtime** | The application waits for the whole migration. | None for L0 and L1 steps: the application starts at once. An L2 step makes the first start wait for the driver run up to it. |
| **When the work is done** | All at once, in a window you choose. | Each partition when it is first loaded; the rest when the drain runs. |
| **Verification** | Built in: the staged model is checked before anything is published (`PartitionVerifier`). | None by itself; run the verifier after the drain. |
| **Atomicity** | All or nothing: the model on disk is the old one until every partition is published together. | Partition by partition: until the drain completes, the model is at mixed versions on disk. |
| **Disk** | A staged copy of the model in the work directory, during the run. | Copies (originals) of the partitions saved before the drain, while the chain holds an L1 step. |
| **Who runs it** | An operator or a pipeline: CLI, Maven goal, or a few lines of Java. | The application, at startup (`OnLoadUpgrade.install`), and a drain it, or a tool with a manager on the model, starts. |
| **A model in an object store** | Not directly: the driver works on local files. | Yes, through Tessera's store, but L2 steps are refused. |
| **Concurrent users of the model** | Readers of the old version, during the run: nothing is touched before the publish. A write made during the run is lost when the migrated model is published, so stop writers first. | Any number of processes, each with the upgrade installed. |
| **Afterwards** | The model is at one version: any tool, the driver included, can work on it. | Until drained, a mixed model: the driver refuses it. |

### Choose the driver when

- **A window is acceptable**, and you want the migration verified and published at once, as one event in your
  release, with a report to keep.
- **A batch operation follows**, such as a repartition, a backup, or another driver run: a model the driver migrated
  is never left mixed.
- **The chain is L2-heavy**, so upgrade on load would run the driver at install anyway.
- **You want the migration out of the application**, run from a pipeline (the Maven goal) or by an operator (the
  CLI): see the [operations runbook](EModel-Partitioned-Migration-Runbook.md).

### Choose upgrade on load when

- **The application must not stop**, or the model is so large that a full migration does not fit a window.
- **Much of the model is rarely read**: those partitions cost nothing until they are loaded or drained.
- **The model is in an object store**, and the chain has no L2 step it has not passed yet.
- **Several processes share the model**: each installs the upgrade, and they find each other's originals in the
  model's store.

### Combine them

- **The driver for the hard part, on load for the rest.** Migrate past the last L2 step with the driver in a
  window; later releases with L0 and L1 steps upgrade on load. `install` does exactly this by itself for a model on
  disk; for a model in a store, run the driver on a local copy.
- **Upgrade on load now, the driver later.** Fine, but drain first: the driver refuses a model left mixed. Drain
  to the version just before the next L2 step if that is why you need the driver.
- **Full-DOM for one step.** An L3 step, run once full-DOM on a machine that holds the model, then partition the
  result and continue out-of-core.

## Before you choose: the model

Whichever you choose, out-of-core needs the model ready for it, in **every** version of the metamodel:

- partitioned on a containment that splits it into many similar pieces, marked as fragmenting;
- containment proxies on in the genmodel, and stable IDs on every object;
- no partition that alone is too large: look for hubs, objects many partitions refer to through an `eOpposite`.

See [What the model needs](EModel-Partitioned-Migration.md#what-the-model-needs) and
[Partition a model that is one file](EModel-Partitioned-Migration.md#partition-a-model-that-is-one-file).

## And the steps

Each step's [locality](EModel-Partitioned-Migration.md#declare-each-steps-locality) decides how it runs either way
([How each locality runs](EModel-Partitioned-Migration.md#how-each-locality-runs)). Writing steps that stay L0 or
L1 keeps every option open: see the [locality cookbook](EModel-Locality-Cookbook.md). What each strategy can't do
yet, by use case: [Limits](EModel-Partitioned-Migration.md#limits-and-when-you-meet-them).

## Walkthroughs

- [The driver](EModel-Partitioned-Example-Walkthrough.md): partition a model, and migrate it through L1, L0 and L2
  steps.
- [Upgrade on load](EModel-On-Load-Example-Walkthrough.md): the same model, upgraded as an application loads it, on
  disk and in an object store.
