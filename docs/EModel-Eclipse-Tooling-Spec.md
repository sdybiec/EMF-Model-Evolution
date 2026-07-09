# EModel Eclipse Tooling — Specification

Status: draft spec (design only; no implementation). Companion to the
[Developer On-Ramp](EModel-Developer-On-Ramp.md), which documents the equivalent Maven goals.

## 1. Purpose & scope

Bring the EModel evolution workflow into the Eclipse IDE: guided **wizards** for the authoring
steps, an incremental **builder** that surfaces the framework's checks as Problem markers with
quick-fixes, and a **Lineage view** that shows evolution health and launches every action. It is a
UI over the same dependency-free engines the Maven goals use — additive, not a replacement.

### In scope
- Four wizards: New EModel Project, Add Version, New/Reconcile Migrator, Freeze-and-Bump.
- An `EModel` project nature + incremental builder producing Problem markers with quick-fixes.
- A Lineage view (status dashboard) with secondary actions: run checks & refresh, generate model
  code (EMF-native), batch-upgrade instances, scaffold a migration test.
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
      NPW["NewProjectWizard"]; AVW["AddVersionWizard"]; MGW["Migrator / Reconcile Wizard"]; FBW["FreezeAndBumpWizard"]
    end
    subgraph PL["Platform integration"]
      NAT["EModelNature"]; BLD["EModelBuilder"]; MRK["Marker type + Resolutions"]; LDG["BatchUpgrade LaunchDelegate"]
    end
    subgraph VW["Lineage view"]
      LV["LineageView (SWT tree)"]; ACT["Actions / Handlers"]; MEX["MermaidExporter"]
    end
    subgraph SVC["Services (shared, UI-agnostic)"]
      SET["SettingsStore"]; DIS["ModelDiscovery"]; FAC["EngineFacade"]; CGN["CodegenService"]; PRV["PreviewService"]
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
| `ModelDiscovery` | service | find models, versions, copiers/migrators |
| `EngineFacade` | service | typed calls into the tools-core engines |
| `CodegenService` | service | drive EMF-native `Generator` (one / all genmodels) |
| `PreviewService` | service | compute wizard previews (delta, renames, file text, merge diff) |

## 3. Project model

### 3.1 EModel nature & builder
- A project becomes EModel-managed when it carries the **`com.humanfactor.emf.emodel.nature`**
  nature. The New Project wizard adds it; a `Configure ▸ Add EModel Support` command toggles it on an
  existing project.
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
the goals use); the living model (freeze-and-bump shape) is the unversioned `<base>.ecore` at the
model root. Migrators/copiers are located by the scaffold naming conventions under `basePackage`. A
project may host **several models** (several `<Model>` dirs under `<host>`); each is discovered and
treated independently by the builder and view.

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

### 4.5 UI sketch — Migrator wizard (representative)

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

`EModelBuilder` runs on resource deltas and maps each engine result to Problem markers. Severity is
configurable (§3.2); a full build re-checks everything, an incremental build re-checks only affected
steps.

| Check (engine) | Trigger | Default severity | Marker on | Quick-fix resolution |
|---|---|---|---|---|
| Lineage integrity (`LineageIntegrityEngine`) | any Ecore/migrator change | error | project / offending file | explain; open the offending Ecore/migrator |
| Copier targets (`CopierTargetGuardEngine`) | copier/migrator/living Ecore change | error | the stale copier | **Run re-point** (rewrite target to the frozen snapshot) — or auto-applied (below) |
| Coverage gap (`MigrationCoverageEngine`) | Ecore or copier change | warning | the copier | open copier at the hook; regenerate the scenario stub |
| Unimplemented hook (status `STUB`) | copier has `TODO` | info | the copier `TODO` line | open the `TODO` |
| Missing migrator (status `MISSING`) | version added, no migrator | warning | the target Ecore | **Open New-Migrator wizard** for the step |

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
- `emodel-tools-core` — add OSGi metadata (exported packages, no deps).
- `com.humanfactor.emf.emodel.ui` — wizards, nature, builder, markers, resolutions, view, launch.
- `com.humanfactor.emf.emodel.feature` — groups the two + required EMF bundles.
- `com.humanfactor.emf.emodel.updatesite` — the p2 repository.

### 7.2 Eclipse extension points
| Extension point | Use |
|---|---|
| `org.eclipse.ui.newWizards` | the four wizards |
| `org.eclipse.core.resources.natures` / `.builders` | EModel nature + `EModelBuilder` |
| `org.eclipse.ui.ide.markerResolution` + a custom marker type | quick-fixes |
| `org.eclipse.ui.views` | the Lineage view |
| `org.eclipse.ui.menus` / `commands` / `handlers` | context actions, `Add EModel Support` |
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

## 9. Resolved decisions

- **Lineage graph** renders as a **native SWT** tree/graph, with an **Export as Mermaid** action
  (§6) — SWT for viewing, Mermaid for sharing.
- The builder can **auto-run re-point on save**, gated by the `autoRepointOnSave` preference (§3.2,
  §5); default off.
- **Multi-model projects** use a single nature; the view groups by model and the builder treats each
  model independently; model constants are keyed per model in `.settings` (§3.1–§3.3, §6).

No open questions remain; the spec is ready for the §10 implementation plan.

## 10. Implementation steps plan

```mermaid
flowchart LR
  P0 --> P1 --> P2 --> P3 --> P4 --> P5 --> P6 --> P7 --> P8
  P0["P0 tools-core → OSGi bundle"]
  P1["P1 UI skeleton: nature + builder stub + .settings + New Project wizard"]
  P2["P2 Add-Version / Migrator / Freeze wizards + preview"]
  P3["P3 builder runs checks → markers"]
  P4["P4 marker quick-fixes"]
  P5["P5 Lineage view + actions (incl. EMF-native generate, scaffold test)"]
  P6["P6 batch-upgrade launch"]
  P7["P7 feature + p2 update site (Tycho) + docs"]
  P8["P8 optional EMF Compare matcher"]
```

1. **P0 — Bundle the engine.** Add OSGi manifest/exports to `emodel-tools-core`; verify both the
   Maven plugin and a probe bundle resolve it. *(prereq for everything)*
2. **P1 — Plugin skeleton.** UI bundle; `EModel` nature + no-op builder; `.settings` read/write; the
   **New EModel Project** wizard (creates layout, nature, pom, opens the Ecore). Ship this first — it
   makes projects the rest can target.
3. **P2 — Authoring wizards.** Add-Version, New/Reconcile Migrator (with diff/rename/scenario
   preview and reconcile merge-diff), Freeze-and-Bump (with re-point preview). All call tools-core.
4. **P3 — Checks as markers.** Implement `EModelBuilder` to run coverage / copier-targets / lineage /
   status on deltas and produce markers at configurable severities.
5. **P4 — Quick-fixes.** Marker resolutions: run re-point, open copier at hook, open New-Migrator
   wizard for a missing step, explain integrity violations.
6. **P5 — Lineage view.** Status/integrity dashboard, navigation, and the action toolbar including
   **EMF-native generate** (single + all) and **scaffold migration test**.
7. **P6 — Batch-upgrade.** A launch-configuration type that runs `BatchUpgradeCli` on the project
   runtime classpath, with an input/output/configurer wizard.
8. **P7 — Package & ship.** Tycho feature + p2 update site via `emf-p2-mirror`; install docs; a short
   "Eclipse tooling" companion to the On-Ramp.
9. **P8 — Optional.** Detect EMF Compare and enable the `compare`/`all` matcher in the migrator
   wizard when present.
```
