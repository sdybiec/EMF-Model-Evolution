# Upgrade-on-load walkthrough

> **An application that upgrades its model as it uses it.** This walks through `OnLoadLibraryExample` in
> [`examples/library-partitioned-example`](../examples/library-partitioned-example): an application opens a
> partitioned ExtLibrary model at 1.0.0 through Tessera, works with it at 2.0.0 straight away, and lets a drain bring
> the files there, across a restart. Then a release with a step that moves objects between partitions, and the same
> model kept in an object store. Each section is one step of `OnLoadLibraryExample.run` or `runInStore`. The
> reference is [Upgrade on load](EModel-Partitioned-Migration.md#upgrade-on-load); the
> [partitioned example walkthrough](EModel-Partitioned-Example-Walkthrough.md) covers the model, its steps, and
> migrating it offline with the driver.

Why upgrade on load rather than migrate first? The application starts at once on a model of any size: each
partition is migrated when it is first loaded, which only costs the partitions the application touches, and the
files converge in the background. See [Choosing a strategy](EModel-Large-Model-Strategy.md) for when it fits.

## 1. A model at 1.0.0, in partitions

```java
Path file = dir.resolve("library-1.0.0.xmi");
LibraryGenerator.generate(file, branches, 42);
ModelPartitioner.Result partitioned = PartitionedLibrary.get().partition(file, base);
String rootId = partitioned.rootPartition;
```

As in the [partitioned example](EModel-Partitioned-Example-Walkthrough.md#4-partition-it): one partition per branch
library under `base/partitions/`, and the root another. The application needs the root partition's ID to open the
model; an application that already uses Tessera has it.

## 2. Install the upgrade, then open the model

The application opens the model as it always does, through a Tessera `DefaultPartitionManager` that knows the
packages of the version it works with, 2.0.0. The one new line installs the upgrade, before anything is loaded:

```java
DefaultPartitionManager manager = new DefaultPartitionManager(URI.createFileURI(base.toString()));
manager.resourceSet().getPackageRegistry().put(PartitionedLibrary.V2_0_0, v2_0_0Package);

OnLoadUpgrade upgrade = OnLoadUpgrade.install(manager, base, library.getEvolution(), v2_0_0);
System.out.println(upgrade.status());   // 9 partitions, 9 not yet at 2.0.0: {1.0.0=9}
```

`install` reads each partition's version from its root element only, checks that the chain from it to 2.0.0 can
run on load, and puts the upgrade in front of the manager's loading. The chain here is 1.0.0 → 1.1.0 (L1) → 2.0.0
(L0): both run as partitions load ([How each locality runs](EModel-Partitioned-Migration.md#how-each-locality-runs)).
Nothing is migrated yet.

## 3. Work with it

```java
try (DefaultEvictionManager.Operation operation = manager.operation()) {
    Library system = (Library) manager.attachModel(rootId).root();   // the generated 2.0.0 Library
    Library branch = system.getBranches().get(0);                     // loads that branch, at 2.0.0
    for (Loan loan : branch.getLoans()) {
        System.out.println(loan.getBookTitle() + ", " + loan.getDurationDays() + " days");
    }
}
```

The application's code is 2.0.0 code: `getBookTitle()` and `getDurationDays()` are features 1.0.0 doesn't have.
Each partition is migrated as Tessera loads it:

- the root, when the model is attached, and the first branch, when `getBranches().get(0)` resolves it: two
  partitions, so `upgrade.getPartitionsUpgradedOnLoad()` is 2, and the other seven are not touched;
- the 1.0.0 → 1.1.0 step is L1: a loan's new `bookTitle` is its book's title, and a loan's book is in another
  branch one time in five. It reads that branch **as it was before the upgrade**, at 1.0.0, through a reader of its
  own, not through the application's manager, so the application's memory holds only what it uses.

Reading does not rewrite a file: `status()` still says all nine are at 1.0.0 on disk. A partition is written at
2.0.0 when the application saves it, or by the drain.

## 4. Drain, and stop part way

The drain upgrades and saves every partition still at an older version, one at a time, each in its own operation of
the manager. Here it stops half way, as a shutdown would, through its monitor:

```java
BasicMonitor monitor = new BasicMonitor();
OnLoadUpgrade.DrainReport report = upgrade.drain((partition, drained) -> {
    if (drained >= partitions / 2) {
        monitor.setCanceled(true);
    }
}, monitor);
// 4 drained, 0 already at the target, cancelled; 9 partitions, 5 not yet at 2.0.0: {1.0.0=5, 2.0.0=4}
```

The model on disk is now **mixed**: four partitions at 2.0.0, five at 1.0.0. That is fine for upgrade on load,
which takes each partition from its own version. The driver would refuse it until the drain finishes
([Every partition at one version](EModel-Partitioned-Migration.md#every-partition-at-one-version-for-the-driver)).

Before the drain overwrote each of the four, the upgrade kept a copy of it as it was, in
`base/.cambium/originals/`: the L1 step of a partition still at 1.0.0 may yet read it at 1.0.0.

## 5. Restart, and finish

After a restart the application does what it did at the start: a new manager, and the upgrade installed on it.

```java
DefaultPartitionManager restarted = …;
OnLoadUpgrade again = OnLoadUpgrade.install(restarted, base, library.getEvolution(), v2_0_0);
again.status();                          // 9 partitions, 5 not yet at 2.0.0: {1.0.0=5, 2.0.0=4}
again.drain(null, null);                 // 5 drained
again.status().isComplete();             // true
```

The five left are migrated as before; their L1 step reads the four already at 2.0.0 from the originals. The drain
that completes the model deletes the originals. The example then checks the drained model as the driver checks
its own: `library.verifier().check(base, spill)` finds no problem, and every loan's title matches its book's.

## 6. A release with a step that moves objects

The next release targets 2.1.0, whose step moves each loan to the branch that holds its book (L2,
[the partitioned example](EModel-Partitioned-Example-Walkthrough.md#2-the-steps-and-their-locality)). That can't
happen one partition at a time, so `install` runs the driver over the whole model first, before anything loads:

```java
DefaultPartitionManager next = …;        // knows the 2.1.0 package
OnLoadUpgrade moved = OnLoadUpgrade.install(next, base, library.getEvolution(), v2_1_0);
moved.getDriverReport().objectsMoved;    // 15 loans moved
moved.status();                          // 9 partitions, 0 not yet at 2.1.0
```

So the first start of a release with an L2 step waits for a migration of the whole model up to that step. Steps
after it would run on load again. Install the upgrade before the manager loads anything, and with the model at one
version, as here after the drain; [L2 steps on load](EModel-Partitioned-Migration.md#l2-steps-on-load) lists what
else to plan for.

## 7. The same model in an object store

`runInStore` does sections 1–5 with the model in an object store, and nothing of it on the local disk. It uses
Tessera's in-memory S3, where an application would use `HttpS3Api` on a bucket:

```java
InMemoryS3Api s3 = new InMemoryS3Api("library-bucket");     // or new HttpS3Api(endpoint, bucket, region, …)
// … the partitions and Tessera's sidecars uploaded under models/library/ …

DefaultPartitionManager manager = new DefaultPartitionManager(URI.createURI("s3://library-bucket/models/library"));
manager.installStore(new S3PartitionStore(s3));              // before the upgrade, which reads through it
OnLoadUpgrade upgrade = OnLoadUpgrade.install(manager, localState, library.getEvolution(), v2_0_0);
```

The differences from the model on disk:

- **`base` is a local directory for the upgrade's own state.** The upgrade finds the partitions through the store,
  with Tessera's `manager.storedPartitions()`, and reads, writes and drains them through it.
- **The originals are kept in the store**, under `models/library/.cambium/originals/`, beside the partitions. So the
  process after the restart, with its own local state directory (as another machine would have), finds them, and
  the local state stays empty.
- **An L2 step is refused** at `install`, naming the step: the driver run it needs works on local files. Migrate a
  local copy past it with the driver and upload that.

## Check it

`OnLoadLibraryExampleTest` runs both:

- **on disk:** the application's work upgrades what it loads and nothing else; the two drains together cover every
  partition; the drained model verifies, every loan's title checked; the originals are gone; and the install for
  2.1.0 moves loans with the driver;
- **in the store:** the same, with nothing of the model, nor of its originals, in the local state directory.

## Where to go next

- **Your own application:** [Upgrade on load](EModel-Partitioned-Migration.md#upgrade-on-load), and the steps'
  localities: [Declare each step's locality](EModel-Partitioned-Migration.md#declare-each-steps-locality).
- **Whether to upgrade on load at all:** [Choosing a strategy](EModel-Large-Model-Strategy.md).
- **What it can't do yet, by use case:** [Limits](EModel-Partitioned-Migration.md#limits-and-when-you-meet-them).
