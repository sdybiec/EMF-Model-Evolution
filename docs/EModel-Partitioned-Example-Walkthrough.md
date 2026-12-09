# Partitioned example walkthrough

> **From one large file to a migrated, partitioned model.** This walks through
> [`examples/library-partitioned-example`](../examples/library-partitioned-example): an Extended Library model
> whose code is generated at build time, partitioned by Tessera one partition per branch library, and migrated
> 1.0.0 → 1.1.0 → 2.0.0 → 2.1.0 one partition at a time, with a step that moves objects between partitions on the
> way. Each section is one step of `PartitionedLibraryExample.run`. To upgrade the same model as an application
> loads it instead, see the [upgrade-on-load walkthrough](EModel-On-Load-Example-Walkthrough.md).
> The reference for everything used here is [Migrating partitioned models](EModel-Partitioned-Migration.md).

## 1. The model, ready to be partitioned

Each version lives under `src/main/resources/model/www.humanfactor.com/ExtLibrary/<version>/` as an `.ecore` and a
`.genmodel`. Two details make a model partitionable:

**The fragmenting reference is marked** in every version's `.ecore`, so Tessera knows where partitions start and
the driver can check that no step moves anything across:

```xml
<eStructuralFeatures xsi:type="ecore:EReference" name="branches" upperBound="-1"
    eType="#//Library" containment="true" eOpposite="#//Library/parentBranch">
  <eAnnotations source="http://humanfactor.com/emf/partitioning">
    <details key="fragments" value="true"/>
  </eAnnotations>
</eStructuralFeatures>
```

**The genmodel sets `containmentProxies="true"`**, so the generated containment lists can hold a child that
lives in another file:

```xml
<genmodel:GenModel … modelName="ExtLibrary" containmentProxies="true" …>
```

ModelForge generates each version's code at `generate-sources` (`generate-all` over `model/`), into
`…partitioned.model.v1_0_0`, `v1_1_0`, `v2_0_0` and `v2_1_0`. In the generated `LibraryImpl`, `branches` is an
`EObjectContainmentWithInverseEList.Resolving`: without the genmodel flag it would be a list that cannot hold a
proxy, and Tessera would refuse to partition on it.

## 2. The steps, and their locality

Two `CopierMigrator`s, each with a type-safe copier over the generated classes, and each declaring how far it
reaches:

```java
@MigrationLocality(Locality.L1)
public class ExtLibraryMigratorV1_0_0 extends CopierMigrator { … }   // 1.0.0 → 1.1.0
```

1.0.0 → 1.1.0 gives each loan the title of the book it lends. A loan's book is in another branch one time in five,
so this step reads other partitions: **L1**. It reads the book without resolving it, then asks for it through
`neighbour`. Out-of-core, the driver's reader loads the book's partition, and keeps at most four partitions
resident. Full-DOM, it is the book itself:

```java
EObject item = (EObject) loan.eGet(ExtLibraryPackage.Literals.LOAN__ITEM, false);
Book book = (Book) neighbour(item);
if (book != null) {
    ((v1_1_0.extlib.Loan) entry.getValue()).setBookTitle(book.getTitle());
}
```

1.1.0 → 2.0.0 renames `Book.pages` to `pageCount` with a declared rename, and sets each loan's `durationDays` from
its own dates. It reads and writes only what it copies: **L0**.

2.0.0 → 2.1.0 changes where a loan belongs: in the branch that holds the book it lends. The metamodels are the
same, so the copier copies by name; what changes is the containment of every loan of a book in another branch.
Such a loan moves to that branch, which in a model partitioned per branch is another partition: **L2**. An L2 step
says which objects move where, by implementing `MovePlanner`:

```java
@MigrationLocality(Locality.L2)
public class ExtLibraryMigratorV2_0_0 extends CopierMigrator implements MovePlanner {
    @Override
    public void planMoves(EObject root, MovePlan plan) {
        for (Iterator<EObject> it = EcoreUtil.getAllProperContents(Collections.singleton(root), false); it.hasNext();) {
            if (it.next() instanceof Loan loan) {
                EObject book = (EObject) loan.eGet(ExtLibraryPackage.Literals.LOAN__ITEM, false);
                if (book != null && book.eIsProxy()) {
                    plan.moveToContainerOf(loan, book, "loans");   // the branch that holds the book
                } else if (book != null && book.eContainer() != loan.eContainer()) {
                    plan.move(loan, book.eContainer(), "loans");
                }
            }
        }
    }
}
```

`planMoves` gets one partition's root at 2.0.0 and must not resolve a link into another partition: a book in
another branch is a proxy, so the loan moves to *the container of* that proxy, which the driver finds when it
applies the move. Full-DOM, the same plan is applied to the whole model.

The scaffold writes these declarations when it can tell (`new-migrator`, `-Demf.locality`).

## 3. Generate a model, as one file

`LibraryGenerator` writes a library system through the generated 1.0.0 API, to one XMI file with no IDs:
- ten system-wide writers in the root;
- the given number of branches, each with writers, books, staff, borrowers and loans.

```java
int objects = LibraryGenerator.generate(file, branches, 42);
```

That is how most models start: one file, links by path.

## 4. Partition it

```java
ModelPartitioner.Result partitioned = library.partition(file, base);
// = ModelPartitioner.partition(file, base, driver.newResourceSet())
```

With no references named, `ModelPartitioner` partitions on the ones the metamodel marks, so each branch library
becomes `base/partitions/<branchId>.xmi`, and the root another. It also does two other things:
- it loads with IDREF resolution deferred, which keeps loading a large file linear;
- it gives every object a UUID, because the links between partitions name objects by ID.

## 5. Migrate, one partition at a time

```java
PartitionedMigrationDriver.Options options = new PartitionedMigrationDriver.Options();
options.verifier = library.verifier();
Report report = library.driver().migrate(base, PartitionedLibrary.V2_1_0, dir.resolve("work"),
        PartitionedMigrationDriver.directorySwap(base), options);
```

The driver works through these stages:

1. **Version and passes.** It reads the version from the partitions and plans the chain in two passes:
   `1.0.0 -> 1.1.0 (L1) -> 2.0.0 (L0)`, because an L1 step can only start a pass, and `2.0.0 -> 2.1.0 (L2)`, because
   an L2 step is a pass of its own.
2. **One partition at a time.** In the first pass it loads each partition alone and runs both steps on it, with
   each copier in partition scope:
   - a reference into another partition is carried across as a proxy of the next version's class, with the same URI;
   - the L1 step reads a loan's book through `neighbour`, which loads the book's partition into a bounded reader,
     not into the partition being migrated, so `report.maxResourcesPerPartition` is 1.
3. **The moves.** The second pass runs in three phases:
   - **plan:** each partition, alone, is given to `planMoves`, and the moves are kept in `work/`;
   - **copy:** every partition is copied to 2.1.0 in place;
   - **move:** a Tessera manager opens the staged model and moves each loan under its book's branch. Tessera's save
     writes the partitions that changed, rewrites the links to each moved loan wherever they are, and updates its
     catalog and indexes, which are published with the partitions. `report.objectsMoved` counts the loans.
4. **Staging.** It stages each result in `work/` with a journal, so a failed run can resume.
5. **Verification.** It checks the staged model one partition at a time: links, versions and opposites, and, through
   the verifier's join, that every loan's `bookTitle` is its book's title, wherever the book is.
6. **Publishing.** It swaps the staged `partitions/` in for the live one.

## 6. Check it

`PartitionedLibraryExampleTest` checks three things:

- **The result equals the full-DOM migration of the same file,** object by object and keyed by ID, container
  included, to 2.0.0 and through the moves to 2.1.0. The full-DOM migration is the same steps with the copiers out
  of partition scope, and the moves applied to the whole model.
- **It is generated code all the way through.** Every migrated root is the generated 2.1.0 `Library`, and every
  loan is in the branch that holds its book. The root
  partition's `branches` is the generated resolving list, holding each branch as a proxy until it is touched.
- **The command line does the same** (`PartitionedUpgradeCli` with the example's
  `LibraryBatchUpgradeConfigurer` and `--partition`).

## Where to go next

- **Upgrade it as an application loads it,** instead of migrating it first: the
  [upgrade-on-load walkthrough](EModel-On-Load-Example-Walkthrough.md).

- **Size it.** Run `PartitionedLibraryExample` with more branches and a small `-Xmx`, and watch the heap follow the
  largest partition.
- **Your own model:** [What the model needs](EModel-Partitioned-Migration.md#what-the-model-needs), then
  [Declare each step's locality](EModel-Partitioned-Migration.md#declare-each-steps-locality).
- **A bigger lineage:** the dynamic Library example partitions the Gutenberg corpus on `Library.writers`. Every step
  but one is L0 there ([README](../examples/library-dynamic-example/README.md)).
