# Library Evolution Test Cases

The **Library** model is the EModel framework's end-to-end acceptance corpus. It is
a deliberately-designed sequence of ten model versions, each introducing a
*different kind* of schema change, so that migrating a single instance
(`gutenberg.library`) across the whole lineage exercises every migration mechanism
the framework supports.

This document describes what each evolution step changes, how it is migrated, what
it is designed to test, how the harness runs, and how to add a new version.

- **Corpus** (per-version `.ecore`/`.genmodel` + `gutenberg.library` instance):
  `test.model` module, under `src/main/resources/model/www.humanfactor.com/Library/<v>/`.
- **Current (2.3.0) generated model:** `test.model.library` module.
- **Terminal (2.4.0) generated model:** the versioned `library240` package in `test.model`.
- **Harness** (tests, copiers, migrators, wiring): `test` module.
- **Lineage/descriptors model:** `test/library.evolution`, build output (git-ignored), written by
  [`TestModelUtil.createLibraryEModelEvolution()`](../test/src/test/java/com/humanfactor/emf/emodel/manager/test/util/TestModelUtil.java)
  when the tests run.

---

## 1. The lineage at a glance

```mermaid
flowchart LR
  V050["0.5.0<br/>dynamic"] -->|CopierV0_5_0| V060["0.6.0<br/>dynamic"]
  V060 -->|CopierV0_6_0| V100["1.0.0<br/>dynamic"]
  V100 -->|CopierV1_0_0| V110["1.1.0<br/>generated"]
  V110 -->|CopierV1_1_0| V200["2.0.0<br/>generated"]
  V200 -->|CopierV2_0_0| V210["2.1.0<br/>generated"]
  V210 -->|CopierV2_1_0| V215["2.1.5<br/>generated"]
  V215 -->|CopierV2_1_5| V220["2.2.0<br/>generated"]
  V220 -->|CopierV2_2_0| V230["2.3.0<br/>generated"]
  V230 -->|CopierV2_3_0| V240["2.4.0<br/>generated"]
```

Every version's namespace URI is `http://www.humanfactor.com/Library/<version>`; the
framework detects the version of a loaded instance from that root nsURI (see §3).
"dynamic" = the version's `EPackage` is loaded from an `.ecore` at runtime
(`DynamicEPackageDescriptor`); "generated" = it is the compiled generated Java
package (`GeneratedEPackageDescriptor`).

| From → To | Descriptor | Schema change | Migration scenario it exercises | Copier |
|---|---|---|---|---|
| 0.5.0 → 0.6.0 | dynamic | single `version` string → three ints (`version`, `release`, `modification`) | attribute **split** into several typed attributes, values sourced from version metadata | `…CopierV0_5_0` |
| 0.6.0 → 1.0.0 | dynamic | `version`/`release`/`modification` **removed** | attribute **drop** (version now lives in the nsURI, not the data) | `…CopierV0_6_0` |
| 1.0.0 → 1.1.0 | dyn → gen | `Writer.name` → `firstName`/`lastName` + `birthYear`/`deathYear` | attribute **parse/split** + **de-duplication** of merged objects | `…CopierV1_0_0` |
| 1.1.0 → 2.0.0 | generated | `Library.books` → `borrowedBooks` + `returnedBooks` | **reference restructuring** (one containment split into two) using type-safe generated classes | `…CopierV1_1_0` |
| 2.0.0 → 2.1.0 | generated | **new `Person` subpackage** (`Person/1.0.0`); `Library.patrons`, `Gender` | introducing a **nested subpackage** and populating a new reference | `…CopierV2_0_0` |
| 2.1.0 → 2.1.5 | generated | `Person` subpackage nsURI `1.0.0 → 1.0.5`; new `Person.memberId` | **subpackage version change** (nested package nsURI bump) migrates correctly | `…CopierV2_1_0` |
| 2.1.5 → 2.2.0 | generated | `Person` moves from a **subpackage** to an **external** package (`Person/1.0.5 → 1.1.0`) | cross-package **relocation** of a type (nested → top-level) | `…CopierV2_1_5` |
| 2.2.0 → 2.3.0 | generated | to the current, version-free generated model (`test.model.library`) | terminal **passthrough** onto the generated "current" package | `…CopierV2_2_0` |
| 2.3.0 → 2.4.0 | generated | `borrowedBooks`+`returnedBooks` → one `books` containment; `Book.pages` `EInt` → `EString` | **containment merge** (the inverse of the 1.1.0→2.0.0 split) + **attribute type change** | `…CopierV2_3_0` |

(A parallel `Person` sub-model versions `1.0.0 → 1.0.5 → 1.1.0 → 1.1.1`; it is only
ever consumed as a dependent package of the Library versions above.)

---

## 2. Each step in detail

All copiers live in
`test/src/test/java/com/humanfactor/emf/emodel/manager/test/upgrade/` and extend
`BaseLibraryVersionCopier` → `NameMatchingVersionCopier`. The base copier matches
features by **name** between the source and target `EClass`; each step subclass
overrides only what the delta requires:

- `copyAttribute(...)` — transform a single attribute value.
- `copyContainment(...)` — restructure a containment reference.
- `finalize(source, copied)` — post-copy fixups over the whole object.
- `getTargetEPackage(EClass)` — redirect a source class to a differently-located
  target package (used for the `Person` subpackage moves).

`BaseLibraryVersionCopier` also supplies the shared version-from-URI reader
(`URISegmentMetadataExtractor(0, 0, 1, "http")`).

> Naming: a copier is named for its **source** version (`…CopierV2_1_0` upgrades
> *from* 2.1.0). The class-level comment states the transition. One comment reads
> "1.0.0 to 1.0.1" — that is a stale label; the actual target in the chain is 1.1.0.

### 0.5.0 → 0.6.0 — attribute split (`…CopierV0_5_0`)
- **Change:** `Library.version` (a single `"major.minor.patch"` string) is replaced
  by three integer attributes `version`, `release`, `modification`.
- **Migration:** `copyAttribute` reads the target `VersionIdentifier` from the
  target descriptor and `eSet`s the three ints from
  `getVersionNumber()/getReleaseNumber()/getModificationNumber()`. Reflective
  (dynamic) EMF — no generated classes.
- **Exercises:** splitting one attribute into several typed attributes, sourcing
  values from version metadata rather than the instance.

### 0.6.0 → 1.0.0 — attribute drop (`…CopierV0_6_0`)
- **Change:** the `version`/`release`/`modification` attributes are removed; from
  1.0.0 on, the version lives only in the namespace URI.
- **Migration:** `copyAttribute` silently drops those three attributes; everything
  else copies by name. Reflective EMF.
- **Exercises:** dropping data that has moved out of the model into identity (nsURI).

### 1.0.0 → 1.1.0 — parse/split + de-dup (`…CopierV1_0_0`)
- **Change:** `Writer.name` (e.g. `"Abbott, Eleanor Hallowell, 1872-1958"`) is
  refactored into `firstName`, `lastName`, `birthYear`, `deathYear`.
- **Migration:** `copyAttribute` parses the name string with regexes to fill the new
  fields; `finalize` then **de-duplicates** `Writer`s (same first+last name), moving
  each duplicate's `books` onto the surviving writer. Reflective EMF.
- **Exercises:** value parsing into multiple fields, and reconciling objects that
  become duplicates after a field refactor.

### 1.1.0 → 2.0.0 — reference restructuring (`…CopierV1_1_0`)
- **Change:** the single `Library.books` containment is replaced by two,
  `borrowedBooks` and `returnedBooks`.
- **Migration:** `copyContainment` iterates the source `books` and routes every 10th
  book to `borrowedBooks`, the rest to `returnedBooks`. First step to use **type-safe
  generated classes** (`library110.*` → `library200.*`).
- **Exercises:** splitting one containment into several, with custom routing logic,
  against generated (not reflective) model code.

### 2.0.0 → 2.1.0 — introduce a subpackage (`…CopierV2_0_0`)
- **Change:** a new **`Person` subpackage** (`Person/1.0.0`, package `person100`) is
  nested under the Library package; `Library` gains `patrons : Person`, and a
  `Gender` enum / `profession` appear.
- **Migration:** `finalize` builds `Person` instances (via `CarTalkPersonFactory`)
  and adds them to `Library.patrons`.
- **Exercises:** introducing a nested subpackage and populating a brand-new
  reference during migration.

### 2.1.0 → 2.1.5 — subpackage version bump (`…CopierV2_1_0`)
- **Change:** the `Person` subpackage nsURI bumps `Person/1.0.0 → 1.0.5`
  (`person100` → `person105`); `Person` gains `memberId`.
- **Migration:** `finalize` assigns sequential `memberId`s to the patrons. The
  copier knows how to locate the target `Person` package *inside* the target Library
  package (`EMFModelUtil.findEPackage`). Its comment: *"Test to make sure changes to
  subpackages migrate."*
- **Exercises:** a nested subpackage changing version independently of its parent.

### 2.1.5 → 2.2.0 — relocate a type (`…CopierV2_1_5`)
- **Change:** `Person` is **no longer a subpackage** — it moves to an external,
  top-level package (`Person/1.0.5 → 1.1.0`); the Library package no longer contains
  `Person`.
- **Migration:** an **active `getTargetEPackage` override** detects source classes in
  the old `Person` nsURI and redirects them to the external package's descriptor
  (`descriptor.getEPackage()` directly, since it is now top-level rather than nested).
- **Exercises:** relocating a type from a nested package to a separate top-level
  package across a version — the counterpart to the 2.1.0 "introduce subpackage" step.

### 2.2.0 → 2.3.0 — terminal passthrough (`…CopierV2_2_0`)
- **Change:** upgrade onto the **current** generated model, whose package is the
  version-free `com.humanfactor.emf.emodel.test.model.library` (the `test.model.library`
  module). `Person` is `1.1.0 → 1.1.1`.
- **Migration:** name-matching copy only (`finalize` is a no-op beyond logging).
- **Exercises:** landing on the "current" generated package that real consumers would use.

### 2.3.0 → 2.4.0 — containment merge + attribute type change (`…CopierV2_3_0`)
- **Change:** the two book containments are **merged** — 2.3.0 keeps books in a FeatureMap
  group split across `borrowedBooks`/`returnedBooks`; 2.4.0 (`library240`) has a single
  plain `books` containment. Independently, `Book.pages` changes type from `EInt` to
  `EString`. `Person` stays `1.1.0` (the `person110` package `library240` is generated
  against).
- **Migration:** three hooks cooperate against the source FeatureMap. `copyAttribute` skips
  the FeatureMap `books` attribute (its target counterpart is a reference, not an
  attribute) and renders `pages` to its string form; `copyReferences` is overridden to
  skip FeatureMap features (the target has none) while still linking ordinary
  cross-references; `finalize` copies every source book from both sub-lists into the target
  `books` and re-sets each book's `author`, which restores the `Writer.books` opposite.
- **Exercises:** the **inverse** of the 1.1.0→2.0.0 split — collapsing two containments
  into one — and an attribute whose datatype changes across the step, both against
  type-safe generated models. This is now the terminal version; `…CopierV2_2_0` (2.2.0→
  2.3.0) is no longer the last step.

---

## 3. How the harness runs

Entry point: `ModelVersionUpgradeTest` (JUnit 3, `suite()` runs three methods).

**`setUp()`** builds the runtime:
1. `TestModelUtil.createLibraryEModelEvolution()` builds the `EModelEvolution` from
   the corpus. Standalone, this uses **`ScanningLibraryEvolutionBuilder`**, which for
   each step instantiates a `LibraryMigratorVX_Y_Z`, links it with `setNextEModel`,
   and registers it in `IMigrator.Registry.INSTANCE` **keyed by the source nsURI**;
   each migrator's `createCopier` returns the matching `…CopierVX_Y_Z`.
2. A fresh `ResourceSet` is bootstrapped with `EModelRegistrySetup.initialize(resourceSet)`,
   which (standalone) runs one `StandaloneProjectMap` classpath scan of the `plugin.xml`
   contributions — the same ones Eclipse reads — to register the compiled **generated**
   `EPackage`s, the genmodel-location map, resource factories, and the migrator/evolution
   registries. (This replaced hand-touching each generated package's `eINSTANCE`.) Each
   `VersionedEPackageDescriptor` is then put into the package registry (the descriptor
   *is* the `EPackage.Descriptor`, so packages load lazily), and each `ResourceDescriptor`'s
   factory is registered by content type.
3. An `UpgradingURIConverter` wrapping an `EModelEvolutionModelUpgrader(evolution)` is
   installed, with a `NAMESPACE` `VersionExtractorContentHandler`.

> **Generated-vs-dynamic resolution.** `plugin.xml` registers *both* a `generated_package`
> and a `dynamic_package` for every nsURI; the scan resolves each to the **generated**
> compiled package (the type-safe copiers depend on this — a dynamic package would fail
> their casts). `GeneratedVersusDynamicResolutionTest` asserts this directly and fast,
> independently of the full upgrade harness.

**Version detection.** Instances are XMI whose root nsURI carries the version; the
content handler's regex `http://www.humanfactor.com/Library/\d+\.\d+\.\d+$` extracts
it. (0.5.0 also carries a single `version` attribute and 0.6.0 three attributes, so
those two legacy shapes are additionally detectable via the `SINGLE_ATTRIBUTE` /
`MULTIPLE_ATTRIBUTE` extractors.) The detected nsURI equals the `contentType` of the
matching `resourceDescriptor`, which is how a loaded instance is mapped to its
`EModel` and migrator chain.

**The four suite methods:**
- `testStaticCopier` — smoke test: load the 0.5.0 instance via the **generated**
  package and copy it with a plain `EcoreUtil.Copier`.
- `testDynamicCopier` — smoke test: load the 0.5.0 instance via the **dynamic**
  (`.ecore`) package and copy it.
- `testAllSingleStepModelUpgrades` — the real acceptance test: for every EModel that
  has a next version, `testSingleStepModelUpgrade(source, target)` resolves the
  source `gutenberg.library`, runs it through
  `UpgradingURIConverter.createInputStream` (which returns a stream **already migrated
  to the target version** by the upgrader pipeline), loads that into a target-version
  resource, and **asserts the result equals the known-good target instance on disk**.

  The chain is discovered through `IMigrator.Registry.INSTANCE` (keyed by source
  package nsURI), which is how the upgrader itself finds migrators — the EModels are
  linked through it, not via a hand-maintained list.
- `testGeneratedInstancesRoundTripThrough2_4_0` — **property-based** confidence beyond
  the single golden: it generates 25 random-but-valid current (2.3.0) Library instances
  (`GeneratedLibraryFactory` — varied writer/book/patron counts, empty strings, XML-special
  characters), serializes each, runs it through the same pipeline to 2.4.0, and asserts the
  step's **invariants** on every result — the two book containments merge without loss
  (count preserved), `pages` is carried across as its string form (value multiset
  unchanged), titles round-trip, every book keeps its required author, the model **validates**
  (`Diagnostician`), and **no reference dangles**. This exercises the migrator on shapes the
  one hand-authored `gutenberg.library` never covers (empty libraries, escaping edge cases).

**Instance/resource location** is handled by `TestModelUtil`: a system property
`emodel.test.model.dir` (set by the `test` module's Surefire config to the
`test.model` resources) points at the corpus root; from there it walks
`model/<host>/<packageId>/<version>/gutenberg.library`.

> **Assertion depth (content-verifying).** `testSingleStepModelUpgrade` loads the
> upgraded output into memory (it does **not** overwrite the corpus) and compares it to
> the committed target `gutenberg.library` with a package-aware
> `EcoreUtil.EqualityHelper`, after canonicalizing the order of multi-valued
> non-containment references (a `Writer`'s `books` is a set — the de-dup/merge
> migrations legitimately emit it in a different order). A mismatch fails the test with
> both serializations; the upgraded output is also written under `target/upgraded/` for
> inspection.
>
> **Standalone coverage.** All nine steps reproduce the corpus and are asserted, so
> `PENDING_STANDALONE_STEPS` is empty (the mechanism remains for a future version that
> isn't yet reproducible standalone). Getting there required restoring pieces the
> standalone runtime was missing versus Eclipse:
> - **Patron data** (2.0.0→2.1.0): `CarTalkPersonFactory` builds `Library.patrons` from
>   a Car Talk credits CSV that was never committed; it now ships as a classpath
>   resource in `test.model` (reconstructed from the corpus patrons) and is resolved
>   from the classpath.
> - **Nested subpackage resolution** (2.1.0→2.1.5): the copier's `getTargetEPackage`
>   override for the nested `Person/1.0.5` package had its `@Override` commented out, so
>   the base copier ran and failed to find the target; the override is restored.
> - **Stale corpus** (2.1.5→2.2.0, 2.2.0→2.3.0): the committed 2.2.0/2.3.0 instances
>   predated `memberId` being added to `Person`, so they lacked the `memberId` the
>   migration correctly carries forward. The corpus instances were corrected (memberId
>   added; nothing else changed).
>
> The two `…Copier` smoke tests still assert only that load+copy succeeds.

---

## 4. How to add a new version (extend the tests)

To add Library version `X.Y.Z` (successor of `P.Q.R`):

1. **Model.** Add `test.model/src/main/resources/model/www.humanfactor.com/Library/X.Y.Z/library.ecore`
   (and `library.genmodel` if the version is *generated*), with nsURI
   `http://www.humanfactor.com/Library/X.Y.Z`.
2. **Generated code** (generated versions only). Generate the model into `test.model`
   (see the [ModelForge](./EMF-Codegen-Maven-Plugin.md) code generator); its package
   will be `…test.model.library<XYZ>`.
3. **Instance.** Add `…/Library/X.Y.Z/gutenberg.library` (the migrated output of the
   previous step is a good starting point).
4. **Copier.** Add `LibraryUpgradeNameMatchingCopierVP_Q_R` (named for the *source*)
   extending `BaseLibraryVersionCopier`, overriding only the hooks the delta needs
   (`copyAttribute` / `copyContainment` / `finalize` / `getTargetEPackage`). Skeleton:
   ```java
   public class LibraryUpgradeNameMatchingCopierVP_Q_R extends BaseLibraryVersionCopier {
       private static final long serialVersionUID = 1L;
       public LibraryUpgradeNameMatchingCopierVP_Q_R(EModel targetEModel) { super(targetEModel); }

       @Override
       public void finalize(EObject sourceEObject, EObject copiedEObject) {
           // post-copy fixups for the P.Q.R -> X.Y.Z delta
       }
       // override copyAttribute / copyContainment / getTargetEPackage as needed
   }
   ```
5. **Migrator.** Add `LibraryMigratorVP_Q_R` (extends `CopierMigrator`):
   ```java
   public class LibraryMigratorVP_Q_R extends CopierMigrator {
       public LibraryMigratorVP_Q_R() {
           super("http://www.humanfactor.com/Library/P.Q.R",
                 "http://www.humanfactor.com/Library/X.Y.Z");
       }
       @Override public VersionCopier createCopier(EModel targetEModel) {
           return new LibraryUpgradeNameMatchingCopierVP_Q_R(targetEModel);
       }
   }
   ```
6. **Wire it** into `ScanningLibraryEvolutionBuilder.buildEModels()` — add a
   `VERSION_X_Y_Z` constant and a block that mirrors the others (create the new
   EModel, then for the P.Q.R step: `new LibraryMigratorVP_Q_R()` →
   `setNextEModel(eModelVX_Y_Z)` → `migratorRegistry.put(getSourceEModelPackageURI(), …)`
   → `createEModel("Library", VERSION_P_Q_R, GENERATED|DYNAMIC)`).
7. **Dynamic vs generated.** If the new version (or its predecessor as a source) is
   generated, make sure `ModelVersionUpgradeTest`'s `generatedLibraryVersions` array
   includes it where relevant.
8. **Docs + guard.** Add a row to the §1 table and a §2 section here, and extend the
   expected version list in `LibraryEvolutionLineageDocTest` (see §5).

---

## 5. Keeping this document honest

Two low-cost guards keep the doc from drifting and point at where deeper checks
belong:

- **Lineage guard test.** `LibraryEvolutionLineageDocTest` (in the `test` module)
  asserts that the set of `<models>` `versionId`s in `test/library.evolution` equals
  the version list documented in §1. Adding or removing a version fails this test
  until the doc (and the test's expected list) are updated.
- **Lineage invariants test.** `LibraryLineageInvariantsTest` asserts the assembled
  lineage is internally consistent: every version resolves to a distinct,
  version-carrying nsURI; every migrator joins two distinct, present versions and
  strictly increases; and the chain has exactly one terminal that every version
  reaches. Because version identity is the nsURI, this catches the "freeze-and-bump"
  slip where a new schema is frozen but the version isn't bumped — two schemas under
  one nsURI — which would otherwise surface only as a runtime mis-detection.
- **Migration coverage guard.** `MigrationCoverageGuardTest` diffs the 2.3.0 → 2.4.0
  Ecores (`SchemaDiffEngine`) and asserts the hand-written `…CopierV2_3_0` addresses
  every change of the step (`MigrationCoverageEngine`) — the `emodel:check-coverage`
  goal wired into `mvn test`. Editing the 2.4.0 schema to add a change without updating
  the copier fails it.
- **Lineage-doc guard.** `LineageDocGuardTest` generates the version lineage doc from
  the corpus Ecores (`LineageDocEngine`, the `emodel:lineage-doc` goal) and asserts it
  reflects the models (the Mermaid graph, the terminal step's containment merge + `pages`
  retype). Generated, not hand-maintained, so it can't drift.
- **Per-step logic lives in the copiers.** The authoritative description of *what a
  step does* is the copier source and its comments; this document summarizes and
  links to them. When you change a copier, update the matching §2 section.

- **Content-verifying acceptance test.** `testAllSingleStepModelUpgrades` asserts the
  upgraded output equals the committed target `gutenberg.library` for **all nine steps**
  (structural, package-aware, order-insensitive for reference sets — see §3), turning the
  corpus into a real regression suite. It runs the full chain end-to-end (this is why the
  `test` module now takes a few minutes).

When you add a version, keep this honest: if the standalone runtime can't yet reproduce
its step, add `"<source>-><target>"` to `PENDING_STANDALONE_STEPS` (it will run but not
assert) and remove it once it reproduces the corpus. If a migration legitimately changes
what a target instance should contain, regenerate that instance from the pipeline output
(the upgraded model is written to `target/upgraded/` on every run) rather than letting the
assertion drift.
