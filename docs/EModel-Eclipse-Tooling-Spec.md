# EModel Eclipse Tooling — Specification

Status: draft spec (design only; no implementation). Companion to the
[Developer On-Ramp](EModel-Developer-On-Ramp.md), which documents the equivalent Maven goals, and to
the [brown-field adoption tutorial](EModel-Brownfield-Adoption-Tutorial.md) / [spec](EModel-Brownfield-Adoption-Spec.md),
whose Strategy A/B on-ramp this tooling surfaces as the **Adopt** wizard (§4.5).

## 1. Purpose & scope

Bring the EModel evolution workflow into the Eclipse IDE: guided **wizards** for the authoring
steps, an incremental **builder** that surfaces the framework's checks as Problem markers with
quick-fixes, and a **Lineage view** that shows evolution health and launches every action. It is a
UI over the same dependency-free engines the Maven goals use — additive, not a replacement.

### In scope
- Five wizards: New EModel Project, **Adopt (Add EModel Evolution)** — the brown-field on-ramp with
  the Strategy A/B baseline decision — Add Version, New/Reconcile Migrator, Freeze-and-Bump.
- An `EModel` project nature + incremental builder producing Problem markers with quick-fixes
  (including the brown-field baseline exemption and a "re-version" quick-fix).
- A Lineage view (status dashboard) with secondary actions: run checks & refresh, generate model
  code (EMF-native), **generate the runtime adapter** (facade + legacy bridge), batch-upgrade
  instances, scaffold a migration test.
- p2 feature + update site.

### Non-goals
- Reimplementing the Ecore/GenModel editors — reuse EMF's own.
- Writing the copier hook **bodies** (the developer's migration logic) — the tooling scaffolds,
  previews, and checks; it does not author transforms.
- Changing the runtime upgrade engine or the Maven goals (they remain the headless path).

## 2. Reuse & execution model (hybrid)

Everything mechanical already exists as **JDK-only engines** in `emodel-tools-core`; the plugin
calls them in-process. Two operations need more than the engines and are delegated.

| Concern | Executed by |
|---|---|
| Scaffolding (versions, migrators, freeze-and-bump), diff, renames, checks, status | `emodel-tools-core` engines, **in-process** |
| Java code generation from genmodels | **EMF-native** (`org.eclipse.emf.codegen.ecore` Generator) |
| Batch-upgrade of instances (needs the app's runtime classpath) | An Eclipse **launch** running `BatchUpgradeCli` |

```mermaid
flowchart TD
  subgraph IDE["Eclipse plugin (com.humanfactor.emf.emodel.ui)"]
    W["Wizards"]; B["Incremental builder"]; V["Lineage view"]; M["Markers + quick-fixes"]
  end
  subgraph Core["emodel-tools-core (JDK-only engines, OSGi bundle)"]
    E["Scaffold / Diff / Rename / Coverage / CopierTargetGuard / LineageStatus / LineageIntegrity / SampleInstance"]
  end
  EMF["EMF codegen (native Generate)"]
  L["Launch: BatchUpgradeCli (project runtime classpath)"]
  MVN["emodel-maven-plugin (headless, unchanged)"]

  W --> E; B --> E; V --> E; M --> E
  V --> EMF; V --> L
  MVN --> E
```

Consequence: `emodel-tools-core` must ship as an **OSGi bundle** (it is already dependency-free, so
this is a manifest, not a code change) so both the plugin and the Maven plugin consume the same jar.

### 2.1 Plugin components & architecture

Inside the UI bundle, four **UI-facing** groups (wizards, platform integration, view, launch) sit on a
thin **services** layer that is the only thing touching the engines, EMF codegen, and settings —
keeping UI code free of engine/IO detail.

```mermaid
flowchart TB
  subgraph PLAT["Eclipse Platform + EMF (reused)"]
    JF["JFace / SWT"]; RES["core.resources"]; IDE["ui.ide (markers)"]; DBG["debug.core (launch)"]
    EMFED["EMF Ecore/GenModel editors + Generator"]
  end
  subgraph UI["com.humanfactor.emf.emodel.ui"]
    direction TB
    subgraph WZ["Wizards"]
      NPW["NewProjectWizard"]; ADW["AdoptWizard (brown-field)"]; AVW["AddVersionWizard"]; MGW["Migrator / Reconcile Wizard"]; FBW["FreezeAndBumpWizard"]
    end
    subgraph PL["Platform integration"]
      NAT["EModelNature"]; BLD["EModelBuilder"]; MRK["Marker type + Resolutions"]; LDG["BatchUpgrade LaunchDelegate"]
    end
    subgraph VW["Lineage view"]
      LV["LineageView (SWT tree)"]; ACT["Actions / Handlers"]; MEX["MermaidExporter"]
    end
    subgraph SVC["Services (shared, UI-agnostic)"]
      SET["SettingsStore"]; DIS["ModelDiscovery"]; INT["ModelIntrospectionService"]; FAC["EngineFacade"]; CGN["CodegenService"]; PRV["PreviewService"]
    end
  end
  subgraph CORE["emodel-tools-core (OSGi, JDK-only engines)"]
    ENG["Scaffold / Diff / Rename / Coverage / CopierTargetGuard / LineageStatus / LineageIntegrity / SampleInstance"]
  end
  RUN["BatchUpgradeCli (project runtime classpath)"]

  WZ --> SVC
  VW --> SVC
  PL --> SVC
  FAC --> ENG
  CGN --> EMFED
  LDG --> RUN
  WZ --> JF
  LV --> JF
  BLD --> RES
  MRK --> IDE
  LDG --> DBG
```

| Component | Eclipse type | Responsibility |
|---|---|---|
| `NewProjectWizard` | `Wizard` + new-project page | scaffold layout, nature, pom, `.settings`; open Ecore |
| `AdoptWizard` | `Wizard` | brown-field on-ramp: detect model, A/B baseline decision, additive scaffold (+ nsURI rewrite for B), `.settings`, optional freeze/regen |
| `AddVersionWizard` | `Wizard` | add-version with preview |
| `Migrator / Reconcile Wizard` | `Wizard` | new/reconcile with delta+rename+scenario preview |
| `FreezeAndBumpWizard` | `Wizard` | freeze-and-bump with re-point preview |
| `EModelNature` | `IProjectNature` | mark project; own the builder lifecycle |
| `EModelBuilder` | `IncrementalProjectBuilder` | run checks on the delta → markers; optional auto-repoint |
| Marker resolutions | `IMarkerResolutionGenerator` | quick-fixes |
| `LineageView` | `ViewPart` | SWT tree grouped by model + action toolbar |
| `MermaidExporter` | action | export the lineage in `lineage-doc` Mermaid form |
| `BatchUpgradeLaunch` | `ILaunchConfigurationDelegate` | run `BatchUpgradeCli` on the project classpath |
| `SettingsStore` | service | read/write `.settings` (per-model keys) |
| `ModelDiscovery` | service | find models, versions, copiers/migrators; recognize a pre-adoption flat model |
| `ModelIntrospectionService` | service | wrap `ModelIntrospector` — read an existing `.ecore`/`.genmodel` into adoption facts |
| `EngineFacade` | service | typed calls into the tools-core engines, incl. `adopt` (base copier + evolution builder + Strategy-B nsURI rewrite) and `generateRuntimeAdapter` (facade + configurer + legacy bridge) |
| `CodegenService` | service | drive EMF-native `Generator` (one / all genmodels) |
| `PreviewService` | service | compute wizard previews (delta, renames, file text, merge diff) |

## 3. Project model

### 3.1 EModel nature & builder
- A project becomes EModel-managed when it carries the **`com.humanfactor.emf.emodel.ui.nature`**
  nature (the `nature` extension of the `com.humanfactor.emf.emodel.ui` bundle). The New Project wizard adds it (green-field). For an **existing** project, `Configure ▸ Add
  EModel Evolution` is context-sensitive: a project already in the corpus layout just gets the nature
  toggled on; a **plain EMF project** (a flat `model/foo.ecore`, no versions) launches the **Adopt
  wizard** (§4.5), which makes the baseline decision before adding the nature.
- The nature installs the incremental **`EModelBuilder`** (§5) and gates the context menus/view.
- **One nature per project**, regardless of how many models it hosts; the builder and view handle
  each model independently (§3.3, §6).

### 3.2 Settings — `.settings` is the source of truth
IDE settings live in `.settings/com.humanfactor.emf.emodel.ui.prefs`; the wizards read them and pass
values **explicitly** to the engines and to any launched goal (no reliance on pom parsing).

| Key | Meaning |
|---|---|
| `modelName`, `basePackage`, `nsUriBase`, `modelFileBaseName` | model constants |
| `modelDirectory`, `outputDirectory`, `testOutputDirectory` | layout roots |
| `nsUriStrategy` = keep \| reversion | brown-field baseline strategy chosen at adoption (§4.5) |
| `baselineVersion` | the version the existing schema was declared as (e.g. `1.0.0`) |
| `legacyNsUri` = `<old-nsURI>=<version>` | Strategy B legacy bridge; threaded into the generated runtime adapter |
| `projectName` | runtime artifact/bundle the generated evolution builder scans |
| `renameMatcher` = heuristic \| compare \| all | rename detection default |
| `copierStyle` = typesafe \| reflective | copier default |
| `repointPrevious` = true \| false | freeze-and-bump re-point default |
| `severity.<check>` = error \| warning \| info \| ignore | per-check marker severity |
| `preview` = true \| false | show preview pages |
| `autoRepointOnSave` = true \| false | builder auto-runs copier re-point on save (default false) |

The New Project wizard still writes the pom `<configuration>` block (so headless Maven works), but the
IDE never depends on it for its own values.

**Multi-model projects** key the model constants per model — `model.<Name>.basePackage`,
`model.<Name>.nsUriBase`, … — with the flat keys above acting as project-wide defaults; a
single-model project just uses the flat keys.

### 3.3 Model discovery
Versions are discovered from `modelDirectory/<host>/<Model>/<version>/<base>.ecore` (the same layout
the goals use); the living model (freeze-and-bump shape) is the version-free `<base>.ecore` at the
model root. Migrators/copiers are located by the scaffold naming conventions under `basePackage`. A
project may host **several models** (several `<Model>` dirs under `<host>`); each is discovered and
treated independently by the builder and view.

**Pre-adoption models.** A flat `model/foo.ecore` with no versions directory and no nature is a
*pre-adoption* brown-field model — discovery flags it and the view offers **Adopt** (§4.5) rather than
the evolution actions. After adoption the project is in the normal mixed state (a frozen baseline
snapshot plus a living model); under Strategy A the baseline node is badged **version-free (exempt)**
with a *Re-version* affordance, and under Strategy B its `baselineVersion` node is annotated with the
`legacyNsUri` bridge.

## 4. Wizards

Common pattern: **input page(s) → preview page → Finish**. Preview is computed by the engines; Finish
applies and opens the relevant editor. All inputs default from `.settings`.

### 4.1 New EModel Project
- Inputs: project name/location; `groupId`/`artifactId`/`package`; `modelName`; initial version;
  `nsUriBase`/`host`; `modelFileBaseName`; first-version kind (dynamic|generated); default matcher &
  copier style.
- Finish: create the project layout, initial `.ecore` (+ genmodel if generated), base copier,
  evolution builder, `pom.xml` (with `<configuration>`), add the nature + builder, write `.settings`,
  open the initial Ecore in EMF's editor.

### 4.2 Add Version
- Inputs: model (if several); new version; kind (dynamic|generated).
- Preview: target path + the skeleton Ecore to be written.
- Finish: `VersionScaffold`; open the new Ecore.

### 4.3 New / Reconcile Migrator
- Inputs: source & target versions (dropdowns from discovered versions); scenario (pre-selected from
  the diff); rename matcher; copier style; generated-source/target.
- Preview: the **schema delta** (`SchemaDiffEngine`), **detected renames** (`RenameDetector`), the
  **suggested scenario(s)**, and the copier+migrator to be written. If a copier already exists, the
  wizard switches to **Reconcile** and shows a non-destructive **merge diff**.
- Finish: `MigratorScaffold.generate` or `.reconcile`; open the copier at its first hook.

### 4.4 Freeze-and-Bump
- Inputs: new version; living Ecore (auto-detected); living genmodel (optional); additional Ecores
  (multi-package); scenario; copier style; re-point toggle.
- Preview: the freeze (snapshot + package rename), the nsURI bump, the scaffolded pair, and the
  **re-point** of the previous terminal copier.
- Finish: `FreezeAndBumpEngine.run`; offer to EMF-generate the frozen snapshot (§6); open the living
  Ecore.

```mermaid
stateDiagram-v2
  [*] --> Inputs
  Inputs --> Preview: Next (engines compute delta / renames / scenario / files)
  Preview --> Inputs: Back
  Preview --> Apply: Finish
  Apply --> OpenEditor: write files + refresh workspace
  OpenEditor --> [*]
  note right of Preview
    Reconcile path shows a merge diff
    instead of new-file preview
  end note
```

### 4.5 Adopt (Add EModel Evolution) — brown-field on-ramp

The Eclipse form of `emodel:adopt`. Reached from `Configure ▸ Add EModel Evolution` (or the view's
**Adopt** action) on a plain EMF project. It centers on the one decision the brown-field tutorial
names — the **baseline identity, Strategy A or B** — and is the only wizard whose Finish can be
**destructive** (Strategy B rewrites the `.ecore` nsURI and regenerates), so the preview and warnings
carry more weight.

- **Detect page**: pick the existing `.ecore` (+ `.genmodel`); `ModelIntrospectionService` reports
  nsURI, base package, model name, and whether the nsURI is **version-free**.
- **Decision page**: the **A/B radio** with the trade-off stated inline —
  - **A · keep** `http://acme.com/foo` — old data loads untouched, identity decision deferred; cannot
    `freeze-and-bump` until re-versioned.
  - **B · reversion** → `http://acme.com/foo/1.0.0` — standard loop unlocked now, legacy bridge keeps
    old data loading, **but the model is regenerated**.
  Default **A**; recommend **B** when the model is version-free *and* the developer indicates they are
  about to add a version. Also collects `baselineVersion`, `projectName`, and a **freeze-now** toggle.
- **Preview page**:
  - **A** — the two additive files (`Base<Model>VersionCopier`, `<Model>EvolutionBuilder`);
    non-destructive.
  - **B** — a **diff of the `.ecore` nsURI rewrite**, a prominent **"breaking identity change — the
    model will be regenerated"** banner (mirrors the Maven `adopt` warning), the recorded
    **legacy alias**, plus the two files.
- **Finish**: add the nature + builder; `EngineFacade.adopt` writes the base copier and evolution
  builder (for B, rewrites the nsURI and re-introspects); write `.settings`
  (`nsUriStrategy`/`baselineVersion`/`legacyNsUri`/`projectName`); **for B, run `CodegenService`** to
  regenerate immediately; optionally freeze the baseline; open the Lineage view. The legacy alias is
  remembered so **Generate Runtime Adapter** (§6) threads the bridge automatically.

```
┌─ Add EModel Evolution — Baseline ───────────────────────────────────────────┐
│ Detected  foo.ecore   nsURI http://acme.com/foo   (version-free)             │
│ Baseline version  [ 1.0.0 ]      Project to scan  [ com.acme.foo ]           │
│                                                                              │
│ Baseline identity                                                            │
│  ( ) A · keep the nsURI          old data loads; defer the identity change   │
│  (•) B · re-version → /1.0.0      standard loop now; regenerates the model    │
│         ⚠ breaking identity change — existing instances bridged via legacy   │
│ [ ] Freeze the baseline now                                                  │
│                                       [ Next ▸ (preview) ]  [ Cancel ]       │
└──────────────────────────────────────────────────────────────────────────────┘
```

### 4.6 UI sketch — Migrator wizard (representative)

Page 1 collects inputs (defaults from `.settings`); Page 2 previews what the engines computed.

```
┌─ New Migrator — Task ──────────────────────────────┐   ┌─ Preview — 1.0.0 → 1.1.0 ───────────────────────────┐
│ Source version  [ 1.0.0 ▾ ]                        │   │ Schema delta                                        │
│ Target version  [ 1.1.0 ▾ ]                        │   │   − priority : EInt        + urgency : EString       │
│ Scenario        [ attribute-transform ▾ ] (auto)   │   │   + done : EBoolean                                 │
│ Renames    (•) heuristic  ( ) compare  ( ) all     │   │ Detected renames   priority → urgency  (compare)    │
│ Copier     (•) type-safe  ( ) reflective           │   │ Scenario           attribute-transform              │
│ [x] generated source   [x] generated target        │   │ Files to write                                      │
│                                                     │   │   ▸ upgrade/TaskUpgrade…CopierV1_0_0.java   [ view ] │
│                                                     │   │   ▸ migrator/TaskMigratorV1_0_0.java        [ view ] │
│                                                     │   │ (existing copier → Reconcile: shows a merge diff)   │
│                       [ Next ▸ ] [ Cancel ]        │   │            [ ◂ Back ] [ Finish ] [ Cancel ]         │
└─────────────────────────────────────────────────────┘   └──────────────────────────────────────────────────────┘
```

The other wizards follow the same two-panel shape: New Project (project + model constants → layout
preview), Add Version (version + kind → skeleton preview), Freeze-and-Bump (new version + living
files → freeze/bump/scaffold/re-point preview).

## 5. Incremental builder & markers

`EModelBuilder` runs the checks and maps each engine finding to a Problem marker. Severity is
configurable (§3.2). **Implemented in P3** via the tested `ProjectCheckEngine`, which returns typed
findings the builder translates to markers; it currently runs a full re-check on each build
(incremental-delta scoping is a later optimization). The rows below are the target set; P3 wires
lineage-integrity, missing-migrator, coverage, unimplemented-hook, and the version-free-baseline hint,
with the copier-targets guard and the reversion-regen marker still to compose in.

| Check (engine) | Trigger | Default severity | Marker on | Quick-fix resolution |
|---|---|---|---|---|
| Lineage integrity (`LineageIntegrityEngine`) | any Ecore/migrator change | error | project / offending file | explain; open the offending Ecore/migrator |
| Copier targets (`CopierTargetGuardEngine`) | copier/migrator/living Ecore change | error | the stale copier | **Run re-point** (rewrite target to the frozen snapshot) — or auto-applied (below) |
| Coverage gap (`MigrationCoverageEngine`) | Ecore or copier change | warning | the copier | open copier at the hook; regenerate the scenario stub |
| Unimplemented hook (status `STUB`) | copier has `TODO` | info | the copier `TODO` line | open the `TODO` |
| Missing migrator (status `MISSING`) | version added, no migrator | warning | the target Ecore | **Open New-Migrator wizard** for the step |
| Version-free baseline can't evolve | freeze-and-bump attempted on a Strategy-A version-free baseline | info | the living Ecore | **Re-version (Strategy B)** — launch Adopt in reversion mode |
| Model not regenerated after reversion | Strategy-B nsURI rewrite with stale generated `eNS_URI` | warning | the genmodel / package | **Generate model code** |

The builder passes the declared baseline nsURI (from `.settings` `baselineVersion`/`nsUriStrategy`)
to `LineageIntegrityEngine.analyze(…, baselineNsUri)` so a Strategy-A **version-free baseline is
exempt** from the "nsURI ends in its version" rule — the same P0 exemption the `check-lineage` goal
uses — while uniqueness and the migrator-graph rules still apply.

```mermaid
sequenceDiagram
  participant U as Developer
  participant WS as Workspace (resource delta)
  participant B as EModelBuilder
  participant E as tools-core engines
  participant PM as Problem markers
  WS->>B: .ecore / copier / migrator changed
  B->>E: diff + coverage + copier-target + lineage (affected steps)
  E-->>B: findings
  B->>PM: create/replace markers (severity per settings)
  U->>PM: invoke quick-fix
  PM->>E: run re-point / scaffold, or
  PM->>U: open wizard / editor
```

Markers appear in the standard Problems view; each carries its quick-fixes:

```
Problems  ▾
  ✗ Copier V1_0_0 targets the living package (should target widget200)      upgrade/…CopierV1_0_0.java:22
        Quick Fix ▸  • Re-point to the frozen snapshot
                     • Open copier
  ⚠ Step 1.1.0 → 2.0.0: 1 change unaddressed (done)                          model/…/2.0.0/task.ecore
        Quick Fix ▸  • Open copier at the hook
  ⚠ Step 2.0.0 → 3.0.0: no migrator                                          model/…/3.0.0/task.ecore
        Quick Fix ▸  • New Migrator wizard for 2.0.0 → 3.0.0
```

**Auto re-point on save.** When `autoRepointOnSave` is enabled (§3.2, default off), the builder
does not just raise a copier-targets marker — it applies the re-point itself as part of the build,
logging the edit, so the stale cast never reaches the developer. Off by default so the tooling
doesn't silently rewrite source; on, it makes the invariant self-healing. The quick-fix remains
available regardless.

## 6. Lineage view

A view (`EModel ▸ Lineage`) rendering the whole-model dashboard.

- **Rendering**: a **native SWT** tree/graph (no external/browser dependency). When the project
  hosts several models the tree **groups by model** — each model is a top-level node whose children
  are its versions and steps; a single-model project shows the steps directly. Each step is badged
  `OK` / `STUB` / `GAP` / `MISSING` (`LineageStatusEngine`), and each model node carries its
  integrity summary (`LineageIntegrityEngine`). An **Export as Mermaid** action writes the same
  lineage as a Mermaid graph (the `lineage-doc` format) for embedding in docs/PRs — SWT for viewing,
  Mermaid for sharing.
- **Navigation**: double-click a version → open its Ecore; double-click a step → open its copier.
- **Toolbar / context actions**:
  - Refresh; Run checks (re-run the builder checks on demand).
  - Add Version / New Migrator / Freeze-and-Bump (launch the wizards).
  - **Generate model code** — EMF-native generation for the selected version's genmodel, or all
    genmodels (equivalent to `generate-all`, driven through the EMF `Generator`).
  - **Generate runtime adapter** — `RuntimeAdapterScaffold` (equivalent to `generate-runtime`):
    writes `<Model>Upgrade` + `<Model>BatchUpgradeConfigurer`, **threading the `legacyNsUri` bridge
    from `.settings`** so a Strategy-B project's old instances stay loadable with no extra input.
  - **Adopt** — on a *pre-adoption* model (§3.3), launches the Adopt wizard (§4.5).
  - **Re-version** — on a Strategy-A version-free baseline, launches Adopt in reversion mode.
  - **Batch-upgrade instances** — a wizard that picks an input/output folder and the app's
    `BatchUpgradeConfigurer`, then runs `BatchUpgradeCli` via an Eclipse launch on the project's
    runtime classpath.
  - **Scaffold migration test** — `SampleInstanceEngine` + `MigrationTestScaffold` for the step.
  - **Export as Mermaid** — write the lineage as a Mermaid graph (`lineage-doc` format); open the
    generated lineage doc.

UI sketch (a two-model project; toolbar left-to-right = refresh · run-checks · generate · add-version ·
new-migrator · freeze · batch-upgrade · scaffold-test · export-Mermaid):

```
┌─ Lineage ───────────────────────[⟳ ✓ ⚙ ＋ ⇲ ❄ ⇪ ⚗ ⇧]┐
│ ▾ Task     integrity: OK (1 terminal, no cycles)      │
│     1.0.0 → 1.1.0    ● OK       2 addressed            │
│     1.1.0 → 2.0.0    ◐ STUB     hooks TODO            │
│     2.0.0 → 3.0.0    ✗ MISSING  no migrator            │
│ ▾ Person   integrity: OK                              │
│     1.0.0 → 1.1.0    ● OK                              │
└────────────────────────────────────────────────────────┘
  double-click a version → open Ecore · a step → open copier
```

```mermaid
flowchart LR
  subgraph View["Lineage view"]
    H["Integrity: OK (1 terminal, no cycles)"]
    S1["1.0.0 -> 1.1.0  OK"]
    S2["1.1.0 -> 2.0.0  STUB"]
    S3["2.0.0 -> 3.0.0  MISSING"]
  end
  S3 -. quick action .-> NM["New-Migrator wizard"]
  S2 -. double-click .-> COP["open copier"]
  View -. toolbar .-> GEN["Generate code (EMF)"] & BU["Batch-upgrade launch"] & TST["Scaffold test"]
```

## 7. Bundles, extension points, dependencies

### 7.1 Bundles / feature
- `emodel-tools-core` — OSGi bundle (`com.humanfactor.emf.tools`, exports `com.humanfactor.emf.tools`,
  JRE-only imports). ✅ done (§10 P0).
- `com.humanfactor.emf.emodel.ui` — wizards, nature, builder, markers, resolutions, view, launch.
  Skeleton (nature + no-op builder + New Project wizard) ✅ done (§10 P1) as a profile-gated
  `maven-bundle-plugin` module; Tycho repackaging in P7.
- `com.humanfactor.emf.emodel.feature` — groups the two bundles (EMF/platform from the target).
  ✅ scaffolded under `releng/` (§10 P7).
- `com.humanfactor.emf.emodel.repository` — the p2 update site (`eclipse-repository` + `category.xml`).
  ✅ scaffolded under `releng/` (§10 P7).

### 7.2 Eclipse extension points
| Extension point | Use |
|---|---|
| `org.eclipse.ui.newWizards` | the five wizards (incl. **Adopt**) |
| `org.eclipse.core.resources.natures` / `.builders` | EModel nature + `EModelBuilder` |
| `org.eclipse.ui.ide.markerResolution` + a custom marker type | quick-fixes (incl. **Re-version**, **Generate model code**) |
| `org.eclipse.ui.views` | the Lineage view |
| `org.eclipse.ui.menus` / `commands` / `handlers` | context actions, `Add EModel Evolution`, **Generate runtime adapter** |
| `org.eclipse.debug.core.launchConfigurationTypes` | the batch-upgrade launch |

### 7.3 Dependencies
- Required: `org.eclipse.ui`, `org.eclipse.core.resources`, `org.eclipse.jface`,
  `org.eclipse.emf.ecore`, `org.eclipse.emf.codegen.ecore(.ui)`, `emodel-tools-core`.
- Optional (detected at runtime): `org.eclipse.emf.compare` — enables the `compare`/`all` rename
  matcher in the migrator wizard; absent → heuristic only.
- `org.eclipse.jdt.ui` (optional) — open `.java` at a specific member for quick-fixes.

### 7.4 Distribution
Built with **Tycho** alongside the existing reactor; EMF (and optional EMF Compare) targets resolved
through the **`emf-p2-mirror`**. Published as a p2 update site; users install the feature.

## 8. Key assumptions
- `emodel-tools-core` stays dependency-free so it can be an OSGi bundle shared by IDE + Maven.
- Model layout matches the goals' corpus/live-model conventions.
- The developer has EMF SDK installed (Ecore/GenModel editors, codegen).
- Batch-upgrade requires the project to provide a `BatchUpgradeConfigurer` (as today).
- **Adoption Strategy B is destructive**: the Adopt wizard rewrites the `.ecore` nsURI and regenerates
  the model. It always shows the diff + warning and never proceeds without confirmation; Strategy A is
  additive-only. The legacy bridge is **opt-in**, lives in the generated runtime adapter, and is
  driven by the `legacyNsUri` setting — matching the Maven contract.

## 9. Resolved decisions

- **Lineage graph** renders as a **native SWT** tree/graph, with an **Export as Mermaid** action
  (§6) — SWT for viewing, Mermaid for sharing.
- The builder can **auto-run re-point on save**, gated by the `autoRepointOnSave` preference (§3.2,
  §5); default off.
- **Multi-model projects** use a single nature; the view groups by model and the builder treats each
  model independently; model constants are keyed per model in `.settings` (§3.1–§3.3, §6).
- **Brown-field adoption** is a first-class **Adopt wizard** (§4.5) surfacing the Strategy A/B baseline
  decision, not a bare nature toggle; the destructive Strategy-B path is preview-gated; the runtime
  adapter (with the legacy bridge) is a Lineage-view action; the builder honors the version-free
  baseline exemption (§5). `emodel-tools-core` engines back all of it (`ModelIntrospector`,
  `AdoptionScaffold`, `RuntimeAdapterScaffold`, `LineageIntegrityEngine` baseline overload).

No open questions remain; the spec is ready for the §10 implementation plan.

## 10. Implementation steps plan

```mermaid
flowchart LR
  P0 --> P1 --> P2 --> P2B --> P3 --> P4 --> P5 --> P6 --> P7 --> P8
  P0["P0 tools-core → OSGi bundle"]
  P1["P1 UI skeleton: nature + builder stub + .settings + New Project wizard"]
  P2["P2 Add-Version / Migrator / Freeze wizards + preview"]
  P2B["P2.5 Adopt wizard (A/B) + runtime-adapter action + brown-field settings/markers"]
  P3["P3 builder runs checks → markers"]
  P4["P4 marker quick-fixes"]
  P5["P5 Lineage view + actions (incl. EMF-native generate, scaffold test)"]
  P6["P6 batch-upgrade launch"]
  P7["P7 feature + p2 update site (Tycho) + docs"]
  P8["P8 optional EMF Compare matcher"]
```

1. **P0 — Bundle the engine. ✅ Done.** `emodel-tools-core` is packaged as an OSGi bundle
   (`maven-bundle-plugin`, `Bundle-SymbolicName: com.humanfactor.emf.tools`, `Export-Package:
   com.humanfactor.emf.tools`); being JDK-only it imports nothing but JRE packages, so it resolves in
   any OSGi runtime. Verified both ways: the Maven plugin builds/consumes it unchanged, and an Equinox
   probe installs it, `resolveBundles()` → RESOLVED, the package is a real export capability, and a
   class loads through the bundle classloader. *(prereq for everything)*
2. **P1 — Plugin skeleton. ✅ Done.** The engine core lives in `emodel-tools-core` (JDK-only,
   unit-tested): `ProjectScaffold` writes the whole new-project layout (initial Ecore [+ genmodel],
   base copier + evolution builder via `AdoptionScaffold`, `pom.xml` with `<configuration>`, README,
   `.settings`, `.project` with the nature/builder, `.classpath`), and `EModelSettings` reads/writes
   the `.settings/<QUALIFIER>.prefs` store. The `com.humanfactor.emf.emodel.ui` bundle is the thin
   Eclipse layer: `EModelNature`, the no-op `EModelBuilder` (P3 fills it in), and the **New EModel
   Project** wizard (delegates to `ProjectScaffold`), wired via `plugin.xml`. It is a profile-gated
   `maven-bundle-plugin` module (`mvn -Peclipse-ui …`) that compiles + packages against Maven-Central
   platform jars (JFace/SWT/Workbench) — the default reactor stays Central-only and portable. Verified:
   121 tools-core tests green; the UI bundle compiles and packages with a correct OSGi manifest
   (imports the engine + JFace/SWT/UI) and `plugin.xml` at the jar root. A live workbench run and the
   Tycho/p2 repackaging land in P7.
3. **P2 — Authoring wizards. ✅ Done.** `AddVersionWizard`, `NewMigratorWizard` (with a live schema-
   delta preview via `SchemaDiffEngine`, versions from `ModelDiscovery`), and `FreezeAndBumpWizard`,
   each thin over the tools-core engines (`VersionScaffold` / `MigratorScaffold` / `FreezeAndBumpEngine`).
   A shared `EModelProjectContext` adapts the `IProject` to the engines' `Path`/`EModelSettings`. New
   tested engine piece: `ModelDiscovery` (versions, version Ecores, pre-adoption detection). *Deferred
   to a follow-up:* the reconcile merge-diff and the rename/scenario preview controls (generate is
   wired; reconcile is a one-call swap).
4. **P2.5 — Brown-field adoption. ✅ Done.** `AdoptWizard` (detect via `ModelIntrospector`, the A/B
   baseline radio, additive scaffold via `AdoptionScaffold`, the Strategy-B nsURI rewrite +
   re-introspect, `.settings` writeback incl. `legacyNsUri`, and nature activation) and the
   `GenerateRuntimeAdapterHandler` command (`RuntimeAdapterScaffold`, threading the legacy bridge from
   `.settings`). The new `.settings` keys (§3.2) are in `EModelSettings`. *Deferred to P3:* the
   builder's baseline-exemption wiring and the **Re-version** / **Generate model code** markers (they
   live in the builder, which P3 implements).
5. **P3 — Checks as markers. ✅ Done.** The check itself is a tested tools-core engine,
   `ProjectCheckEngine` (composes `LineageIntegrityEngine` with the brown-field baseline exemption,
   `LineageStatusEngine` per-step migrator/coverage/stub, and the version-free-baseline hint; applies
   the `severity.<category>` overrides, dropping `ignore`d ones). `EModelBuilder` runs it on each build
   and translates the typed findings to EModel Problem markers (a declared `problemmarker` subtype) at
   the mapped severity, anchored on the target Ecore or the project. *Deferred:* the copier-targets
   guard as a marker (engine exists; not yet composed in) and incremental-delta scoping (a full
   re-check runs each build — fine for the model sizes here). Quick-fixes are P4.
6. **P4 — Quick-fixes. ✅ Done.** `EModelMarkerResolutionGenerator` supplies resolutions keyed by the
   marker's `category` attribute: missing-migrator → open the **New Migrator** wizard for the step;
   coverage/stub → **open the copier** (via the copier-path attribute the builder now records);
   version-free baseline → **Re-version (Strategy B)** via the Adopt wizard; lineage → **explain** the
   violation. Registered on the EModel marker type. *Deferred with their source markers:* run-re-point
   (needs the copier-targets marker) and generate-model-code (needs the reversion-regen marker).
7. **P5 — Lineage view. ✅ Done.** `LineageView` (SWT `TreeViewer`) renders the model, its steps
   badged OK/STUB/GAP/MISSING, and the integrity summary — all from the tested
   `LineageOverviewEngine`; it follows the workbench selection, refreshes, and double-click opens a
   version's Ecore. Toolbar: Refresh, the four authoring wizards (Add-Version / New-Migrator / Freeze /
   Adopt), **Generate Runtime Adapter** (shared `RuntimeAdapterGenerator`), and **Export as Mermaid**
   (`LineageDocEngine` → a `<Model>-Lineage.generated.md` opened in the editor). *Deferred:* EMF-native
   **generate code** (needs the EMF `Generator` — the `CodegenService`), **scaffold migration test**,
   **batch-upgrade** (P6), and multi-model grouping (one model per project today).
8. **P6 — Batch-upgrade. ✅ Done.** A real `EModel Batch Upgrade` launch type
   (`org.eclipse.debug.core.launchConfigurationTypes`): `BatchUpgradeLaunchDelegate` extends JDT's
   `AbstractJavaLaunchConfigurationDelegate`, so it runs `BatchUpgradeCli` as a Java application on the
   **project's runtime classpath** (the app's generated classes + its `BatchUpgradeConfigurer` are
   visible) with the `--configurer/--input/--output/[--ext]/[--strict]` args. The Lineage view's
   **Batch-upgrade** action opens a small dialog (prefilled from `.settings`), then `BatchUpgradeLauncher`
   builds and launches the config. Adds `debug.core` + `jdt.launching` to the bundle.
9. **P7 — Package & ship. ✅ Scaffolded + documented.** A separate, opt-in Tycho `releng/` tree: the
   **feature** (`com.humanfactor.emf.emodel.feature` — the engine bundle + the UI bundle), a p2
   **repository** (`eclipse-repository` + `category.xml`), and a Tycho aggregator that folds the
   Maven-built OSGi bundles into its target platform (`pomDependencies=consider`) and resolves the
   Eclipse platform + EMF SDK from a release p2 repo. Plus the install/build guide (`releng/README.md`)
   and the user-facing [Eclipse tooling companion](EModel-Eclipse-Tooling.md). The feature/category/poms
   are validated for structure + bundle-symbolic-name consistency; running the p2 build and installing
   into a live workbench happen in a Tycho-capable, EMF-SDK Eclipse environment (out of scope for the
   Central-only default reactor).
10. **P8 — Optional. ✅ Done.** The New Migrator wizard offers a **Detect renames** toggle and a
   matcher chooser (`heuristic` / `compare` / `all`); `compare`/`all` are enabled only when the
   `compare` detector is on the classpath, via the tested `RenameDetector.availableNames()` (EMF
   Compare present ⇒ the `emodel-tools-compare` service is discovered). On Finish the chosen
   `RenameDetector` runs over the two Ecores and `applyTo`s the spec before scaffolding — the same
   detection the `new-migrator` goal's `-Demf.autoRenames` uses. Absent EMF Compare, the options
   disable with an explanatory tooltip and heuristic is used. (Shipping the optional `compare` bundle
   in the feature is a separate install choice; the default feature stays EMF-Compare-free.)
