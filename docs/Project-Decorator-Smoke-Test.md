<img src="branding/cambium-wordmark.svg" alt="Cambium" width="300">

# Project Decorator — Smoke Test

A short manual checklist for the **EModel-project label decorator**: the Cambium badge (plus a
`[Cambium · v<tip>]` suffix naming the latest lineage version) overlaid on a project when it has adopted
the framework. Decoration is drawn by a running Eclipse and keyed off live workspace events, so a headless
build cannot exercise it — verify it in a target IDE after installing the p2 site. The predicates it
decorates by (`EModelSettings.namesAModel()` and `LineageOverviewEngine.tipVersion`) are unit-tested
headless; this checklist covers the visual + liveness half.

**Est. time:** ~5 min. **Pass criterion:** every ☐ below observed as written.

## Setup

- ☐ Install the **Cambium (EModel Tooling)** feature into a target Eclipse (see
  [EModel-Eclipse-Tooling.md ▸ Install](EModel-Eclipse-Tooling.md#install)) and **restart**.
- ☐ Have a workspace with (a) at least one **non-EModel** project (any plain Java/Maven project) and
  (b) room to create an EModel project.

## A · The badge appears on adopted projects, and only those

- ☐ In the **Project/Package Explorer**, the non-EModel project shows **no** Cambium badge.
- ☐ Provision an EModel project (e.g. **File ▸ New ▸ Example… ▸ Cambium Examples ▸ Extended Library Model
  Example**, or the New EModel Project wizard). When it appears, its project icon carries a small **Cambium
  badge in the bottom-left corner**, and its label ends with a **`[Cambium · v<tip>]`** suffix naming the
  latest version (e.g. `[Cambium · v1.1.0]` for the Extended Library example).
- ☐ The badge and suffix are **only** on the project node — its child folders/files are undecorated.
- ☐ The badge does **not** overlap or replace the project's own error/warning marker overlay: introduce a
  problem (or note the example's builder markers) → the error/warning decoration sits **bottom-right**, the
  Cambium badge **bottom-left**; both are visible.

## B · It tracks the adoption signal live (no manual refresh)

- ☐ In the EModel project, delete `.settings/com.humanfactor.emf.emodel.ui.prefs` (or open it and clear
  `modelName`) → within a moment the **badge disappears** without restarting or manually refreshing the
  view. (The Cambium **Configure** menu likewise stops offering the project actions — the mark and the
  actions agree.)
- ☐ **Edit ▸ Undo** / restore the file → the **badge reappears**.
- ☐ **Close** the project (right-click ▸ Close Project) → the closed project shows no badge; **Open** it
  again → the badge returns.
- ☐ **Cut a new version** (Cambium ▸ Freeze and Bump, or Add Version) so a higher version appears in the
  corpus → the **`[Cambium · v<tip>]` suffix updates to the new tip** (e.g. `v1.1.0` → `v1.2.0`) without a
  restart or manual refresh.

## C · It honors the platform Label Decorations toggle

- ☐ **Window ▸ Preferences ▸ General ▸ Appearance ▸ Label Decorations** lists **EModel Project (Cambium)**
  with its description; it is **checked** by default.
- ☐ **Uncheck** it, **Apply** → the badge disappears from all projects. **Re-check**, **Apply** → it
  returns. (No restart needed.)

## Results

| Group | Result | Notes |
|---|---|---|
| A · Badge appears (adopted only) | ☐ pass / ☐ fail | |
| B · Live tracking | ☐ pass / ☐ fail | |
| C · Preference toggle | ☐ pass / ☐ fail | |

**Tester / date / Eclipse version:** ______________________

### If something fails
- No badge ever → the `org.eclipse.ui.decorators` registration or the `icons/cambium-ovr.svg` overlay
  (check the **Error Log** view); confirm the decorator is listed and checked under Label Decorations.
- Badge on the wrong projects, or disagreeing with the Configure menu → the shared
  `EModelProjects.isEModelProject` / `EModelSettings.namesAModel` predicate.
- Badge or suffix goes stale (doesn't clear/reappear/re-version until a manual refresh or restart) → the
  decorator's workspace resource listener (the `.settings`/`.ecore`/open/close delta handling), not the
  predicate.
- Wrong or missing version suffix → the `LineageOverviewEngine.tipVersion` scan / the per-project tip
  cache and its eviction on `.ecore` add/remove.
- Badge collides with the error/warning overlay → the `IDecoration.BOTTOM_LEFT` quadrant in
  `EModelProjectDecorator`.
