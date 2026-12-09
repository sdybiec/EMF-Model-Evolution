# Writing steps for partitioned models: a cookbook

> **Recipes for migration steps that run one partition at a time.** Each recipe is a change you might need to make
> between two versions of a metamodel, the step that makes it, and the locality to declare. The classes are defined
> in [Declare each step's locality](EModel-Partitioned-Migration.md#declare-each-steps-locality), and
> [How each locality runs](EModel-Partitioned-Migration.md#how-each-locality-runs) says what the driver and upgrade
> on load do with each. The code is from
> [`examples/library-partitioned-example`](../examples/library-partitioned-example) unless it says otherwise.

The rule behind every recipe: **declare the least demanding class that is true of everything the step does**, its
copier's overrides and its `finalize` hook included. A lower class keeps more options open: L0 and L1 steps run on
load and in the driver's passes; an L2 step makes upgrade on load run the driver first; an L3 step runs only
full-DOM.

## L0: what a step can do with its own partition

### Rename a class or a feature

A `NameMatchingVersionCopier` copies everything whose name is unchanged; declare what was renamed:

```java
public class ExtLibraryCopierV1_1_0 extends BaseExtLibraryCopier {   // a NameMatchingVersionCopier
    public ExtLibraryCopierV1_1_0(EModel targetEModel) {
        super(targetEModel);
        declareFeatureRename("Book", "pages", "pageCount");
    }
}
```

Added features get their defaults, removed ones are dropped, and an enum's literals are matched by name. Anything
else the copier needs, such as a value converted to a new type, goes in an override or in `finalize`, on the
object being copied. That's L0: `@MigrationLocality(Locality.L0)`.

### Compute a new value from the object's own values

`finalize` runs once per partition out-of-core, with that partition's root, after the copy. Walk the copier's
entries, and skip proxies, which stand for objects in other partitions:

```java
@Override
public void finalize(EObject sourceRoot, EObject copiedRoot) {
    for (Map.Entry<EObject, EObject> entry : entrySet()) {
        if (entry.getKey() instanceof Loan && !entry.getKey().eIsProxy()) {
            Loan loan = (Loan) entry.getKey();
            ((v2_0_0.extlib.Loan) entry.getValue())
                    .setDurationDays((int) ((loan.getDueDate() - loan.getCheckoutDate()) / DAY_MILLIS));
        }
    }
}
```

Still L0: the value comes from the loan itself.

### Drop or split a value on purpose

The [run-time value-carry check](EModel-Developer-On-Ramp.md) (`ValueCarryPolicy.WARN` or `STRICT`) reports every
value a step leaves behind. When the step carries a feature's values itself, into other features, or drops them
because the target version removed the feature, say so in the copier's constructor:

```java
declareHandled("Writer", "name");   // split into firstName and lastName by finalize
declareHandled("Library", "*");     // every feature of a class the target version removed
```

`declareHandled` changes nothing in what is copied; it only tells the check that the loss is intended.

## L1: reading another partition

### Read a value from an object in another partition

A step that reads an object a link points to, possibly in another partition, is L1. Read the link **without
resolving it**, then ask the copier for the object through `neighbour`:

```java
EObject item = (EObject) loan.eGet(ExtLibraryPackage.Literals.LOAN__ITEM, false);   // a proxy if elsewhere
Book book = (Book) neighbour(item);
if (book != null) {
    ((v1_1_0.extlib.Loan) entry.getValue()).setBookTitle(book.getTitle());
}
```

- Out-of-core, `neighbour` reads the book's partition through a bounded reader, at the step's **source** version,
  without loading it into the partition being migrated. On load, it reads the partition as it was before the
  upgrade. Full-DOM, it returns the book itself.
- **Read only:** do not keep the returned object, change it, or copy it. The reader may unload it at any time.
- Declare `@MigrationLocality(Locality.L1)`. Each L1 step starts a pass of its own in the driver, so the
  partitions it reads are all at its source version.
- **Check what it copied** with a verifier join, so a run that got it wrong is not published:
  `new PartitionVerifier.Join("Loan", "item", "bookTitle", "title")` checks `loan.bookTitle == loan.item.title`
  wherever the book is.

### Keep `finalize` and overrides from resolving

The commonest mistake: a `finalize` hook, or a copier override, that navigates a link with resolution on.
Out-of-core, that loads another partition into the one being migrated, and the driver stops it: "loaded N
resources, not only the partition". Instead:

- read single references with `eGet(feature, false)`;
- read many-valued ones through `((InternalEList<?>) object.eGet(feature, false)).basicList()`, which does not
  resolve its elements;
- for a value an object elsewhere holds, use `neighbour`, and declare L1;
- never call `EcoreUtil.resolveAll`, or iterate `eAllContents()` across a containment that holds partitions
  (use `EcoreUtil.getAllProperContents(root, false)`).

A copier that only matches names and declared renames never resolves: it carries every link into another partition
across as a proxy of the next version's class, with the same URI.

## L2: moving objects between partitions

A step that gives an object a new parent is L2, in the same partition or another. It implements `MovePlanner`,
which says what moves where; the copier copies as usual, and the moves are applied after it.

### Move an object to a parent a link points to

ExtLibrary 2.1.0 keeps a loan in the branch that holds its book:

```java
@MigrationLocality(Locality.L2)
public class ExtLibraryMigratorV2_0_0 extends CopierMigrator implements MovePlanner {
    @Override
    public void planMoves(EObject root, MovePlan plan) {
        for (Iterator<EObject> it = EcoreUtil.getAllProperContents(Collections.singleton(root), false); it.hasNext();) {
            if (it.next() instanceof Loan loan) {
                EObject book = (EObject) loan.eGet(ExtLibraryPackage.Literals.LOAN__ITEM, false);
                if (book != null && book.eIsProxy()) {
                    plan.moveToContainerOf(loan, book, "loans");    // the parent is reachable only through a proxy
                } else if (book != null && book.eContainer() != loan.eContainer()) {
                    plan.move(loan, book.eContainer(), "loans");    // the parent is in this partition
                }
            }
        }
    }
}
```

- `planMoves` gets **one partition's root, at the source version**, and must not resolve a link into another
  partition; the driver stops a planner that does.
- `plan.move(object, newParent, feature)` names the new parent: in this partition, or as a proxy.
- `plan.moveToContainerOf(object, anchor, feature)` names an object whose container is the new parent, for a parent
  you can only reach through a proxy, such as "the branch that holds this loan's book".
- The feature is the containment's name **in the target version**.
- Planning a move for an object already under its new parent is harmless: it moves nothing.
- Full-DOM, the same `planMoves` is given the whole model's root, and the plan is applied to the copy.

### Move an object into its own partition

An object moved into a containment that holds partitions elsewhere in the model, or that the target version marks
as fragmenting, becomes a partition of its own, as Tessera would make it for an application. Nothing in the plan
says so: mark the containment in the target version's `.ecore`.

### Move an object that roots a partition

A moved object can be a partition's root (a branch moved under another branch, say). Plan it like any other; the
driver knows, from the plan phase, what held it.

### Rename a fragmenting reference

Not a move: every object stays where it is, under a containment with a new name. If the target version's `.ecore`
marks the renamed containment as fragmenting, the step is L0, with a declared rename.

## L3, and how to avoid it

A step that needs the whole model is L3, and runs only full-DOM. Most can be recast.

### Precompute what is global, outside the chain

Merging duplicates across the model (writers with the same name in different branches, say) needs to know every
duplicate. Split the knowing from the doing:

1. **Before the migration,** a small program reads the partitions one at a time and writes a table: for each
   duplicate, the canonical object's partition file and ID. It holds only the table in memory.
2. **The step** loads the table once (in its constructor, or `createCopier`) and, in each partition, rewrites its
   own links to a duplicate as proxies to the canonical object, and does not copy the duplicates it holds. Each
   partition's work then depends only on that partition and the table: L0.
3. **The verifier** catches a link left pointing at a duplicate that is no longer there, and nothing is published.

This works for links without an `eOpposite`. Where a redirected link has one (a book's `author`, opposite a writer's
`books`), the canonical object's side must gain the redirected objects too, in its own partition: give the table
those as well, so the canonical object's partition adds them when it is copied. The verifier checks that every
`eOpposite` points back.

The same shape works for numbering across the model (the table holds the next number for each partition) and for
totals (a first pass counts per partition; the step adds the counts).

### Recast it as L2

If what is global is only *where objects go*, a `MovePlanner` often decides it from one partition and proxies:
Tessera rewrites the links to moved objects wherever they are.

### Or run that one step full-DOM

Migrate past the L3 step full-DOM on a machine that holds the model, partition the result, and let the driver or
upgrade on load take the steps after it.

## Test the step out-of-core

- **Compare with full-DOM.** Migrate a generated model both ways and compare, object by object, keyed by ID,
  container included: the partitioned example's `PartitionedLibraryExampleTest` does this for every step.
- **Verify** the out-of-core result with the joins your L1 steps need: zero problems.
- **Run the value-carry check strictly** (`ValueCarryPolicy.STRICT`) in tests, so a value a step drops without
  declaring it fails the test.
- **Property-test single steps** on random instances of the source version (`RandomInstances`, in the acceptance
  harness): no failure, no value lost, IDs kept, the same result twice.

See also [Limits, and when you meet them](EModel-Partitioned-Migration.md#limits-and-when-you-meet-them) for what
each class can't do yet, by use case.
