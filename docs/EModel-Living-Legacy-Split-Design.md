# EModel Design: Splitting the Living Model from Legacy Versions

Today a Cambium model project is a single unit that holds **everything**: the current ("living")
schema and its generated Java, every older schema, all of the generated code for those older
versions, and the copiers/migrators that walk between them. As a lineage grows, the bulk of the
project becomes frozen generated code the developer never edits. This document explores **leaving the
living model in its own project and moving the legacy schemas (and their generated code) into a
separate project** — the feasibility, the one real constraint, the layout options, and a migration
plan.

This is a **tooling** change, not an architecture rewrite: the runtime and the five framework bundles
need no modification (§4). For the code this touches, see the
[Architecture & Module Map](EModel-Architecture.md); for the live-model shape this builds on, see the
[Live-Model Tutorial](EModel-Live-Model-Tutorial.md); for how discovery reassembles a lineage at
runtime, see the [Registry Evolution & Discovery Spec](EModel-Registry-Evolution-Discovery-Spec.md).

## 1. What one project holds today

A single model project/bundle plays four roles at once:

| Role | Concretely (model `Widget`, base `com.acme.model`, host `acme.com`) |
|---|---|
| **Living model** | version-free `model/widget.ecore` + `widget.genmodel` at the corpus root → generated package `com.acme.model.widget` |
| **Legacy schemas** | self-contained snapshot dirs `model/acme.com/Widget/<version>/widget.ecore` (+ `.genmodel`) |
| **Legacy generated code** | one Java package per frozen version — `com.acme.model.widget100`, `widget200`, … each with `impl/`, `util/`; **no reference back to the living package** |
| **Migration + discovery surface** | `upgrade/` (copiers), `migrator/` (migrators), `builder/<Model>EvolutionBuilder`, `runtime/<Model>Upgrade`, and one `plugin.xml` enumerating every version's `dynamic_package`/`generated_package`/`emodel_migrator` + the terminal `emodel_evolution` |

On disk (live-model shape, versions 1.0.0 and 2.0.0 frozen, 3.0.0 living):

```
widget-model/                                          ← ONE project today
├── src/main/resources/model/
│   ├── widget.ecore        nsURI = http://acme.com/Widget/3.0.0   ← living (version-free)
│   ├── widget.genmodel
│   ├── acme.com/Widget/1.0.0/widget.ecore + .genmodel  ← frozen snapshot (root pkg "widget100")
│   └── acme.com/Widget/2.0.0/widget.ecore + .genmodel  ← frozen snapshot (root pkg "widget200")
├── src/main/resources/plugin.xml                       ← declares ALL versions + terminal evolution
└── src/main/java/com/acme/model/
    ├── widget/         generated LIVING 3.0.0   (version-free package)
    ├── widget100/      generated frozen 1.0.0
    ├── widget200/      generated frozen 2.0.0
    ├── upgrade/        BaseWidgetVersionCopier, WidgetUpgradeNameMatchingCopierV1_0_0, …V2_0_0
    ├── migrator/       WidgetMigratorV1_0_0, WidgetMigratorV2_0_0
    └── runtime/        WidgetUpgrade, WidgetBatchUpgradeConfigurer
```

## 2. The coupling analysis — one load-bearing constraint

Splitting is feasible because almost nothing couples the living and legacy sides. Each element and
whether it can move freely:

| Element | Cross-version compile coupling | Free to relocate? |
|---|---|---|
| Legacy `.ecore`s | none (pure data) | ✅ anywhere |
| Legacy generated packages (`widget100`…) | none — self-contained, no ref to living | ✅ anywhere |
| **Migrators** (`WidgetMigratorVx`) | only **nsURI strings** + their own copier + framework base classes¹ | ✅ anywhere |
| **Copiers — name-matching / reflective** | target-only (or nothing); source read generically | ✅ move with target |
| **Copiers — type-safe** | **`import`s the source pkg + references the target pkg**² | ⚠️ **the pinch point** |
| `<Model>EvolutionBuilder` | references both projects by **name string**, not Java type³ | ✅ (just list both names) |
| `<Model>Upgrade` (runtime facade) | terminal referenced only as an nsURI string + the generated builder | ✅ |

¹ `MigratorScaffold.renderMigrator` (`emodel-tools-core/.../MigratorScaffold.java:717-748`) emits
`super("http://acme.com/Widget/1.0.0", "http://acme.com/Widget/2.0.0")` — versions are string
literals, not types.
² `MigratorScaffold.renderTypeSafeCopier` (`:659-708`): `import <sourceGeneratedPackage>.<Root>;` plus
a fully-qualified reference to `<targetGeneratedPackage>.<Root>` (their simple names collide).
³ `<Model>EvolutionBuilder.getProjectNames()` returns a `List<String>` of owning project names (see
the corpus builder `test/.../ScanningLibraryEvolutionBuilder.java:74-80`).

**The single edge that resists a clean cut** is the *type-safe copier for the step that upgrades the
second-newest version into the living version* — it compiles against **both** the legacy source
package and the living target package. Every other legacy copier is source+target-both-legacy
(self-contained), and `freeze-and-bump` already re-points the terminal copier off the living package
onto the newly-frozen snapshot package at each bump
(`FreezeAndBumpEngine.repointPreviousCopier`, `:348-386`).

> **Consequence:** you cannot have two *fully independent* projects — whatever module holds that
> straddling copier must compile-depend on both sides. That is the entire structural cost, and it is
> small.

## 3. The strategic fork that reframes the problem

Before choosing a layout, decide the bigger lever: **do frozen versions keep generated code at all?**

- **Generated legacy** (today's default): every frozen version carries full generated Java — this is
  the bulk of the bloat. Type-safe copiers straddle. A split *relocates* thousands of generated
  classes.
- **Dynamic legacy**: a frozen version keeps only its `.ecore` + a `dynamic_package` declaration; EMF
  loads it reflectively at runtime. Copiers become name-matching (**target-only** compile dep) or
  reflective (**no** generated dep). Fully supported today — the archetype example and the corpus's
  into-terminal copier already work this way.

Your stated pain is *"all the generated classes for older models."* Two independent ways to relieve
it — **relocate** them (a project split, §5) or **eliminate** them (make frozen versions dynamic).
They compose. Dynamic-legacy is often the larger win because it also dissolves the §2 pinch point:
with a name-matching into-terminal copier there is no legacy *source* import, so even that copier
stops straddling.

| | Generated legacy | Dynamic legacy |
|---|---|---|
| Legacy project size | large (all versioned generated packages) | small (ecores + `plugin.xml` only) |
| Copier style | type-safe (straddles) | name-matching (target-only) / reflective (none) |
| §2 pinch point | present (terminal copier) | **gone** |
| Migration-time type safety | compile-checked field copies | runtime name matching |
| `freeze-and-bump` work in a split | relocate generated code across projects | relocate an ecore only |

## 4. Runtime discovery needs no change

Discovery already aggregates across bundles, so a two-bundle lineage reassembles with no framework
edit:

- **Standalone** — `StandaloneProjectMap.initializeResourceSet` scans *every* classpath root
  (`java.class.path`), running SAX handlers over each bundle's `plugin.xml` and **merging** the
  package/migrator/evolution descriptors across all roots
  (`projectmap.standalone/.../StandaloneProjectMap.java:425-434`, per-descriptor merge `:317-393`).
- **Migrators** are found by `ClasspathMigratorScanner` walking directory + jar entries for `IMigrator`
  classes and keying the registry by **source nsURI string**
  (`emodel/.../registry/ClasspathMigratorScanner.java`) — a migrator is discovered wherever it sits on
  the classpath, provided the scanned package name is consistent.
- **Eclipse** — the platform populates the registries from each bundle's extensions; two bundles
  simply contribute two `plugin.xml` slices.

> **Shipping the slices (Maven/Tycho).** For the merge above to work standalone the built bundles must
> actually carry those `plugin.xml` slices — not only be registered via the Eclipse platform in-IDE. The
> scaffold writes the living bundle's tip `dynamic_package`, and `freeze-and-bump` advances it as the tip
> bumps while declaring the frozen version's `dynamic_package` in the **legacy** bundle (where its ecore
> ships) and the `<migrator>` in the **migration** bundle (where its class lives) —
> `EvolutionWiringEngine.declareDynamicPackage` / `retargetLivingDynamicPackage`, driven by
> `FreezeAndBumpSpec.legacyPluginXml`. Wired from the Freeze wizard and `emodel:freeze-and-bump`
> (`-Demf.pluginXml` / `-Demf.migrationPluginXml` / `-Demf.legacyPluginXml`). Maven/Tycho ship the slice
> via `src/main/resources/plugin.xml` → jar root; **native PDE** ships it from the bundle root and gets
> `plugin.xml` added to each bundle's `bin.includes` (self-correcting via
> `BuildPropertiesEngine.ensureBinIncludes` wherever a `plugin.xml` is written — scaffold, freeze-and-bump,
> and the extract split — so a listed entry always exists). Covered by `SplitPluginXmlWiringTest`
> (Maven/Tycho + PDE) and by the opt-in real-build migration round-trips `SplitTychoMigrationJourneyTest`
> (Maven/Tycho) and `SplitPdeMigrationJourneyTest` (native PDE), each of which builds the split and runs the
> standalone `BatchUpgradeCli` against the **built bundle jars**.
>
> **Scanner note (native PDE).** A native-PDE bundle's `.project` `<name>` *is* its `Bundle-SymbolicName`,
> and the standalone scan (`StandaloneProjectScanner`) registers a project by its `.project` `<name>` — but
> from a `.project` folder it reads no `plugin.xml`, so that descriptor is an empty placeholder. If the source
> project tree sits beside the built jars on the classpath, that placeholder shares the jar's BSN. The scanner
> is hardened so a **jar's parsed contributions supersede an empty same-name placeholder** (in either scan
> order — `registerBundle` skips the early-return for an empty descriptor, and `registerProjectDescriptor`
> refuses to clobber a populated one), so discovery works whether you point the classpath at the built jars
> alone (a deployed app) or at the jars beside their sources (a dev reactor). Pinned by
> `ScannerJarSupersedesEmptyProjectTest`. (Maven/Tycho never hit this: their reactor folder names differ from
> the bundle BSNs.)

```mermaid
graph TD
    subgraph runtime["runtime classpath / OSGi (aggregated by the scanner)"]
        living["widget-model (living)<br/>widget.ecore + widget pkg<br/>plugin.xml: terminal emodel_evolution"]
        legacy["widget-legacy<br/>legacy ecores + widget100/200 pkgs<br/>plugin.xml: dynamic_package + emodel_migrator"]
    end
    scan["StandaloneProjectMap scan /<br/>Eclipse extension registry"]
    living --> scan
    legacy --> scan
    scan --> reg["EModelEvolution.Registry +<br/>IMigrator.Registry (merged)"]
```

## 5. Target layouts

The §2 pinch point means the migration layer must live in a module that depends on both sides. Three
shapes result.

### Option A — Two projects, migration logic in the legacy project

*Recommended when the goal is literally "two projects."* The living project is pristine; the legacy
project owns the frozen data **and** the migration code and depends on the living project for the one
straddling copier.

```mermaid
graph TD
    consumer["consumer / app"] --> legacyA
    legacyA["widget-legacy<br/>legacy ecores + generated code<br/>+ upgrade/ + migrator/ + builder/ + runtime/"]
    livingA["widget-model (living)<br/>current ecore + generated code<br/>ZERO legacy dependency"]
    legacyA --> livingA
    legacyA --> fw["emodel · evolutionbuilder ·<br/>evolutionbuilder.projectmap"]
    livingA --> fw
```

- Dependency direction **legacy → living** is natural: frozen code depends on the moving tip, never
  the reverse. Adding a legacy migrator never rebuilds the living project.
- The living deployable stays lean; the legacy artifact churns rarely and can be versioned
  independently.

### Option B — Three projects: living + legacy-data + migration

*Cleanest separation, and already proven in this repo.* The straddle lives in one dedicated module;
both the living and legacy-data artifacts stay pristine.

```mermaid
graph TD
    consumer["consumer / app"] --> migB
    migB["widget-migration<br/>upgrade/ + migrator/ + builder/ + runtime/"]
    livingB["widget-model (living)<br/>current ecore + generated code"]
    legacyB["widget-legacy (data)<br/>legacy ecores + generated code only<br/>no logic"]
    migB --> livingB
    migB --> legacyB
    migB --> fw["framework bundles"]
    livingB --> fw
    legacyB --> fw
```

This is **exactly the arrangement the codebase already uses for its own fixtures**, which is strong
evidence it works end to end:

| Fixture module | Plays the role of |
|---|---|
| `test.model.library` (`com.humanfactor.emf.emodel.test.model.library`) | living, version-free model |
| `test.model` (`com.humanfactor.emf.emodel.test.model`) | legacy versioned generated code (`library050…library240`) |
| `test` (`com.humanfactor.emf.emodel.test`) | copiers + migrators + evolution builder — depends on **both** (`test/pom.xml`) |

### Option C — Two projects, migration logic in the living project

Logic stays with the living model (matches where `freeze-and-bump` edits), but the direction inverts
to **living → legacy**, so the "living" deployable transitively drags in all legacy code — it is no
longer lean, which defeats the goal. Not recommended unless workflow colocation outweighs leanness.

### Choosing

| | Option A | Option B | Option C |
|---|---|---|---|
| Projects | 2 | 3 | 2 |
| Living artifact pristine | ✅ | ✅ | ❌ (drags legacy) |
| Legacy-data artifact pristine | ❌ (holds logic) | ✅ | ✅ |
| Dependency direction | legacy → living | migration → both | living → legacy |
| Matches existing precedent | partial | ✅ exact | ✗ |

## 6. Tooling changes the split requires

All the work is in **authoring tooling**; the framework and runtime are untouched (§4). Concentrated
in five places:

1. **`freeze-and-bump` becomes two-root** *(the main investment)*. Today `FreezeAndBumpEngine`
   assumes a single `outputDirectory`/`modelDir`: it creates the new tip in place, freezes the old
   tip's generated code into a `<digits>` package, and repoints the previous copier
   (`FreezeAndBumpEngine.java`). In a split it must write the frozen ecore + generated package (and
   the old→new copier/migrator) into the *legacy/migration* project while the new tip lands in
   *living*, and repoint across the project boundary. **With dynamic-legacy (§3) this shrinks to
   relocating a single `.ecore`** — no generated code to move.
2. **`PROJECT_NAME` / evolution-builder project list**. `EModelSettings.PROJECT_NAME` and
   `<Model>EvolutionBuilder.getProjectNames()` assume one owning project; both must name the living
   **and** legacy roots so the scan aggregates across both bundles.
3. **Lineage view + `ProjectCheckEngine`**. Today they scan one project's `modelDir` + `outputDir`
   (the `ProjectLayout.detectModelDirectory`/`detectOutputDirectory` detection is single-root). They
   must union the living ecore, the legacy corpus, and the copiers/migrators across two project roots.
4. **`plugin.xml` splits in two**. Living declares the terminal `emodel_evolution`; legacy declares
   the legacy `dynamic_package`/`emodel_migrator` entries. `EvolutionWiringEngine` edits one file
   today and must target the correct project's `plugin.xml` per entry.
5. **Dependent packages** (e.g. `Person`) split along the same living/legacy line — the living
   version's dependents go to living; each frozen version's dependents (`person100`, `person105`) go
   to legacy.

## 7. Migration plan

A phased path that keeps every step shippable. Choose the §3 fork first — the plan below assumes
**Option B target** (it degenerates cleanly to A by folding the migration module into legacy).

**Phase 0 — Decide the two forks.** (a) generated vs dynamic legacy; (b) 2- vs 3-project layout.
Record the choice in this doc and in the project's `.settings`. *No code.*

**Phase 1 — Split settings & discovery model.** Extend `EModelSettings` with the legacy/migration
project roots (e.g. `LEGACY_PROJECT_NAME`, `LEGACY_MODEL_DIRECTORY`, `LEGACY_OUTPUT_DIRECTORY`);
teach `<Model>EvolutionBuilder.getProjectNames()` generation to emit both. Ship: single-project
projects still work (new settings default to the living root).

**Phase 2 — Multi-root read tooling.** Make `LineageOverviewEngine` and `ProjectCheckEngine` union
the living + legacy roots. This is read-only and independently valuable — the Lineage view then
reports correctly for an already-split project even if nothing else changes yet.

**Phase 3 — A one-shot "extract legacy" command.** A new tooling action that, given a single-project
lineage, physically moves the frozen `<digits>` packages + snapshot ecores + `plugin.xml` slices into
the legacy project, rewrites the migration module's dependencies, and leaves the living project with
only the tip. Idempotent, with a `.bak`/workspace-snapshot safety net (mirrors the existing
Write-Evolution safety net). This is the "do the split" button.

**Phase 4 — Two-root `freeze-and-bump`.** Teach `FreezeAndBumpEngine` the living/legacy target roots
so ongoing evolution writes new snapshots to the legacy project and the tip to living, repointing the
terminal copier across the boundary. After this, the split is self-sustaining.

**Phase 5 — Archetype & docs.** Offer a `split=true` archetype variant that scaffolds the 2-/3-module
layout from the start, and fold the outcome into the [Live-Model Tutorial](EModel-Live-Model-Tutorial.md).

Each phase is shippable on its own; Phases 1–2 add value even if 3–5 never land.

### Implementation status

The engine core is landed (`emodel-tools-core`, unit-tested):

- **Settings vocabulary** — `EModelSettings.LEGACY_PROJECT_NAME`, `LEGACY_MODEL_DIRECTORY`,
  `MIGRATION_PROJECT_NAME`, `MIGRATION_OUTPUT_DIRECTORY` describe a split project's three roots.
- **Two-root `freeze-and-bump`** — `FreezeAndBumpEngine` already writes the frozen snapshot under
  `modelDirectory` and the copier/migrator under `outputDirectory` as independent roots, so a bump
  freezes into the **legacy** project and scaffolds into the **migration** project while the living
  tip is bumped in place in the **living** project.
- **Per-freeze generated *or* dynamic** — `FreezeAndBumpSpec.frozenGenmodelModelDirectory` retargets the
  frozen genmodel's codegen target to the legacy project, so a frozen version can **keep generated
  code** (type-safe copiers) when a genmodel is supplied, or stay **dynamic** (reflective copiers) when
  it is not — the developer's per-version choice.

- **New-project scaffold** — `EModelProjectSpec.setSplit(true)` makes `ProjectScaffold` emit the
  three-module reactor: a `model/` living module (EModel-managed, holds the tip), a `migration/` module
  with the base copier + evolution builder (which lists both the living and legacy project names) that
  depends on both siblings, and a `legacy/` bundle (with the codegen toolchain) that `freeze-and-bump`
  fills as the model evolves. The living module's settings carry the legacy/migration roots. A fresh
  split starts with only the tip; the legacy/migration modules are configured-but-empty.

- **Extract-existing command** — `LegacySplitExtractEngine.extract(sourceRoot, spec, targetRoot)` copies an
  existing single (live-model) project into a fresh Option B reactor, classifying each artifact: the
  version-free tip + living generated package → `model/`; the frozen corpus subtree + version-stamped
  generated packages + `plugin.xml` → `legacy/`; the copier/migrator/runtime packages → `migration/`, with
  the evolution builder regenerated to name both the living and legacy projects. Non-destructive (the
  source is copied, not moved, so it stays as a backup); a versioned-corpus project with no distinct tip is
  refused with guidance.

- **Multi-root Lineage + checks** — `LineageOverviewEngine` and `ProjectCheckEngine` now redirect the
  corpus scan to the legacy project and the copier/migrator scan to the migration project when the split
  settings are present (via a shared `SplitLayout` helper), so running the Lineage view / builder checks on
  the living module reports the frozen lineage and resolves the step badges across the sibling modules
  instead of showing blank. The split settings record the sibling directories relative to the living
  project's root (`../legacy/…`, `../migration/…`) so they resolve directly. (The version-free living *tip*
  is not itself a versioned directory, so it is not enumerated as a lineage node — a pre-existing property
  of the live-model layout, orthogonal to the split.)

- **Maven driver** — the `emodel:split` goal (`SplitMojo`) runs the extract on the current project into a
  target reactor (`-Demf.targetDirectory`), defaulting the model coordinates from the project's
  `.settings`; and `emodel:freeze-and-bump` gained `-Demf.frozenGenmodelModelDirectory` so a bump can be
  routed across the split (snapshot → legacy corpus, migrator → migration source, frozen types → legacy).
  Verified end-to-end against a synthesized project.

- **Archetype variant** — the starter archetype gained `split` (and `generated`) properties, so
  `mvn archetype:generate -Dsplit=true` scaffolds the three-module reactor directly (the post-generate
  step drives `EModelProjectSpec.setSplit`). Covered by a `split` archetype integration-test.

- **Eclipse surface** — the New EModel Project wizard gained a *Split layout* checkbox
  (`EModelProjectSpec.setSplit`), so a new project can be scaffolded as the three-module reactor from the
  IDE; and a **Cambium: Split into Living/Legacy/Migration…** project action (`SplitProjectHandler`) runs
  the extract on an existing project into a directory the developer picks (non-destructive), reporting the
  living/legacy/migration classification. Compile-verified against the SWT/JFace platform; its interactive
  runtime behavior is exercised in the IDE, not this headless build.

The extract splits the shared `plugin.xml` by extension point — the terminal `emodel_evolution` wiring
(and any `.evolution` it names) to the living module, the `emodel_migrator` declarations to the migration
module (their classes live there), and the frozen versions' package registrations to the legacy module —
and the Eclipse Split action offers to auto-import the three generated modules into the workspace.

The engine, Maven, archetype, and Eclipse surfaces of Option B are all in place.

### Preserve-original and Tycho packaging

Two follow-on options address the two friction points of extracting from a **standard EMF-generated
model plug-in project**: that the extract created a *new* model module (orphaning the original), and
that it emitted plain Java-SE Maven projects (no PDE integration). Both are carried on
`LegacySplitExtractEngine.Options` (and threaded through `emodel:split` / the Split action):

- **Preserve-original** (`setPreserveOriginal(true)`, `-Demf.preserveOriginal`). Keeps the **original
  project as the living module** and generates only the `legacy/` + `migration/` modules (a two-module
  reactor under the target directory). The original is left untouched but for **one additive edit** — a
  `.settings` (merged if present) that records it as the living project (`projectName`) and routes
  `freeze-and-bump` to the siblings (`legacyModelDirectory`/`migrationOutputDirectory`, stored as a
  relative path from the original to the reactor, e.g. `../reactor/legacy/…`). The regenerated evolution
  builder names the **original** (not a `-model` module) plus the legacy sibling, so the runtime scan
  aggregates the tip's packages from the original bundle. Unlike the fresh-reactor path, a **plain
  single-version plug-in is accepted** (it is not "splittable" — there is nothing to move out yet — so
  the siblings start empty-but-configured and fill as the model evolves). The original's frozen versions,
  if any, are *copied* (never deleted), preserving the non-destructive guarantee.

- **Tycho / PDE packaging** (`setPackaging(TYCHO)`, `-Demf.packaging=tycho`). Emits the generated modules
  as **`eclipse-plugin` Tycho projects** instead of Maven modules, for tighter Eclipse/PDE integration
  (`TychoScaffold`). Where the Maven flavor is *pom-first* (bnd derives the manifest), Tycho is
  *manifest-first*: each module ships a static `META-INF/MANIFEST.MF` (the dependency source of truth,
  via `Require-Bundle`) + `build.properties`, PDE-flavored `.project`/`.classpath` (the PDE nature +
  `requiredPlugins` container), an `eclipse-plugin` pom, and the reactor parent runs the
  `tycho-maven-plugin` against a generated `.target`. The `.target` carries **two p2 locations**: the
  Eclipse release site (platform + EMF SDK) and the **framework runtime p2 site** — the `releng/` runtime
  feature (`…runtime.feature.feature.group`) — so the framework bundles resolve as proper installable
  units, not via `pomDependencies` (a resolvable `.target` also lets PDE's target editor resolve the
  framework in the IDE). The framework site defaults to a placeholder the developer edits to their
  published site (or a local `file:` URL of the releng repository output), configurable via
  `setFrameworkP2Repo` / `-Demf.frameworkP2Repo` / the `frameworkP2Repo` archetype property. **SLF4J** is
  the one Maven prerequisite folded via `pomDependencies=consider` — it is deliberately not published in
  the framework p2 site (a maintained external bundle, as `releng/` itself treats it). The migration bundle
  requires both the living and legacy bundles so the terminal type-safe copier's cross-version edge
  resolves.

The two options compose: a **preserve-original + Tycho** split leaves the original PDE plug-in as the
living module and adds Tycho legacy/migration siblings beside it — a uniform PDE workspace with the least
disturbance to the original. Covered by `LegacySplitExtractEngineTest` (preserve keeps the source as
living and writes only the two siblings; preserve accepts a plain single-version plug-in; Tycho emits
`eclipse-plugin` modules with manifests, `build.properties`, PDE natures, a Tycho reactor parent, and a
`.target`).

**Verified to build.** A generated Tycho split reactor was built end to end with `mvn clean verify`
(Tycho 4.0.8) against the Eclipse release p2 and a local framework p2 site — all four modules
(`model`/`legacy`/`migration` + parent) reach `BUILD SUCCESS`, the migration bundle **compiles against
the framework bundles resolved from p2 via `Require-Bundle`**, and the model bundle ships its Ecore at the
runtime path. Getting there fixed four real generation bugs the build surfaced (each now regression-locked
by the scaffold tests): (1) the reactor-root `.target` must be referenced per-module via
`${maven.multiModuleProjectDirectory}` — a bare filename makes each child look in its own directory; (2)
the fresh-split scaffold must create the `src/main/java` + `src/main/resources` folders its `build.
properties`/`.classpath` declare (an empty legacy or a dynamic model has neither); (3) Tycho requires
`includeSource` to be identical across every `.target` location; (4) `bin.includes` must not list
`src/main/resources/` (the resources step already outputs it, so listing it double-packages a stray copy).

The **preserve-original + Tycho** path was verified the same way and also reaches `BUILD SUCCESS` (a
two-module `legacy`/`migration` reactor; the migration bundle compiles against the framework from p2). It
differs in one inherent, by-design respect: the living bundle is the **untouched original outside the
reactor**, so the migration bundle's `Require-Bundle` on it is not self-contained. In an Eclipse workspace
the PDE resolves it from the open original project; a **headless** Tycho build must add the living bundle
to the target platform (e.g. a `<location type="Directory">` of the built original bundle) — the generated
`.target` carries a comment showing exactly that. A standard (non-preserve) split builds its living module
in-reactor and needs nothing added.

This preserve+Tycho build is captured by an opt-in integration test, `PreserveTychoBuildIntegrationTest`
(in `emodel-tools-core`): it generates the reactor, builds a minimal living bundle, wires it into the
`.target` as a `Directory` location, and runs a real `mvn clean verify`, asserting `BUILD SUCCESS` and that
the migration bundle contains its evolution builder compiled against the framework from p2. It is
`@EnabledIfSystemProperty`-gated (skipped by default; a Tycho build needs the network, Tycho, `mvn`, and a
built framework p2 site), run with `-Demf.tychoIt=true -Demf.frameworkP2Repo=file:…/releng/…/target/repository`.

### Native PDE packaging (`PackagingStyle.PDE`)

A third packaging style emits **native, pom-less Eclipse PDE plug-ins** — no `pom.xml`, no Tycho reactor
(`PdeScaffold`). Where the Tycho style is a PDE plug-in *built by Maven*, native PDE is built by **PDE's
incremental builder in the IDE** (or the Export wizard) and resolves through the target platform. The good
news is how much already carried over: `FreezeAndBumpEngine` writes to the `.settings` dirs, and
`BuildPropertiesEngine`/`ManifestEngine`/`EvolutionWiringEngine` are already PDE-first, so this is mostly a
scaffold-envelope + layout change, not an engine rewrite. What differs:

- **Canonical PDE layout** — `src/` (Java) + `model/` (Ecores/genmodels) + `META-INF/MANIFEST.MF` + `build.
  properties` (`source.. = src/`, `output.. = bin/`, `bin.includes` ships `model/` — there is no Maven
  resources step) + PDE `.project`/`.classpath` (PDE nature + `requiredPlugins` container, **no m2e**). The
  genmodel's `modelDirectory` targets `/<bundle>/src`; the living `.settings` use `model`/`src` and route
  `freeze-and-bump` to the BSN-named sibling dirs (see the naming convention below).
- **No reactor** — the three plug-ins are standalone workspace projects (no parent pom, no parent
  `.project`); the shared **self-contained `.target`** and `category.xml` live in a dedicated
  `<livingBsn>.releng` project (nothing is written at the workspace root itself).
- **Bundle-SymbolicName naming convention** — with no parent directory to disambiguate, the plug-ins take
  **dotted** names off the living project's Bundle-SymbolicName rather than the Maven/Tycho `-model`/`-legacy`/
  `-migration` suffixes: the living model keeps its BSN (e.g. `org.eclipse.emf.examples.library`), and the
  siblings are `<livingBsn>.legacy` and `<livingBsn>.migration`. **Each project's directory name is its BSN**,
  and the projects are generated **directly in the workspace root** (there is no enclosing parent project).
  The **migration scaffold code's package** tracks the migration bundle's BSN — `<livingBsn>.migration.builder`,
  `.upgrade`, `.migrator` — recorded in the living `.settings` as `migrationBasePackage` so `freeze-and-bump`
  lands its copiers/migrators there; the *generated model types* those copiers cast to stay under the model's
  own `basePackage` (they live in the living + legacy bundles). Only the scaffold-generated migration code is
  repackaged this way — the `FreezeAndBumpSpec.migrationBasePackage` seam keeps the copier's imports resolving
  against `basePackage` while its class package follows the bundle. (Maven/Tycho splits and the *extract* flow,
  which copies pre-existing migration code, keep the shared `basePackage` — `migrationBasePackage` defaults to
  it.)
- **Self-contained target** — the Eclipse release (platform + EMF SDK), the framework runtime feature (from
  its p2 site), **and SLF4J** (the framework bundles `Import-Package org.slf4j`; under Maven/Tycho it was
  folded via `pomDependencies`, but a native target must list it — as an editable prerequisite, exactly as
  the framework's own self-hosting targets treat it; the emitted id is `slf4j.api`, adjustable to
  `org.slf4j.api` per platform).

Threaded through the same surface as Tycho: `EModelProjectSpec.setPackaging(PDE)`, `emodel:split
-Demf.packaging=pde`, the archetype `packaging=pde` property, and the New Project wizard's packaging
dropdown (Maven / Tycho / Native PDE). Covered by `ProjectScaffoldTest` and `LegacySplitExtractEngineTest`
(pom-less, PDE layout, PDE natures without m2e, `build.properties` shipping `model/`, the self-contained
target, and the genmodel/`.settings` PDE dirs). **Stage 1** is the envelope + layout + target; reproducible
headless CI still favors Tycho, so the Tycho style remains the escape hatch.

**Stage 2 — codegen without Maven (done).** A pom-less project can't run `mvn emodel:generate-all`, so the
one Maven-coupled capability (headless codegen, then `emf-codegen-maven-plugin`, now ModelForge) is now also reachable from the IDE: a **Cambium:
Generate Model Code** project action (the native-PDE / IDE equivalent of `generate-all`). It finds the
project's genmodels — the living tip plus, for a split, the sibling legacy project's frozen versions — via
the JDK-only `GenmodelDiscovery` (unit-tested in `emodel-tools-core`), and runs EMF's model-code generator
on each (`ModelCodeGenerator` in the UI bundle, using the same `org.eclipse.emf.codegen.ecore` generator
the Maven side does). The key simplification over the headless Maven engine: running **in the workbench**,
each genmodel's own `modelDirectory` (`platform:/resource/<bundle>/src`) resolves against the open
workspace, so no URI-map output routing is needed — it is exactly what the EMF genmodel editor's *Generate
Model Code* does, and JMerge preserves `@generated NOT` hand edits. The action is available on any EModel
project (Maven/Tycho IDE users benefit too), not only native PDE. (Runtime generation is exercised in a
real Eclipse, as with the other UI actions; the discovery logic + the generator-API compile are covered by
the build.)

**Stage 3 — feature + category for release (done).** A native PDE split has no reactor pom, so the release
container is a **PDE feature**: `PdeScaffold` now also emits a `<livingBsn>.feature/` project (a
`feature.xml` aggregating the living + legacy + migration plug-ins by their BSNs, `build.properties`, and a
`.project` with the PDE `FeatureNature`) plus a `category.xml` in the `<livingBsn>.releng` project. Together they make the split
**release-ready** — *Export &gt; Deployable features* builds a categorized p2 update site from them (or a
PDE headless feature build does), the same feature/category shape `releng/` uses for the framework's own
tooling. Generated for the `PDE` packaging on both the fresh scaffold and the extract; covered by the PDE
scaffold/extract tests (feature nature, the three aggregated plug-in ids, and the categorized site). This
completes the native-PDE staging: **envelope + layout + target** (1), **codegen without Maven** (2), and
**feature + category release** (3) — an IDE-first mode end to end, with Tycho remaining the escape hatch
for reproducible headless CI.

**Verified to assemble a p2 site.** The interactive *Export &gt; Deployable features* wizard cannot run
headlessly, but it ultimately drives the Eclipse **p2 publisher** to assemble a categorized p2 update site
— and that publisher is exactly what a Tycho `eclipse-feature` + `eclipse-repository` invokes. So the
generated native-PDE `feature.xml` + `category.xml` were fed **verbatim** into that machinery (against the
real built split bundles): the feature packages as `features/<id>_<version>.jar`, the three plug-ins ship
under `plugins/`, and the published `content.xml` carries the feature group IU **and** the `category.xml`'s
category IU (`p2.type.category=true`). i.e. the generated feature/category are valid p2 inputs that produce
the same deployable, categorized site the Export wizard would — only the driver differs (Tycho vs the IDE
wizard; the p2 assembly is identical). Captured by the opt-in `PdeFeatureExportIntegrationTest` (gated like
the preserve build IT: `-Ptycho-it` / `-Demf.tychoIt=true` + `-Demf.frameworkP2Repo`), which generates the
splits, wraps the harvested feature/category in the Tycho publisher harness, builds, and asserts the p2
site's feature jar + plug-ins + category IU.

## 8. Recommendation

- **Resolve §3 first.** If the motivation is escaping generated-code bloat, seriously consider
  **dynamic legacy** — it eliminates most of the bloat outright and dissolves the one structural
  constraint, often making the project split optional rather than necessary.
- **If you split, prefer Option B** (living + legacy-data + migration). It keeps both durable
  artifacts pristine, isolates the unavoidable straddle in one small module, and is the exact shape
  the repository already exercises in its own test fixtures — the lowest-risk target. Collapse to
  **Option A** if a third module is unwelcome.
- **Sequence the tooling** per §7; Phases 1–2 are low-risk and useful immediately, Phase 3 is the
  one-time cutover, Phase 4 makes it sustainable.

## 9. Open questions & risks

- **Independent versioning of the legacy artifact.** If legacy is republished rarely, a consumer may
  pin an older legacy bundle than the living one expects. The evolution builder tolerates this (it
  keys on nsURI strings), but CI should assert the two bundles' declared lineages agree.
- **Split point for a merged multi-package model.** When a living version and a frozen version share a
  dependent package at *different* versions (`Person 1.1.0` living vs `person105` frozen), the
  dependent must be duplicated across the split along the same line — verify no single generated
  package is claimed by both projects (an OSGi split-package hazard).
- **Type-safe into-terminal copier under Option A/C.** If you keep generated legacy *and* type-safe
  copiers, confirm the chosen module genuinely compile-depends on both sides before cutover (Phase 3
  should fail fast otherwise).
- **Eclipse project references.** In the IDE the split becomes two `.project`s; the living project's
  `.classpath`/`Require-Bundle` must not reference legacy (Option A/B), and the legacy/migration
  project must reference the living one.
