# Developer-Journey Test-Coverage Expansion Plan

**Status:** draft / proposal
**Scope:** add automated coverage for the *generated-code developer paths* — green-field and brown-field
scenarios that **generate the code, evolve the model, then verify the model migration works** — using the
existing Library corpus as the source of the model, its evolutionary steps, and its test cases.

---

## 1. Motivation — the uncovered seam

Almost every recent defect (compliance-level `@Override`, split packages, `MANIFEST.MF` identity clobber,
genmodel `modelPluginID`/`complianceLevel` routing, migration-package renames, plugin.xml routing) lived in
**tooling-generated code that must then compile and run a migration**. That seam is exactly the one nothing
traverses today: the pieces are tested in isolation and never chained.

| Stage | Covered by | Proves | Gap |
|---|---|---|---|
| Generate source | `ProjectScaffoldTest`, `FreezeAndBumpEngineTest`, `MigratorScaffoldTest`, `AdoptionScaffoldTest`, `LegacySplitExtractEngineTest` | correct strings/files | never compiled or run |
| Codegen (genmodel→Java) | — (no end-to-end test) | — | `test.model*` sources are checked-in equivalents, never regenerated + verified |
| Migration behaviour | acceptance harness (`test/ModelVersionUpgradeTest`) | 9-step lineage migrates golden instances | runs against **checked-in, hand-authored** copiers + pre-generated code |
| Build/package generated projects | `PreserveTychoBuildIntegrationTest`, `PdeFeatureExportIntegrationTest` (opt-in) | generated reactor compiles/assembles | never runs a migration |
| Full loop | `emodel-archetype` `basic` IT (opt-in, skipped) | generate→compile→run→assert | hand-written stub model, one trivial step, no genmodel codegen |

**Goal:** close the loop — *generate with the real engines → compile the generated Java → run a real
migration → assert instances upgrade* — for representative green-field and brown-field developer journeys,
across the schema-change kinds the Library lineage already encodes.

### Goals

- Catch generation defects at the layer they bite: **compilation** and **codegen**, plus **migration
  behaviour** of generated code.
- Reuse the existing oracle (`docs/Library-Evolution-Test-Cases.md` + the golden `gutenberg.library`
  instances) rather than inventing fixtures.
- Keep the default test run fast and network-free; isolate heavyweight builds behind opt-in flags.

### Non-goals

- Re-testing the framework runtime's migration semantics (the acceptance harness owns that).
- Re-testing p2/feature assembly (the two Tycho ITs own that).
- Exhaustive packaging × step × entry matrix on every push — the default tier samples; the opt-in tier
  goes wide.

---

## 2. The core design decision — scaffold vs. hand-logic

The engines emit **scaffolds**: a name-matching base copier plus per-step copier *stubs* (with `TODO`s).
They do **not** emit the hand-written delta logic the Library steps need (parsing `Writer.name`, de-duping,
the containment split/merge, CSV patron data). So "verify migration works" must define what the copier body
contains. Three postures, used deliberately per step:

- **(a) Mechanical** — assert full generate→compile→migrate only where the generated base copier already
  migrates correctly with no hand logic (additive attributes, name-matching containment). Honest, cheap,
  covers a subset.
- **(b) Scaffold + graft** — generate the structure with the real engines, then drop in the corpus's
  known-good copier body from `test/…/upgrade/LibraryUpgradeNameMatchingCopierV*.java` before compiling.
  Tests *"does the tooling produce a correct, compilable scaffold that, filled with known-correct logic,
  migrates the golden instance?"* — decoupling **scaffold correctness** from the developer's business logic,
  and covering the whole lineage.
- **(c) Structure-only** — for steps too costly to run, assert generation + compilation only (no migration).

The plan uses **(b)** for the deep lineage journey, **(a)** for a couple of green-field smoke journeys, and
**(c)** as the fallback for expensive packaging variants.

---

## 3. Assertion layers

Assert at four layers so a failure localizes to the stage that broke:

1. **Generation** — files, package names, `MANIFEST.MF` identity/exports, `plugin.xml` migrator routing,
   genmodel `modelDirectory`/`modelPluginID`/`complianceLevel`.
2. **Compilation** — the generated Java compiles against the framework + EMF classpath (catches
   `@Override`/compliance, split packages, stale imports, package renames).
3. **Codegen output** — `emodel:generate-all`/`GenerationEngine` on a genmodel produces the expected
   versioned packages + a correct bundle manifest (catches the BSN/EE clobber class).
4. **Migration** — the compiled code upgrades a golden `gutenberg.library` instance to the next version and
   equals that version's golden.

The highest-value *new* coverage is layers 2 and 3 — nothing hits them today.

---

## 4. Architecture

### 4.1 Where it lives

A new `journey` test package **inside the existing `test/` module** (`com.humanfactor.emf.emodel.test`).
Rationale: that module already has EMF (ecore/common/xmi/codegen), the framework runtime, the codegen
engine, and the corpus wired on its classpath — the `tools-core` module is deliberately JDK-only and cannot
compile EMF code. New tree:

```
test/src/test/java/com/humanfactor/emf/emodel/manager/test/journey/
  InProcessBuild.java        # JavaCompiler + isolated URLClassLoader helper
  JourneyFixtures.java       # corpus access: golden instances, per-step copier bodies, ecores
  GreenFieldJourneyTest.java
  BrownFieldAdoptJourneyTest.java
  CodegenIsolationTest.java
```

Heavy journeys carry a JUnit 5 `@Tag("journey-slow")` (or the existing `emf.tychoIt`-style property) so CI
can split fast/slow.

### 4.2 The in-process build mechanism (the enabling primitive)

`InProcessBuild`:

- **Compile** generated `.java` with `javax.tools.ToolProvider.getSystemJavaCompiler()` +
  `StandardJavaFileManager`, targeting a temp output dir. The **compile classpath is the harness's own
  runtime classpath** (`System.getProperty("java.class.path")`) — since the `test` module already depends on
  EMF + framework + codegen, no classpath assembly is needed. Compilation diagnostics become the test
  failure message.
- **Load** the output dir with a child-first `URLClassLoader` so the freshly generated, version-stamped
  packages (`library050…library240`) coexist without colliding with anything on the parent classpath. The
  freeze engine already version-stamps frozen packages, so per-version isolation falls out naturally — no
  bespoke classloader-per-version.
- **Run** a migration reflectively (or via the framework's `EModelEvolution.Registry` /
  `UpgradingResourceSet`) against a golden instance and return the upgraded root for assertion.

### 4.3 Reusing the oracle

`JourneyFixtures` reads straight from the checked-in corpus (no new fixtures):

- **Model + steps:** `test.model/src/main/resources/model/www.humanfactor.com/Library/<version>/`
  (`library.ecore` + `library.genmodel` per version) and the version-free "current" model in
  `test.model.library/`.
- **Golden instances:** the per-version `gutenberg.library` XMI (the migration input/output).
- **Known-good copier bodies (posture b):** `test/…/upgrade/LibraryUpgradeNameMatchingCopierV*.java` and
  their `migrator/LibraryMigratorV*.java`.
- **Step spec / expectations:** `docs/Library-Evolution-Test-Cases.md` §1 lineage table; the guard tests
  (`LibraryEvolutionLineageDocTest`, `MigrationCoverageGuardTest`) already keep the corpus honest.

---

## 5. Scenario matrix

| # | Entry | Journey | Steps | Posture | Packaging | Tier |
|---|---|---|---|---|---|---|
| S1 | Green-field | New-Project → freeze-and-bump ×2 (additive delta) → generate-all → compile → migrate | 2 synthetic | (a) mechanical | Maven | default |
| S2 | Green-field | Build the full Library lineage via repeated freeze-and-bump, graft corpus copier bodies, generate-all, compile, migrate golden 0.5.0→2.4.0 | 9 | (b) graft | Maven | default |
| S3 | Brown-field | Take an early Library `.ecore` as an *unmanaged* model → `adopt` → freeze-and-bump forward → compile → migrate | ≥3 | (b) graft | Maven | default |
| S4 | Codegen | `GenerationEngine` on a frozen genmodel → compile → assert versioned packages + manifest identity | n/a | (c)+codegen | Maven | default |
| S5 | Green/brown | Split (`LegacySplitExtractEngine`) → freeze-and-bump in the split → migrate | 2–3 | (b) graft | native PDE (via Tycho) | opt-in |
| S6 | Green-field | Archetype `split` project → real `mvn generate-all + verify` + migration round-trip | 2 | (a)/(b) | Maven & Tycho | opt-in |

Default tier = in-process, network-free, normal surefire. Opt-in tier = real `mvn`/Tycho/PDE, gated exactly
like today's `-Ptycho-it` / `-Parchetype-it` (+ `-Demf.frameworkP2Repo`).

---

## 6. Phased delivery

Each phase is independently shippable and green before the next starts.

- **Phase 0 — Plumbing spike. ✅ Delivered.** `InProcessBuild` (the `JavaCompiler` + child-classloader
  primitive) with two green tests: `GreenFieldJourneyTest` proves generate → freeze-and-bump → compile →
  load (the migration classes instantiate and report their nsURIs), and `GreenFieldMigrationJourneyTest`
  extends it to a real v1 → v2 instance migration (generated ecores loaded, generated migrator + copier
  scanned and executed, `EModelUpgrades`/`UpgradingURIConverter` upgrade on load). Dynamic model, in-process,
  no `mvn` fork. *Exit met:* journey tests green in the default reactor run.

- **Phase 1 — Green-field mechanical lineage (S1). ✅ Delivered.** `GreenFieldLineageJourneyTest` grows a
  multi-version model one real freeze-and-bump at a time, editing the living ecore between bumps with an
  additive delta per step (primitive attribute w/ default → string attribute w/ default → new EClass + a
  containment reference), then compiles the whole generated lineage and migrates one v1.0.0 instance across
  all three steps to the terminal, asserting each delta survived. The reusable `DynamicDirectoryEvolutionBuilder`
  supplies the versions from the generated model directory. *Exit met:* green-field smoke journey covering the
  mechanical step kinds.

- **Phase 2 — Corpus-grafted full lineage (S2). 🟡 Partially delivered.**
  - ✅ *Composed full-lineage golden verification.* `ModelVersionUpgradeTest.testComposedLineageMigrates`
    `EarliestGoldenToTerminal` migrates the earliest golden (0.5.0) across the <b>whole</b> lineage to the
    terminal 2.4.0 in a single pipeline pass and content-verifies the terminal graph against the corpus 2.4.0
    golden (the certified package-aware `EqualityHelper` oracle). This is the missing composed assertion: the
    acceptance test verifies only isolated single hops, and `testUpgradingResourceSetUpgradesToMostRecent`
    composes the chain but checks only the terminal nsURI, not the graph — so a defect that surfaces only when
    steps compose now fails here. It lives beside the corpus oracle it reuses (no oracle duplication / drift).
  - ⬜ *Regenerate + graft the migration layer.* Re-derive the migrator/copier scaffolds with the real engines
    and graft the corpus copier bodies, then run the golden migration through the regenerated layer. Deferred:
    the corpus copiers are heavily <i>type-safe</i> (they cast to the concrete generated `library110…240` /
    `person1xx` classes and cross-reference sibling packages), so a faithful graft needs those generated types
    and is a source-level transplant of intricate hand logic — high-fragility, and its migration behaviour is
    already certified by the composed verification above. The generation-defect coverage it would add is the
    subject of Phase 4 (codegen isolation) at lineage scale, which localizes those regressions far more cheaply.

  *Exit (migration half met):* the full generated-code lineage migrates the golden `gutenberg.library`
  identically to the hand-authored acceptance harness.

- **Phase 3 — Brown-field adopt journey (S3). ✅ Delivered.** `BrownFieldAdoptJourneyTest` starts from a
  model that already exists as a bare `.ecore` with no framework artifacts (no builder/copier/settings/
  genmodel), runs the real adopt path — `ModelIntrospector.introspect` (asserting it discovers the nsURI,
  model name, instance-file base, generated=false, and nsURI base) then `AdoptionScaffold` base copier +
  evolution overlay + evolution builder — and from there follows the Phase 1 shape: freeze-and-bump forward
  three additive steps, compile the whole result (adopt output + reflective migrators), and migrate a v1.0.0
  instance across the lineage to the terminal (asserting each default plus that the pre-existing value carried
  through). Exercises the discover-and-generate seam the green-field journeys skip. *Exit met:* the adopt path
  is exercised end-to-end. (The shared ecore-edit helpers were extracted to `JourneyEcoreEdits`, reused by
  Phase 1.)

- **Phase 4 — Codegen isolation (S4). ✅ Delivered.** `CodegenIsolationJourneyTest` runs the real
  `GenerationEngine` directly on a genmodel (the corpus Library 1.0.0 model, re-stamped to a collision-free
  versioned plugin id / base package `com.example.codegen.library100` and a known `complianceLevel` 8.0),
  then: asserts the generated Java lands under the versioned base package and the model classes are present;
  <b>compiles</b> the generated code in-process (the layer that catches `@Override`/compliance, stale-import,
  and split-package defects) and loads the generated package to confirm its nsURI; and asserts the OSGi bundle
  identity is derived correctly from the genmodel — `Bundle-SymbolicName` / `Automatic-Module-Name` from
  `modelPluginID`, and BREE `JavaSE-1.8` from `complianceLevel` (the exact surface of the recent
  legacy-manifest identity + execution-environment defects). Fast (~3s) and hermetic — no Maven fork. *Exit
  met:* codegen isolation with versioned package + compile + manifest-identity assertions. **Moved:** this test
  and the other code-generation journeys (`forceOverwrite`, generator adapter factories, dynamic templates)
  now live with the generator in [ModelForge](https://github.com/sdybiec/ModelForge), as `GenerationIsolationTest` and its siblings,
  and run in its CI on Linux and Windows.

- **Phase 5 — Opt-in packaging journeys (S5, S6). ✅ Delivered (Maven + Tycho + native-PDE all migrate).**
  - ✅ *Maven real-build migration.* Covered by the `example`-based archetype IT (`-Parchetype-it`, the
    `basic` project has `example=true` + `verify`): a real `mvn verify` builds the generated worked-example
    reactor whose consumer module runs the upgrade-on-load migration round-trip.
  - ✅ *Tycho real-build migration round-trip.* `SplitTychoMigrationJourneyTest` (opt-in, gated exactly like
    `PreserveTychoBuildIntegrationTest` via `-Demf.tychoIt=true` + `-Demf.frameworkP2Repo`) generates a
    self-contained living/legacy/migration split, evolves it one version with the real Freeze-and-Bump engine,
    generates the runtime batch-upgrade seam, builds the whole reactor with a real `mvn clean verify` against
    the framework p2 site, then runs the framework's standalone `BatchUpgradeCli` against the **built bundle
    jars** to upgrade a v1.0.0 instance to the terminal version (asserting the output is at 1.1.0 and no longer
    at 1.0.0). Goes beyond the single-version *preserve* IT: self-contained, multi-version, and actually
    migrates. Verified green (~24s) with the p2 site present; skips cleanly by default.
  - 🔧 *Standalone discovery for all three packagings — now shipped (the gap this journey surfaced).* A
    generated split now ships `plugin.xml` in each bundle so the standalone classpath scan resolves the whole
    lineage from the built jars (previously it was discovered only via the Eclipse platform registry in-IDE):
    the scaffold writes the living bundle's tip `dynamic_package`, and freeze-and-bump advances it while
    declaring the frozen version's package in the legacy bundle and the migrator in the migration bundle
    (`EvolutionWiringEngine.declareDynamicPackage` / `retargetLivingDynamicPackage`, driven by
    `FreezeAndBumpSpec.legacyPluginXml`; wired from the Freeze wizard and `emodel:freeze-and-bump`'s
    `-Demf.pluginXml`/`-Demf.migrationPluginXml`/`-Demf.legacyPluginXml`). Maven/Tycho ship the slice via
    `src/main/resources` → jar root; **native PDE** ships it from the bundle root with `plugin.xml` added to
    each bundle's `bin.includes` (self-correcting via `BuildPropertiesEngine.ensureBinIncludes` wherever a
    `plugin.xml` is written — scaffold, freeze-and-bump, and the extract path — so there is never a dangling
    entry). Unit-covered by `SplitPluginXmlWiringTest` (Maven/Tycho + PDE).
  - ✅ *Native-PDE real-build migration round-trip.* `SplitPdeMigrationJourneyTest` (opt-in, same gating) is
    the PDE twin of the Tycho round-trip: it generates a native-PDE split, evolves it, generates the runtime
    seam, wraps the pom-less plug-ins in the Tycho machinery the PDE Export wizard drives (as
    `PdeFeatureExportIntegrationTest` does), builds them with a real `mvn clean verify`, and runs the
    standalone `BatchUpgradeCli` against the built bundle jars to upgrade a v1.0.0 instance to 1.1.0 — scanned
    in place, beside the source `.project` folders. A native-PDE bundle's `.project` `<name>` **is** its BSN,
    so the scan sees an empty same-name placeholder from the source folder; the hardened
    `StandaloneProjectScanner` lets the jar's parsed contributions supersede it (pinned by
    `ScannerJarSupersedesEmptyProjectTest`), so no copy-to-clean-dir is needed. Verified green (~24s) with the
    p2 site present; skips cleanly by default.

  *Exit met and exceeded: all three packagings (Maven, Tycho, native-PDE) run a real migration round-trip
  against real-built artifacts.* 

- **Phase 6 (optional) — Golden-master tripwire.** Snapshot the generated scaffold/migrator/genmodel for
  each step against a checked-in expected tree; a millisecond regression tripwire that localizes *generation*
  changes. Pair with, never replace, the compile/run tiers.

---

## 7. Considerations & risks

- **Speed vs. fidelity.** In-process compile is seconds; `mvn`/Tycho forks are minutes and need the network
  (Eclipse p2). Keep the migration-behaviour loop on **Maven** packaging in-process by default; keep
  PDE/Tycho in the opt-in tier.
- **Determinism.** No network, no `mvn` fork, no `Date.now()`/random in the default tier. Golden-master
  (Phase 6) is brittle to intentional formatting changes — keep it optional and normalized.
- **Classloader hygiene.** Child-first loader over a fresh temp dir per journey; discard after the test.
  Rely on the freeze engine's version-stamping for cross-version coexistence rather than N classloaders.
- **Codegen cost.** EMF codegen has warm-up cost; batch a lineage's genmodels in one run where possible and
  keep the codegen-heavy journeys in Phase 2/4 rather than every parameterized case.
- **Corpus coupling.** The journeys read the corpus directly, so a corpus change ripples into them — but the
  existing guard tests already gate corpus changes, so this coupling is a feature (one oracle, one source of
  truth).
- **Posture honesty.** Where a step runs *only* compile (posture c), the test name and message must say so —
  never imply a migration ran when it didn't (mirrors the "no silent caps" rule the harness already follows).
- **Maintenance.** Prefer parameterized tests driven off the corpus/step list so adding a Library version
  extends coverage for free, matching the existing "add a version" runbook in
  `docs/Library-Evolution-Test-Cases.md` §4.

---

## 8. Success criteria

1. A default-tier run compiles and runs a migration on **tooling-generated** code for at least the full
   Library lineage (Phase 2) and one brown-field adopt journey (Phase 3), asserting against the golden
   instances — with **no network and no `mvn` fork**.
2. Every recent defect class has a journey that would fail on regression: compliance/`@Override` and split
   packages (compile layer), manifest/`modelPluginID` (codegen layer), migration-package/plugin.xml routing
   (generation + migration layers).
3. The opt-in tier runs at least one real-build migration journey per packaging (Maven / Tycho / native PDE).
4. Adding a new Library version extends the parameterized journeys without new test code.
