<img src="branding/cambium-wordmark.svg" alt="Cambium" width="300">

# EModel Eclipse Tooling

The EModel workflow inside the Eclipse IDE — a thin UI over the same dependency-free
`emodel-tools-core` engines the [Maven goals](EModel-Developer-On-Ramp.md) use. This is the
user-facing companion to the [design spec](EModel-Eclipse-Tooling-Spec.md); the spec has the
architecture and the phase plan, this page is "what you get and how to install it." To see it in use, take the
[tour](EModel-Eclipse-Tour.md): clips and screenshots of starting, evolving, adopting and upgrading a model.

## What's in the plug-in

| Surface | What it does |
|---|---|
| **EModel project nature + builder** | marks a project EModel-managed; on each build runs the checks (lineage integrity with the brown-field baseline exemption, per-step migrator/coverage/stub, version-free-baseline hint, a **stale `.evolution` snapshot** check for read-mode projects, and a **stale/missing terminal `uri`** check for projects that register migrators in `plugin.xml`) and reports **Problem markers** at configurable severities |
| **Project badge (decorator)** | an at-a-glance mark that a project has adopted the framework: a small **Cambium badge** overlaid on the project icon in the Project/Package Explorer (bottom-right — the only free corner: the platform marks errors/warnings bottom-left, M2E marks Maven top-left, Eclipse marks the project type top-right), plus a **`[Cambium · v<tip>]`** suffix naming the latest lineage version (the living tip Ecore's own nsURI version, or just `[Cambium]` before a version exists). Decorates exactly the projects the Cambium menu is enabled on — one shared *is-an-EModel-project* predicate — and tracks the signal live (settings edit, version added, project open/close). Honors *Preferences ▸ General ▸ Appearance ▸ Label Decorations* |
| **Quick-fixes** (pull, not hunt) | every actionable marker proposes its next step, so the tool pulls you to the fix: missing step → **New Migrator** wizard; untested step → **Generate the migration test** (or *all*); no runtime adapter → **Generate Runtime Adapter**; stale/missing `.evolution` snapshot → **Write Evolution Resource**; version-free baseline → **Re-version (Strategy B)**; unimplemented hook / coverage gap → **open the step's copier**; integrity or stale-terminal-`uri` finding → **explain** it |
| **Quick Access** | every Cambium command shares one **Cambium** command category, so **Quick Access** (`Ctrl+3` / `⌘+3`) finds any of them by name from anywhere — type "Cambium" to list them, or the action name directly |
| **Start Here** front door | *File ▸ New ▸ … ▸ Cambium ▸ Start Here* — one page asks "what do you want to do?" and routes to the right wizard (new model / adopt / evolve) with the paved defaults pre-selected (Maven packaging, a dynamic model, and Adopt's recommended Strategy B); two info choices point consumers and bulk-upgraders at the right action. The enacted top fork of the [Golden Paths](GOLDEN-PATHS.md) decision tree; each wizard stays independently launchable |
| **New EModel Project** wizard | scaffolds a compilable, EModel-managed project (initial Ecore [+ genmodel], base copier, evolution builder, an OSGi bundle pom, a `src/main/resources/plugin.xml` registering the first version, `.settings`, `.project`). Being a bundle with its `plugin.xml` on the classpath is what lets its runtime, the IDE's launches and the Maven goals find its versions. A **"populate a runnable example"** option instead seeds a small worked example — a `<Model>` containing `Item`s, a second version that adds `Item.quantity`, and the generated migrator for the step — a dynamic model that compiles with no codegen and lands mid-workflow (the copier's `TODO` and missing test are builder quick-fixes) |
| **Adopt (Add EModel Evolution)** wizard | onboards an existing model — the Strategy **A (keep)** / **B (reversion)** baseline decision, additive scaffold, and the nsURI rewrite + settings for B |
| **Add Version / New Migrator / Freeze-and-Bump** wizards | the authoring steps; New Migrator previews the live schema delta. Freeze-and-Bump seeds its **New version** field from the living model's current tip, advanced by one segment — **major** (`2.0.0 → 3.0.0`) or **minor** (`2.0.0 → 2.1.0`) per the *Cambium ▸ Freeze and Bump increments the* preference (major by default). New Migrator and Freeze-and-Bump can optionally **register the migrator in `plugin.xml`** (adding the `<migrator>` element, and bumping the `emodel_evolution` terminal `uri` when the file has one: a project that keeps every version at its versioned path has none, because its runtime scans them) — the same wiring the Maven goals do with `-Demf.pluginXml`. Freeze-and-Bump also **writes the `<model>.evolution` snapshot** after freezing (on by default), so the resource the bumped terminal `uri` now points at exists rather than dangling as a "referenced resource cannot be found" — it reuses the Write Evolution launch, so it degrades gracefully (offers to generate the runtime adapter) when the facade is not built yet |
| **Generate Runtime Adapter** | writes `<Model>Upgrade` + `<Model>BatchUpgradeConfigurer`, threading the Strategy-B legacy bridge from `.settings`; the generated facade supports both classpath-scan and scan-free `.evolution` read-mode |
| **Write Evolution Resource** | re-emits a portable `<model>.evolution` snapshot for scan-free read-mode, via a launch running `WriteEvolutionCli` on the project's runtime classpath (run it after add-version / freeze-and-bump; the builder flags a stale snapshot) |
| **Generate Migration Tests** | scaffolds a delta-driven functional round-trip test (plus a sample source-version fixture) for every lineage step that lacks one — the same `new-migration-test` engine; already-tested steps are skipped, so it is safe to re-run after each add-version; the builder's `missing-test` marker offers per-step generation as a quick-fix |
| **Lineage view** (workflow home base) | an SWT dashboard: a **sortable, filterable table** — each step's `from -> to`, target `nsURI`, status badge (`OK`/`STUB`/`GAP`/`MISSING`), and **test coverage** — plus the integrity summary. Double-click a step to open its target Ecore; **right-click** for *Open Copier / Open Migrator / Reveal in Explorer*. The view menu toggles **Link with Editor** and a **workspace-wide** mode (all EModel projects at once), and hosts the whole-project actions (**Generate Model Code**, **Write Evolution Resource**, **Split**). Toolbar for the wizards, generate-runtime, generate-migration-tests, batch-upgrade, and export as **Mermaid** or **SVG** — so the whole workflow lives here. Opened with nothing to show, it greets you with a **getting-started hint** linking to Start Here, so "open the Lineage view" is the answer to *where is everything?* |
| **Batch-upgrade launch** | a launch type running `BatchUpgradeCli` on the project's runtime classpath (input/output/configurer dialog) |
| **Cambium context submenu** | one consolidated **Cambium ▸** submenu on the Package/Project Explorer right-click — the single home for the context actions, so it reads the same whether you select a `.ecore` or an EModel project. It appears only in a Cambium context and shows the section that fits the selection: on a **pre-adoption `.ecore`** the **Add EModel Evolution…** on-ramp; on an adopted project's **living-tip `.ecore`** **Freeze and Bump…** (both wizard pre-filled with that model); on an **EModel project** the whole-corpus **Generate** group, the structural **Split**, and the run/report actions; and always a **Show Lineage View** bridge. It does **not** appear on a frozen version snapshot (e.g. a `.ecore` in the legacy project), where no on-ramp applies (see the *Where do I find each action?* map below) |
| **Cambium preferences** | *Window ▸ Preferences ▸ Cambium* sets the defaults the wizards seed from — the `nsURI` base + host for new projects, the default rename matcher, whether/where migrators are wired into `plugin.xml`, and whether **Freeze and Bump increments the major or minor** version — plus the **per-check severity** each builder check reports at (`Default / Error / Warning / Info / Ignore`, one combo per check). Changing a severity re-runs the checks on your EModel projects |
| **Cambium project properties** | *Project ▸ Properties ▸ Cambium* (on an EModel project) overrides the workspace severities **per project**, writing `severity.<category>` into that project's `.settings`. **Inherit** clears the override (workspace default, then built-in, applies); a project override always wins over the workspace preference |
| **Getting-started cheat sheet** | *Help ▸ Cheat Sheets… ▸ Cambium* walks adopt → add version → migrator → runtime adapter → migration tests, launching each wizard/command inline; the wizard pages also carry **F1** context help |

### Where do I find each action?

Actions are anchored to the object they act on, so you look in one predictable place per object. The
context actions all live under the single **Cambium ▸** submenu (right-click); the per-step and
whole-lineage actions live in the **Lineage view**; project creation lives under **File ▸ New**. And from
anywhere, **Quick Access** (`Ctrl+3` / `⌘+3`) finds any Cambium command by name — they all share one
**Cambium** command category — so you never have to remember which surface hosts a given action.

| Action | Primary home | Also reachable from |
|---|---|---|
| Add EModel Evolution (Adopt) | Right-click a **pre-adoption** `.ecore` ▸ **Cambium** | New ▸ wizard; Lineage toolbar |
| Freeze and Bump | Right-click an adopted project's **living-tip** `.ecore` ▸ **Cambium** | New ▸ wizard; Lineage toolbar |
| Generate Model Code | Right-click an EModel project ▸ **Cambium** | Lineage view menu |
| Generate Runtime Adapter | Right-click an EModel project ▸ **Cambium** | Lineage toolbar |
| Generate Migration Tests | Right-click an EModel project ▸ **Cambium** | Lineage toolbar; marker quick-fix |
| Write Evolution Resource | Right-click an EModel project ▸ **Cambium** | Lineage view menu |
| Split into Living/Legacy/Migration | Right-click an EModel project ▸ **Cambium** | Lineage view menu |
| Add Version | **Lineage view** toolbar | New ▸ wizard |
| New Migrator | **Lineage view** toolbar | New ▸ wizard; marker quick-fix |
| Batch Upgrade | **Lineage view** toolbar | Cambium submenu; Quick Access |
| Export Mermaid / SVG | **Lineage view** toolbar | Cambium submenu; Quick Access |
| Open Copier / Open Migrator / Reveal | **Lineage view** (right-click a step) | — |
| New project / Start Here / examples | **File ▸ New ▸ … ▸ Cambium** | — |

The **Cambium ▸** submenu shows only the section that fits your selection (the `.ecore` on-ramp, or the
project's whole-corpus actions) and always offers **Show Lineage View** as a bridge to that hub. An action
whose preconditions aren't met explains why when invoked, rather than silently disabling.

Long-running actions (generation, the EMF Compare matcher, project creation) run off the UI thread with
a **progress dialog** instead of freezing the workbench; where a step boundary allows it, the dialog's
**Cancel** stops the run.

Everything mechanical is the shared engine, so the IDE and the Maven goals stay in lock-step. The
plug-in **defaults** the seams the [tutorials](EModel-Tutorial.md) teach; it does not hide them.

## Requirements

- **Eclipse 2025-06 or newer.** The tooling's icons are SVG, which SWT can only rasterize with the
  `org.eclipse.swt.svg` fragment — first shipped in 2025-06 (SWT 3.130.0) and not part of the base SDK.
  The feature *requires* it, so p2 installs it for you from the Eclipse release repo — keep **"Contact all
  update sites during install to find required software"** checked in the install wizard (the default).
  On an older Eclipse the fragment does not exist; SWT then throws *"Unsupported or unrecognized format"*
  on the SVG icons.
- Eclipse with the **EMF SDK** (the Ecore/GenModel editors + codegen the tooling reuses).
- A JDK 17 runtime (the framework and generated code target Java 17).

## Install

Build the p2 site with Tycho and install the feature (full steps in
[`releng/README.md`](../releng/README.md)):

```bash
mvn -Peclipse-ui install                 # build + install the OSGi bundles (tooling + runtime)
mvn -f releng/pom.xml clean verify       # build the features + p2 site
```

Then **Help ▸ Install New Software… ▸ Add… ▸ Local…**, point at
`releng/com.humanfactor.emf.emodel.repository/target/repository`. The site offers two categories:
**Cambium (EModel Tooling)** (install into your authoring Eclipse) and **Cambium (EModel Runtime)** (the framework bundles
a scaffolded project runs against — add to a project's target platform; needs the EMF runtime and the
`org.slf4j` API plus an SLF4J backend, e.g. from Eclipse Orbit). See [`releng/README.md`](../releng/README.md).

> **Eclipse 2025-06+ required, and keep "Contact all update sites…" checked.** The tooling's icons are
> SVG, which SWT renders only with the `org.eclipse.swt.svg` fragment (first shipped in 2025-06; see
> [Requirements](#requirements)). The feature *requires* it, so leave **"Contact all update sites during
> install to find required software"** checked in the install wizard — that lets p2 pull the fragment (and
> its JSVG dependency) from the Eclipse release repo. Without it the install fails on the missing
> requirement; on an Eclipse older than 2025-06 the fragment does not exist and SWT throws *"Unsupported or
> unrecognized format"* on the icons.
>
> **Upgrading an existing install:** the feature version does not change on every rebuild, so p2 may treat
> a same-version feature as already installed and skip it — leaving an older copy (without the `swt.svg`
> requirement) in place. **Uninstall the current Cambium (EModel Tooling) feature first** (or install into
> a clean Eclipse) so the new requirement resolves and the fragment is pulled in.

After installing, the [Start Here Smoke Test](Start-Here-Smoke-Test.md) checklist walks the front door's
routing, paved defaults, and info choices in a running IDE, and the
[Project Decorator Smoke Test](Project-Decorator-Smoke-Test.md) checks the adoption badge.

## How it relates to the Maven goals

The plug-in and the goals are two front-ends over one engine. Anything you can do in the IDE has a
headless `emodel:*` goal (and vice-versa) — see the [On-Ramp](EModel-Developer-On-Ramp.md). Use the
IDE for the guided, preview-first authoring flow and the live Lineage/markers feedback; use the goals
in CI and scripts. The `.settings` the wizards write and the pom `<configuration>` the goals read
carry the same model constants, so a project drives cleanly from either side.

## Status

Implemented and buildable as a `maven-bundle-plugin` bundle set (`-Peclipse-ui`), packaged for p2 via
the Tycho `releng/` tree (see the [spec §10](EModel-Eclipse-Tooling-Spec.md) for the per-phase state).
The p2 build and a live workbench run happen in a Tycho-capable, EMF-SDK Eclipse environment.
