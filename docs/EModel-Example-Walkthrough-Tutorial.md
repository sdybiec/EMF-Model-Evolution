# EModel Example Walkthrough — the two Library examples

Cambium ships **two** worked examples that evolve the **same** model — a library of books, writers and
patrons — across the same nine-step lineage from `0.5.0` to `2.4.0`. They differ in exactly one axis:

- **`examples/library-dynamic-example`** — the model is `.ecore` only (loaded dynamically, no generated
  Java) and instances are upgraded with a **reflective** copier series.
- **`examples/library-generated-example`** — the model is **generated Java** (genmodel-driven) and instances
  are upgraded with a **type-safe** copier series.

Because everything else is held constant — same corpus, same migration scenarios, same runtime seam — reading
the two side by side is the fastest way to understand what the framework does for you and where the two
authoring styles diverge. This walkthrough follows both at once, forking only where they genuinely differ.

> Prerequisite reading: [`EModel-Tutorial.md`](EModel-Tutorial.md) (the concepts) and
> [`EModel-Runtime-Integration-SE-Tutorial.md`](EModel-Runtime-Integration-SE-Tutorial.md) (the raw upgrade
> seam these examples wrap). This document is the *applied* version of that runtime tutorial.

---

## 1. The shared spine — one lineage, nine scenarios

Both examples evolve the identical lineage. Every version's namespace URI is
`http://www.humanfactor.com/Library/<version>`, and the framework detects a loaded instance's version from
that root nsURI (a `0.5.0` instance carries its version in an attribute instead, which the second version
extractor handles).

```mermaid
flowchart LR
  V050["0.5.0"] -->|V0_5_0| V060["0.6.0"] -->|V0_6_0| V100["1.0.0"] -->|V1_0_0| V110["1.1.0"]
  V110 -->|V1_1_0| V200["2.0.0"] -->|V2_0_0| V210["2.1.0"] -->|V2_1_0| V215["2.1.5"]
  V215 -->|V2_1_5| V220["2.2.0"] -->|V2_2_0| V230["2.3.0"] -->|V2_3_0| V240["2.4.0"]
```

The nine steps are chosen to exercise a spread of real migration scenarios — the full catalogue, with the
schema change each one makes, is in [`Library-Evolution-Test-Cases.md`](Library-Evolution-Test-Cases.md). The
highlights:

| Step | Scenario |
|---|---|
| 0.5.0 → 0.6.0 | attribute **split** (one `version` string → three typed ints) |
| 0.6.0 → 1.0.0 | attribute **drop** (version moves into the nsURI) |
| 1.0.0 → 1.1.0 | attribute **parse/split** (`Writer.name` → first/last + birth/death) + object **de-dup** |
| 1.1.0 → 2.0.0 | **reference restructuring** (`books` → `borrowedBooks` + `returnedBooks`) |
| 2.0.0 → 2.1.0 | **new nested subpackage** (`Person`) + populate `patrons` from data |
| 2.1.0 → 2.1.5 | **subpackage version bump** (`Person/1.0.0 → 1.0.5`) + assign `memberId` |
| 2.1.5 → 2.2.0 | **relocate a type** (`Person` nested → external `Person/1.1.0`) |
| 2.2.0 → 2.3.0 | passthrough onto the version-free "current" model |
| 2.3.0 → 2.4.0 | **containment merge** (inverse of the 2.0.0 split) + **attribute type change** (`pages` int→string) |

Each example ships a real ~4 MB instance at the oldest version, `instances/gutenberg-0.5.0.library`, so a
single upgrade run drives the whole chain.

> **How "equivalent" is verified.** Each example's acceptance test upgrades that 0.5.0 instance to 2.4.0 and
> compares the result against the committed `gutenberg-2.4.0.library` golden. The generated example matches it
> exactly (`EcoreUtil.EqualityHelper`); the dynamic example matches it up to *data-equivalence* — identical
> object counts and identical attribute values at every position — but not reference-target identity, because
> the `1.0.0` writer de-duplication leaves attribute-identical writers that the reflective and type-safe copy
> paths may wire to interchangeably. Both are correct, equivalent 2.4.0 models; the difference is
> representational, not data.

## 2. Build them

Both are ordinary reactor modules:

```
mvn -pl examples/library-dynamic-example -am install
mvn -pl examples/library-generated-example -am install
```

The generated example depends on the `test.model` / `test.model.library` bundles for the committed generated
Java, genmodels, and `plugin.xml`; the dynamic example depends only on the framework runtime. Neither needs a
codegen step at build time.

## 3. Upgrade on load — the facade

Each example exposes a single seam, `…runtime.LibraryUpgrade`, that hides the standalone bootstrap (build the
evolution, register the packages, wire the version extractors) behind a few calls. The *usage* is identical
across the two flavours — that's the point:

```java
LibraryUpgrade upgrade = new LibraryUpgrade();
UpgradingURIConverter converter = upgrade.createConverter(ValidationPolicy.WARN);

Map<String, Object> options = new HashMap<>();
options.put(UpgradingURIConverter.OPTION_TARGET_MODEL_CONTENT_TYPE, upgrade.getTerminalContentType());
InputStream upgraded = converter.createInputStream(
        URI.createFileURI("instances/gutenberg-0.5.0.library"), options);
// `upgraded` is now a 2.4.0 XMI stream — the whole 0.5.0 → 2.4.0 chain ran on load.
```

See each example's acceptance test — `LibraryDynamicUpgradeTest` / `LibraryGeneratedUpgradeTest` — for the
complete, runnable version (load, upgrade, validate).

### Where the two forks diverge

The facades look the same from outside, but underneath:

| | dynamic example | generated example |
|---|---|---|
| **Model form** | `.ecore` loaded at runtime (`DynamicEObject`s) | compiled generated Java classes |
| **Copier style** | reflective (`ReflectiveEMFUtils`) | type-safe (generated getters/setters) |
| **Bootstrap** | evolution built from the ecore **directory** (`ModelDirectoryEPackageEvolutionBuilderFactory`) | classpath **plugin.xml** scan (`EModelRegistrySetup`) over the generated bundles |
| **Codegen** | none | committed generated code (reused from the corpus) |

Everything above the copier — version detection, the migrator chain, the upgrading converter, validation — is
the same framework machinery in both.

## 4. Anatomy of one step, both ways

The clearest way to see the fork is one migration step written both ways. Take **1.1.0 → 2.0.0**, which splits
the single `books` containment into `borrowedBooks` and `returnedBooks` (every tenth book borrowed). Both
copiers extend the framework's reflective `NameMatchingVersionCopier` and override only the containment hook.

**Dynamic (reflective)** — `…dynamic.upgrade.LibraryUpgradeNameMatchingCopierV1_1_0`:

```java
List<EObject> books = ReflectiveEMFUtils.eGetAsEObjectList(object, "books");
for (int i = 0; i < books.size(); i++) {
    EObject targetBook = copy(books.get(i));
    ReflectiveEMFUtils.eAdd(copyEObject, i % 10 == 0 ? "borrowedBooks" : "returnedBooks", targetBook);
}
```

**Generated (type-safe)** — `…generated.upgrade.LibraryUpgradeNameMatchingCopierV1_1_0`:

```java
Library sourceLibrary = (Library) object;
library200.Library targetLibrary = (library200.Library) copyEObject;
List<Book> books = sourceLibrary.getBooks();
for (Book book : books) {
    library200.Book targetBook = (library200.Book) copy(book);
    if (books.indexOf(book) % 10 == 0) targetLibrary.getBorrowedBooks().add(targetBook);
    else                               targetLibrary.getReturnedBooks().add(targetBook);
}
```

Same logic; the only difference is feature-by-name (`eGet`/`eAdd`) versus feature-by-type (generated
getters). The reflective form needs no generated classes on the classpath; the type-safe form gets compiler
checking and IDE support. The trickier steps — the nested `Person` subpackage resolution (`V2_1_0`/`V2_1_5`)
and the FeatureMap containment merge (`V2_3_0`) — follow the same pattern; compare the two `…upgrade`
packages to see each.

## 5. Run the CLIs

Both examples ship a `…runtime.LibraryBatchUpgradeConfigurer`, which plugs them into the framework's two
command-line entry points. (Substitute the generated example's configurer FQN to run the type-safe flavour.)

**Single instance, with metrics + a live progress monitor** — upgrades one file and reports the versions
traversed, object count, and per-step timing, then the validation summary:

```
java com.humanfactor.emf.upgrade.SingleUpgradeCli \
    --configurer com.humanfactor.emf.emodel.example.library.dynamic.runtime.LibraryBatchUpgradeConfigurer \
    --input ./instances/gutenberg-0.5.0.library --output ./gutenberg-2.4.0.library
```

**A directory of instances** — a per-file report with timings, and failure isolation (one bad file never
aborts the run):

```
java com.humanfactor.emf.upgrade.BatchUpgradeCli \
    --configurer com.humanfactor.emf.emodel.example.library.dynamic.runtime.LibraryBatchUpgradeConfigurer \
    --input ./instances-old --output ./instances-new
```

Both return `0` on success, `1` on a (strict) validation failure or per-file failure, `2` on a usage error —
so they compose into a build or script.

## 6. Which flavour should *your* model use?

- **Reflective / dynamic** when you want to evolve a model without a codegen step, or you never generate Java
  from your ecore. The copiers work purely off feature names; the trade-off is no compile-time checking of
  those names.
- **Type-safe / generated** when you already generate EMF Java (the common case). You get compiler-checked,
  IDE-navigable migration code, at the cost of keeping the generated packages for the versions you migrate
  between on the classpath.

The frozen-per-version generated types the type-safe flavour needs are often split into **legacy** / **living**
/ **migration** bundles in a real deployment; that packaging is produced by the freeze-and-bump tooling and
covered in the runtime-integration tutorials. Both examples here ship a flat corpus to stay focused on the
upgrade itself.

## 7. Where to go next

- The scenario catalogue and how the corpus is verified: [`Library-Evolution-Test-Cases.md`](Library-Evolution-Test-Cases.md)
- The raw upgrade seam these facades wrap: [`EModel-Runtime-Integration-SE-Tutorial.md`](EModel-Runtime-Integration-SE-Tutorial.md)
- Doing this on **your** model — adopt an existing ecore, then evolve it: [`EModel-Brownfield-Adoption-Tutorial.md`](EModel-Brownfield-Adoption-Tutorial.md)
- The example projects themselves: `examples/library-dynamic-example/README.md` and
  `examples/library-generated-example/README.md`.
