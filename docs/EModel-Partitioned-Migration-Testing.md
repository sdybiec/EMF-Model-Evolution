# Testing a partitioned migration

> **How to show that your migration steps do the right thing one partition at a time.** A step that is correct
> full-DOM can still be wrong out-of-core: a value read from the wrong version, a link left dangling, a move
> applied twice. These tests catch that before a real model is migrated. They use only Cambium's published API;
> the [partitioned example](../examples/library-partitioned-example)'s tests do each of them, and are the place to
> copy from. Writing the steps themselves is the [locality cookbook](EModel-Locality-Cookbook.md).

## 1. Test data

Test on a model shaped like the real one, small enough for a test, and partitioned the same way:

- **Generate it** through your generated API (the example's `LibraryGenerator`), with a fixed seed, so a failure
  reproduces. Make the cases your steps care about common: in the example, one loan in five lends a book from
  another branch, so the L1 and L2 steps meet partition boundaries in every run.
- **Or take a copy of a real model**, as it is, if its data is fine to keep in a test.
- **Partition it** as production is partitioned, with `ModelPartitioner.partition(file, base, resourceSet)`, on the
  references the metamodel marks.
- **Give the objects IDs in the one-file model too** (`ModelPartitioner.assignMissingIds(resource)`, then save),
  before both migrations, so the full-DOM and out-of-core results can be compared by ID.

## 2. Out-of-core equals full-DOM

The strongest test: the same model, migrated both ways, gives the same objects with the same values and links.

### With the verifier's fingerprint (no test code to keep)

`PartitionVerifier` computes a fingerprint of a model in Tessera's layout: counts per class, and checksums of every
value and every link, keyed by object ID, so it does not depend on where the partition boundaries fall.
Fingerprint both results and compare:

```java
// Out-of-core: the driver on the partitioned model.
Report report = driver.migrate(base, target, work, PartitionedMigrationDriver.directorySwap(base), options);

// Full-DOM: the same one-file model, upgraded whole, then partitioned for the comparison.
Resource whole = driver.newResourceSet().getResource(URI.createFileURI(file.toString()), true);
EObject migrated = new EModelEvolutionModelUpgrader(evolution).upgrade(whole.getContents().get(0), source, target,
        new BasicMonitor());
Resource out = migrated.eResource();          // its own resource, which holds its IDs: not a new one
out.setURI(URI.createFileURI(fullDomFile.toString()));
out.save(Collections.singletonMap(XMLResource.OPTION_ENCODING, "UTF-8"));
ModelPartitioner.partition(fullDomFile, fullDomBase, driver.newResourceSet());

PartitionVerifier verifier = driver.newVerifier();
List<String> differences = verifier.check(base, spill).fingerprint
        .differences(verifier.check(fullDomBase, spill2).fingerprint);
assertTrue(differences.toString(), differences.isEmpty());
```

Save the migrated root from the resource the upgrade put it in: an XMI resource keeps its objects' IDs, and an
object added to another resource loses them, which shows as every attribute differing.
`Fingerprint.renamed(from, to)` and `without(keys…)` adjust one side for a comparison across versions, such as the
fingerprint of the input against the output's, for a chain that renames or adds features.

### With a dump (shows which object differs)

When the fingerprints differ, a dump says where: one sorted line per object, its ID, class, container's ID,
attribute values and the IDs its references name. The example's `PartitionedLibraryExampleTest.dump` is about forty
lines; copy it. Load every partition of the out-of-core result into one resource set, resolve everything, and
compare its dump with the full-DOM result's:

```java
assertEquals(dump(fullDom(file, target)), dump(loadAll(base)));
```

Include the container in each line: an L2 step's moves change nothing else.

## 3. Verify what the steps copy across partitions

Every out-of-core run verifies the staged model before publishing. In tests, give the verifier what your steps
promise:

```java
options.verifier = driver.newVerifier()
        .join(new PartitionVerifier.Join("Loan", "item", "bookTitle", "title"))   // loan.bookTitle == loan.item.title
        .localCheck(object -> …);                                                  // a problem, or null
Report report = driver.migrate(…, options);
assertEquals(report.verification.problems.toString(), 0, report.verification.problemCount);
assertTrue(report.verification.joinsChecked > 0);
```

- **A join for each value an L1 step copies from another partition.** Assert `joinsChecked > 0`, so a test whose
  data never crosses a boundary does not pass by checking nothing.
- **A local check** for what each object must satisfy on its own after the step.
- Assert on the report too: `passes` (each step ran at the locality you expect), `neighbourReads > 0` for an L1
  step, `objectsMoved == movesPlanned` for an L2 step, `maxResourcesPerPartition == 1` (no step resolved a link
  into another partition).

## 4. Check every value was carried

Run the steps with the value-carry check strict, so a value a step leaves behind without saying so fails the test:

```java
options.valueCarry = ValueCarryPolicy.STRICT;              // the driver
upgrader.setValueCarryPolicy(ValueCarryPolicy.STRICT);     // full-DOM
onLoadOptions.valueCarry = ValueCarryPolicy.STRICT;        // upgrade on load
```

A step that drops or moves a feature's values on purpose says so with `declareHandled(class, feature)` in its
copier ([cookbook](EModel-Locality-Cookbook.md#drop-or-split-a-value-on-purpose)).

## 5. Test upgrade on load

If the application upgrades on load, test it as the application runs: the example's `OnLoadLibraryExampleTest`
does each of these.

- **What the application sees:** install the upgrade on a manager, load partitions through it, and assert their
  classes are the target version's and the steps' values are there.
- **Only what it loads is upgraded:** `getPartitionsUpgradedOnLoad()` counts the partitions it touched, not the
  model.
- **A drain stopped part way, then finished by a new manager**, as after a restart: `status()` before and after,
  and `isComplete()` at the end. With an L1 step this exercises the originals, read by the second manager.
- **The drained model verifies**, with the same verifier and joins as the driver's run.
- **For a model in a store**, the same on Tessera's `InMemoryS3Api`: the upgrade must work with nothing of the
  model on the local disk.

## 6. Property-test single steps

Generated test data has the shapes you thought of. Random instances find the others: an attribute left unset, an
empty list, an object of a subclass in an unexpected place. Cambium's acceptance harness runs every step of its
lineages on random instances of the source version (`StepPropertyTest`, with `RandomInstances`), checking that each
step:

- does not fail;
- carries every value across, with the check strict;
- keeps every copied object's ID;
- gives the same result twice on the same input.

`RandomInstances` builds a valid random instance of any metamodel from a seed: a containment tree, attributes of
the right types, references to objects of the right classes. It is in Cambium's test sources, not a published
artifact; copy it and `StepPropertyTest` into your tests (EPL-2.0) and point them at your evolution. Report the
seed with every failure, so it can be run alone. On Cambium's Library corpus it found a step that failed on a
writer without a name, and three attributes a step dropped without saying so.

## 7. In CI

- Keep the full-DOM comparison and the on-load test in the build: they take seconds on a model of a few dozen
  partitions.
- Rehearse the real migration on a copy of production with a dry run (`--dry-run`, `-Demf.dryRun=true`), as the
  [runbook](EModel-Partitioned-Migration-Runbook.md#1-rehearse-on-a-copy) describes: the verifier runs on the
  real data, and nothing is published.
