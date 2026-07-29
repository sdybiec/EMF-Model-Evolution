<img src="branding/cambium-wordmark.svg" alt="Cambium" width="300">

# Start Here Front Door — Smoke Test

A manual checklist for the `Cambium: Start Here` wizard and the **Extended Library example** it routes to
(Group F). The front door's routing is built on JFace's `WizardSelectionPage`/`IWizardNode` and its paved
defaults on per-wizard hints — behavior a headless build cannot exercise, so verify it in a running
Eclipse after installing the p2 site. See [GOLDEN-PATHS.md](GOLDEN-PATHS.md) for what each journey is
meant to do.

**Est. time:** ~20 min. **Pass criterion:** every ☐ below observed as written.

## Setup

- ☐ Install the update site (`releng/com.humanfactor.emf.emodel.repository/target/repository`, or its
  `…-SNAPSHOT.zip`) into a target Eclipse via **Help ▸ Install New Software ▸ Add ▸ Local/Archive**, pick
  **Cambium (EModel Tooling)**, finish, and **restart**.
- ☐ Confirm the tooling loaded: **Window ▸ Preferences** shows a **Cambium** page.
- ☐ Have one throwaway workspace with (a) no projects, and later (b) an existing EMF `.ecore`/`.genmodel`
  project for the Adopt/consume paths.

## A · Launch & selection-page behavior

- ☐ **File ▸ New ▸ Project…** → a **Cambium** category lists **Start Here (choose your path)** (it also
  appears under **File ▸ New ▸ Other…**). Its icon is the Cambium mark.
- ☐ Open it. Window title reads **Cambium — Start Here**; the page heading reads **What do you want to
  do?** with the "…paved defaults. See docs/GOLDEN-PATHS.md" description.
- ☐ Six radio choices are shown: four routing choices (the first is **Just evaluating? Try the worked
  example**), then a **— or, no new project needed —** separator, then two info choices (Consume,
  Bulk-upgrade).
- ☐ **On open, nothing is selected and Next is disabled.** (Finish is disabled throughout the selection
  page.)
- ☐ Select each of the four routing choices in turn — **Next enables** each time and any info message
  clears.

## B · Routing + paved defaults (the core of the prototype)

**B0 — Example routes to the example wizard**
- ☐ Select **Just evaluating? Try the worked example**, click **Next** → you land on **Extended Library
  evolution example** (the same wizard as Group F). **Back** returns to the selection page. (Full finish
  is exercised in Group F.)

**B1 — New model routes and paves Maven + dynamic**
- ☐ Select **Start a new evolvable model**, click **Next** → you land on **Cambium: New EModel Project**.
- ☐ **Generated model** checkbox is **unchecked** (dynamic — the paved default).
- ☐ Check **Split layout** so the **Packaging** dropdown enables → it reads **Maven** (the paved default).
- ☐ Click **Back** → you return to the **Start Here** selection page (not straight out of the wizard).

**B2 — Adopt routes and paves Strategy B**
- ☐ (Select the existing EMF project in Package/Project Explorer first.) Reopen Start Here, select
  **Adopt an existing EMF model**, **Next** → you land on **Cambium: Add EModel Evolution**.
- ☐ The baseline-identity radio **B · re-version…** is **pre-selected** (not A). This is the front door's
  Strategy-B nudge; the user can still switch to A.
- ☐ **Back** returns to the selection page.

**B3 — Evolve routes**
- ☐ (With an existing Cambium/EModel project selected.) Select **Cut the next version of a Cambium
  model**, **Next** → you land on **Cambium: Freeze and Bump**. **Back** returns to the selection page.

## C · Info choices (route nowhere)

- ☐ Select **Consume a model (read its instances)** → **Next stays disabled**, an information message
  appears ("This journey isn't a project wizard — follow the steps below, then Cancel"), and the
  description names the generated facade + **Cambium: Generate Runtime Adapter**.
- ☐ Select **Bulk-upgrade instance files** → same behavior; description names **Cambium: Batch Upgrade** /
  `emodel:batch-upgrade`.
- ☐ Select a routing choice again → **Next re-enables** and the info message clears (the two are mutually
  exclusive as expected).
- ☐ From an info choice, **Cancel** closes the wizard cleanly (nothing created).

## D · End-to-end finish (each routed journey produces its artifacts)

- ☐ **New model:** run B1's wizard to **Finish** with defaults → a new project is created with the corpus
  layout, `.settings`, base copier, and evolution builder; no genmodel (dynamic).
- ☐ **Adopt:** run B2's wizard to **Finish** leaving Strategy B selected → the base copier + evolution
  builder are scaffolded and the nsURI is re-versioned (the wizard reports the legacy-bridge warning).
- ☐ **Evolve:** run B3's wizard to **Finish** → a frozen version snapshot + a scaffolded migrator appear
  (confirm in the **Cambium Lineage** view).
- ☐ Each finished journey is a single **Edit ▸ Undo** (the operations are undoable).

## E · Regression — standalone wizards unchanged by the hints

The hints must only fire via the front door; launching the wizards directly must keep their own defaults.

- ☐ **File ▸ New ▸ Other… ▸ Cambium ▸ EModel Project** (directly, not via Start Here): **Generated**
  unchecked and **Packaging** = **Maven** — unchanged.
- ☐ Launch the Adopt wizard directly — **File ▸ New ▸ Other… ▸ Cambium ▸ EModel Evolution (Adopt existing
  model)**, or right-click an `.ecore` ▸ **Cambium ▸ Add EModel Evolution**: the baseline-identity radio
  defaults to **A · keep** (not B) — proving the front door's Strategy-B pre-selection did not leak into
  the standalone launch.

## F · Extended Library example (the penalty-free evaluation path)

The example wizard is thin over the JDK-only `ExtLibraryExampleScaffold` (unit-tested headless), so this
group verifies the two things a headless build cannot: that it is reachable both ways, and that the
provisioned project is a live, builder-active Cambium project. Use a clean workspace.

**F1 — Reachable both ways**
- ☐ **File ▸ New ▸ Example…** → a **Cambium Examples** category lists **Extended Library Model Example**
  (this mirrors EMF's own **New ▸ Example…** placement). Its icon is the Cambium mark. It also appears
  under **File ▸ New ▸ Other… ▸ Cambium Examples**.
- ☐ The Start Here route from **B0** lands on the *same* wizard.

**F2 — Wizard page**
- ☐ Window title reads **Cambium — Extended Library Example**; the page heading reads **Extended Library
  evolution example** with the "…adopted, then evolved one version" description.
- ☐ The **Project name** field defaults to **extlibrary-example**; the blurb describes the two-version
  sandbox. Clearing the name shows the "Project name is required" error and disables **Finish**.

**F3 — Finish provisions the two-version example**
- ☐ **Finish** with defaults → a project **extlibrary-example** is created and builds without errors
  (check the **Problems**/**Error Log** views).
- ☐ The corpus holds **two** versions under `src/main/resources/model/…/extlibrary/`: **1.0.0** and
  **1.1.0** (note the path segment is `extlibrary`, lower-case — the brown-field nsURI segment, distinct
  from the `EXTLibrary` model name).
- ☐ Only **1.1.0**'s `.ecore` has `Book.subtitle`; **1.0.0** does not.
- ☐ `src/main/java` contains the base version copier, the `…EvolutionBuilder`, and a scaffolded
  `…Migrator…` for the 1.0.0 → 1.1.0 step; `.settings` records the adopt strategy (`keep`).
- ☐ Open the **Cambium Lineage** view → it shows the **two-version** lineage for the example, with the
  1.0.0 → 1.1.0 step and its migrator.
- ☐ (Optional) Run the module's migration tests / build → the 1.0.0 → 1.1.0 upgrade passes, confirming the
  sandbox is genuinely runnable, not just a static tree.

**F4 — Self-contained**
- ☐ No network fetch or extra install was required to provision or build the example (the model ships
  bundled in the tooling).

## Results

| Group | Result | Notes |
|---|---|---|
| A · Launch & selection | ☐ pass / ☐ fail | |
| B · Routing + defaults | ☐ pass / ☐ fail | |
| C · Info choices | ☐ pass / ☐ fail | |
| D · End-to-end finish | ☐ pass / ☐ fail | |
| E · Regression | ☐ pass / ☐ fail | |
| F · Extended Library example | ☐ pass / ☐ fail | |

**Tester / date / Eclipse version:** ______________________

### If something fails
- Wrong menu / not listed → the `org.eclipse.ui.newWizards` registration or bundle install; check the
  **Error Log** view for resolution errors. For Group F specifically, the example lives under its own
  `com.humanfactor.emf.emodel.ui.examples` ("Cambium Examples") category.
- Group F: only one version, or the wrong path segment → `ExtLibraryExampleScaffold` (the brown-field
  segment is keyed off the nsURI segment `extlibrary`, not the `EXTLibrary` model name).
- Next never enables on a routing choice → `WizardSelectionPage.setSelectedNode` / `IWizardNode` wiring.
- Back exits the wizard instead of returning to the selection page → nested-wizard navigation.
- A hint leaks into a standalone launch (Group E fails) → the `setRecommend*` default in the wizard.
