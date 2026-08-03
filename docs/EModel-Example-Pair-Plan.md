# EModel Example Pair — Implementation Plan

Deliver two parallel, shippable Cambium example projects that evolve the **same
Library model** and differ only in flavor:

- a **dynamic / reflective** example (`.ecore`-only, `CopierStyle.REFLECTIVE`), and
- a **generated / type-safe** example (genmodel + committed generated Java,
  `CopierStyle.TYPESAFE`).

Both are driven by the real Gutenberg corpus and share one companion tutorial.
The goal is an apples-to-apples contrast that reuses the already-proven corpus
(`test.model/`) and type-safe migration series (`test/`) rather than re-authoring
migration logic.

## Locked decisions (Phase 0)

| Decision | Choice | Consequence |
|---|---|---|
| **Model identity** | **Library** corpus for **both** examples. The compact Eclipse Extended Library scaffold (`ExtLibraryExampleScaffold`) is demoted to the green/brown-field *on-ramp* — it is no longer "the dynamic example." | The two examples are parallel; both consume Gutenberg XMI (`http://www.humanfactor.com/Library/*`). |
| **Generated code** | **Committed** generated Java (mirror `test.model`), native-PDE packaging. | Generated example compiles with no build-time codegen step. |
| **Corpus weight** | Ship a **subset** of goldens as demo data (`0.5.0` for upgrade-on-load + `2.1.0` for batch). Full 10-version lineage stays in `test.model/` for the acceptance test. | Avoids duplicating ~40–80 MB into the examples. |
| **Mechanism** | A `LibraryExampleScaffold` that **projects `test.model`/`test` into the two example layouts**, guarded by a golden test — "generated, not zipped," single source of truth. | Output cannot drift from the tooling; covered by the same golden discipline as `ExtLibraryExampleScaffold`. |

## Substrate this plan reuses

- `test.model/` — full 10-version Library lineage (0.5.0 → 2.4.0), each version
  carrying `library.ecore` + `library.genmodel` + a ~4 MB `gutenberg.library`,
  with generated Java **committed** for every version (`library050`…`library240`,
  `person100/105/110`).
- `test/` — the type-safe series: `LibraryUpgradeNameMatchingCopierV*`,
  `LibraryMigratorV*`, `BaseLibraryVersionCopier`, exercised by
  `ModelVersionUpgradeTest` (`testDynamicCopier` **and** `testStaticCopier`).
- CLI substrate: `BatchUpgradeCli` (exit 0/1/2) + `BatchUpgradeConfigurer` seam;
  `RuntimeAdapterScaffold` (renders `<Model>Upgrade` + `<Model>BatchUpgradeConfigurer`);
  `MigrationMetrics.render()` + `MigrationValidator.getLastDiagnostic()`;
  EMF `BasicMonitor.Printing` for progress.
- Packaging renderers: `ProjectScaffold`, `PdeScaffold`, `TychoScaffold`,
  freeze-and-bump `plugin.xml` renderers.

---

## Phase 1 — Shared example corpus + layout scaffold

One source of truth feeding both examples.

- New top-level `examples/` reactor; register in root `pom.xml` `<modules>`.
- `emodel-tools-core/.../scaffold/LibraryExampleScaffold.java` — sibling to
  `ExtLibraryExampleScaffold`; projects the corpus into the two project trees
  (Phases 2–3), reusing the shared renderers so output cannot drift.
- `LibraryExampleScaffoldTest.java` (golden) in `emodel-tools-core/src/test`.
- Select demo goldens (`0.5.0` + `2.1.0` `gutenberg.library`) copied from
  `test.model/src/main/resources/model/www.humanfactor.com/Library/<v>/`.

**Accept:** scaffold golden test green; `examples/` builds as an empty reactor.

## Phase 2 — Dynamic / reflective example

`examples/library-dynamic-example/` — Library, `.ecore`-only,
`CopierStyle.REFLECTIVE`, single native-PDE bundle (mirrors the on-ramp's packaging).

- `model/` — 10 versioned `library.ecore` (no genmodel), evolution overlays +
  `LibraryEvolutionBuilder`, `.settings`, living/legacy `plugin.xml`
  (`dynamic_package` + `content_parser` per version) via freeze-and-bump renderers.
- `src/` — reflective upgrade wiring + generated `LibraryUpgrade` facade
  (`RuntimeAdapterScaffold`, reflective path).
- `instances/gutenberg-0.5.0.library` demo instance.
- Scaffold-rendered `README.md` + reactor pom.

**Accept:** loads `gutenberg-0.5.0.library`, reflectively upgrades to 2.4.0,
validates clean.

## Phase 3 — Generated / type-safe example

`examples/library-generated-example/` — Library, genmodel + **committed**
generated Java + `CopierStyle.TYPESAFE`, split legacy/living/migration bundles.

- `model/` — versioned `.ecore` **+ `.genmodel`** per version.
- Generated Java — reuse `test.model`'s `library0xx`/`personxxx` packages
  (copy, or PDE dependency on a promoted `test.model` bundle).
- Type-safe copiers/migrators — reuse `test/`'s `LibraryUpgradeNameMatchingCopierV*`
  + `LibraryMigratorV*` + `BaseLibraryVersionCopier`, promoted from `src/test`
  to `src/main`.
- Generated `LibraryUpgrade` + `LibraryBatchUpgradeConfigurer`
  (`RuntimeAdapterScaffold`, type-safe path).
- Split layout via `PdeScaffold`/`TychoScaffold` (frozen types → legacy bundle;
  tip → living; migrators → migration bundle).
- Demo instances (same subset) + `README.md`.

**Accept:** compiles from committed code (no codegen step); type-safe upgrade
0.5.0 → 2.4.0 validates clean.

## Phase 4 — CLI: batch + single-instance metrics + progress

- **Batch (reuse):** each example ships its `LibraryBatchUpgradeConfigurer`;
  `BatchUpgradeCli --configurer … --input instances/ --output out/` already
  prints `BatchUpgradeReport.render()` and returns 0/1/2. Document, don't rebuild.
- **Single-instance (new — the gap):** `emodel/.../upgrade/SingleUpgradeCli.java`
  — load one instance via the `<Model>Upgrade` facade, upgrade to tip, print
  `MigrationMetrics.render()` (versions traversed, object count, per-step timing)
  + `MigrationValidator.getLastDiagnostic()` summary. Thin `main` over a testable
  `run(Args, PrintStream)` → `Result`, same shape as `BatchUpgradeCli`. Unit test
  in `emodel/src/test`.
- **Progress (new — small):** wire `BasicMonitor.Printing` to stdout via
  `UpgradingURIConverter.OPTION_PROGRESS_MONITOR` in both CLIs.

**Accept:** `SingleUpgradeCli` prints a metrics + validation block for a Gutenberg
instance; new test green.

## Phase 5 — Companion tutorial

`docs/EModel-Example-Walkthrough-Tutorial.md` — one doc, dynamic/type-safe fork
(template: `EModel-Runtime-Integration-SE-Tutorial.md`).

- Shared spine: the Library lineage + the migration scenarios it embeds
  (cite `docs/Library-Evolution-Test-Cases.md` — class added at 2.1.0, nested
  Person at 2.1.5, renames/merges).
- Fork points: reflective vs type-safe copier; `.ecore`-only vs genmodel+codegen;
  single bundle vs legacy/living/migration split.
- Run sections: upgrade-on-load, `SingleUpgradeCli` (metrics), `BatchUpgradeCli`
  (batch report).
- Cross-link from both example READMEs and `docs/EModel-Tutorial.md`.

## Phase 6 — Acceptance + reactor wiring

- `LibraryExampleUpgradeTest` — mirror `ModelVersionUpgradeTest`'s dual assertion
  over the *example* corpus: dynamic example → reflective full-chain; generated
  example → type-safe full-chain; both validate clean and produce equivalent tip
  output.
- Wire `examples/` into the root reactor + CI; confirm the generated example
  compiles from committed code with no codegen.
- Regenerate/verify both READMEs from the scaffold; update `emf-p2-mirror`/releng
  only if new bundles are published.

**Accept:** full `mvn verify` green including `examples/`; both CLIs demoed in the
tutorial against shipped goldens.

---

## Sequencing & risk

- **Critical path:** 0 → 1 → (2 ∥ 3) → 4 → 6. Phase 5 can start once 2/3 land.
- **Biggest risk:** promoting `test/`'s copiers and `test.model`'s generated Java
  from *test scope* to *shippable main* — namespace/visibility, and whether
  `test.model` becomes a real bundle vs. a copy source. Resolve early in Phase 3.
- **Second risk:** the split-bundle packaging for the generated example
  (legacy/living/migration) has more moving parts than the dynamic single bundle
  — lean on `PdeScaffold`/`TychoScaffold`, which already do this for
  freeze-and-bump.
