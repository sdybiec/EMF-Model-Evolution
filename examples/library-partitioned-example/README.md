# Library — partitioned / out-of-core example

The **out-of-core** Cambium example: an Extended Library model too large to load at once, in the real version,
split into partitions and migrated one partition at a time. It uses
[`emodel-partitioning`](../../emodel-partitioning) and [Tessera](https://sdybiec.github.io/EMF-Model-Partitioning/),
on **generated** model code.

> Walkthrough: [`docs/EModel-Partitioned-Example-Walkthrough.md`](../../docs/EModel-Partitioned-Example-Walkthrough.md).
> Guide: [Migrating partitioned models](../../docs/EModel-Partitioned-Migration.md).

## What's here

- **`src/main/resources/model/www.humanfactor.com/ExtLibrary/<version>/`**: three versions, 1.0.0, 1.1.0 and
  2.0.0. Each has an `extlibrary.ecore`, in which `Library.branches` is marked as fragmenting
  (`http://humanfactor.com/emf/partitioning`, `fragments=true`), and an `extlibrary.genmodel` with
  `containmentProxies="true"`.
- **Generated code, not committed.** ModelForge (`modelforge-maven-plugin`, `generate-all`) generates each
  version's model code at `generate-sources` into `target/generated-sources/model`. With `containmentProxies`, the
  generated `Library.branches` is a resolving containment list that can hold a branch stored in another partition.
- **`upgrade/` and `migrator/`**: the two steps, as type-safe copiers over the generated classes.

  | Step | Change | Locality |
  |---|---|---|
  | 1.0.0 → 1.1.0 | new `Loan.bookTitle`, the lent book's title; the book is in another partition one time in five | L1 |
  | 1.1.0 → 2.0.0 | `Book.pages` renamed `pageCount` (a declared rename); new `Loan.durationDays`, from the loan's dates | L0 |

- **`runtime/`**:
  - `PartitionedLibraryEvolutionBuilder`, the lineage over the generated packages;
  - `PartitionedLibrary`, the bootstrap, with the driver, a verifier that checks every loan's title against its
    book, and the partitioner;
  - `LibraryBatchUpgradeConfigurer`, for the command line.
- **`data/LibraryGenerator`** writes a model of any size through the generated 1.0.0 API, as one XMI file without
  IDs.
- **`PartitionedLibraryExample`** runs it all: generate, partition, migrate, verify, publish.

## Run it

```
mvn -pl examples/library-partitioned-example -am install -DskipTests
java -cp "$(mvn -q -pl examples/library-partitioned-example dependency:build-classpath -Dmdep.outputFile=/dev/stdout):examples/library-partitioned-example/target/classes" \
    com.humanfactor.emf.emodel.example.library.partitioned.PartitionedLibraryExample target/partitioned 200
```

You can also run it from the command line, partitioning first:

```
java … com.humanfactor.emf.emodel.partitioning.PartitionedUpgradeCli \
    --configurer com.humanfactor.emf.emodel.example.library.partitioned.runtime.LibraryBatchUpgradeConfigurer \
    --model target/library --partition target/library-1.0.0.xmi
```

`PartitionedLibraryExampleTest` covers three things:
- it compares the out-of-core result with the full-DOM migration of the same file, object by object;
- it checks that the migrated model is the generated classes, with branches held as proxies in a resolving list;
- it runs the command line.
