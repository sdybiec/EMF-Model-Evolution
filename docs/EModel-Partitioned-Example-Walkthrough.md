# Partitioned example walkthrough

> **From one large file to a migrated, partitioned model.** This walks through
> [`examples/library-partitioned-example`](../examples/library-partitioned-example): an Extended Library model
> whose code is generated at build time, partitioned by Tessera one partition per branch library, and migrated
> 1.0.0 → 1.1.0 → 2.0.0 one partition at a time. Each section is one step of `PartitionedLibraryExample.run`.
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
`…partitioned.model.v1_0_0`, `v1_1_0` and `v2_0_0`. In the generated `LibraryImpl`, `branches` is an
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
Report report = library.driver().migrate(base, PartitionedLibrary.V2_0_0, dir.resolve("work"),
        PartitionedMigrationDriver.directorySwap(base), options);
```

The driver works through these stages:

1. **Version and passes.** It reads the version from the partitions and plans the chain: one pass,
   `1.0.0 -> 1.1.0 (L1) -> 2.0.0 (L0)`, because an L1 step can only start a pass.
2. **One partition at a time.** It loads each partition alone and runs both steps on it, with each copier in
   partition scope:
   - a reference into another partition is carried across as a proxy of the 2.0.0 class, with the same URI;
   - nothing else is loaded, and `report.maxResourcesPerPartition` is 1.
3. **Staging.** It stages each result in `work/` with a journal, so a failed run can resume.
4. **Verification.** It checks the staged model one partition at a time: links, versions and opposites, and, through
   the verifier's join, that every loan's `bookTitle` is its book's title, wherever the book is.
5. **Publishing.** It swaps the staged `partitions/` in for the live one.

## 6. Check it

`PartitionedLibraryExampleTest` checks three things:

- **The result equals the full-DOM migration of the same file,** object by object and keyed by ID. The full-DOM
  migration is the same steps with the copiers out of partition scope.
- **It is generated code all the way through.** Every migrated root is the generated 2.0.0 `Library`. The root
  partition's `branches` is the generated resolving list, holding each branch as a proxy until it is touched.
- **The command line does the same** (`PartitionedUpgradeCli` with the example's
  `LibraryBatchUpgradeConfigurer` and `--partition`).

## Where to go next

- **Size it.** Run `PartitionedLibraryExample` with more branches and a small `-Xmx`, and watch the heap follow the
  largest partition.
- **Your own model:** [What the model needs](EModel-Partitioned-Migration.md#what-the-model-needs), then
  [Declare each step's locality](EModel-Partitioned-Migration.md#declare-each-steps-locality).
- **A bigger lineage:** the dynamic Library example partitions the Gutenberg corpus on `Library.writers`. Every step
  but one is L0 there ([README](../examples/library-dynamic-example/README.md)).
