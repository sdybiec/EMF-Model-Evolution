# Cambium — brand

<img src="cambium-wordmark.svg" alt="Cambium" width="360">

**Cambium — your EMF models grow; your data keeps up.**

> 📖 A rendered, visual version of this guide — every mark on its correct ground, live palette
> swatches, the geometry spec, and the wizard family — is in [`brand-guide.html`](brand-guide.html)
> (self-contained; open it in a browser). This README is the plain-text reference.

The cambium is the thin living layer of a tree that lays down each new growth ring while every older
ring stays intact. That is the framework: each frozen version is a ring, the migrators are the living
layer that carries persisted data outward to the current ring, and old instances keep loading. The
mark is those growth rings — older rings recede inward, the **living outer ring is the current
version**, and the **bud** on it is the growth point where the next version is added (`freeze-and-bump`).

## Assets

| File | Use |
|---|---|
| [`cambium-mark.svg`](cambium-mark.svg) | logomark (icon), light backgrounds |
| [`cambium-mark-mono.svg`](cambium-mark-mono.svg) | single-ink stamp (weight, not colour, carries hierarchy) |
| [`cambium-favicon.svg`](cambium-favicon.svg) | favicon / small sizes (two rings + bud, reads to 16px) |
| [`cambium-wordmark.svg`](cambium-wordmark.svg) | horizontal lockup (mark + wordmark + tagline), light |
| [`cambium-wordmark-dark.svg`](cambium-wordmark-dark.svg) | horizontal lockup, dark |
| [`cambium-mark-lineage.svg`](cambium-mark-lineage.svg) | expert variant — rings fused with a status-badged lineage chain; the Eclipse Lineage-view icon |
| [`wizards/`](wizards/) | per-wizard banner images (see below) |

## Palette

The one rule that makes it read as *cambium*: **exactly one green — the living layer — against warm
neutral wood.** Never colour the inner rings; their job is to recede.

| Role | Light | Dark |
|---|---|---|
| Living accent (current ring, bud) | `#2E9E7B` | `#46C79A` |
| Old-wood rings (outer → inner) | `#9C907E` → `#B7AD9C` | `#8A7E6C` → `#6E6456` |
| Wordmark text | `#22201D` | `#F2EEE8` |
| Tagline / muted | `#8F8474` | `#A99E8F` |
| Dark background | — | `#1A1815` |

## Typography

"Cambium" is set in a **humanist / flared sans-serif** (Optima-like — organic, faintly calligraphic,
which rhymes with the botanical mark), medium weight, title case, gentle positive tracking. The
tagline is a plain UI sans, semibold, all-caps, wide tracking, in muted taupe.

The SVGs use a system-font stack (`Optima → Gill Sans → Calibri → Segoe UI`) so they render anywhere,
but rendering varies by machine. **For production, set the wordmark in one licensed humanist sans
(Optima, Gill Sans, or a free equivalent such as Work Sans / Fira Sans medium) and convert the letters
to outlines** so it is pixel-identical everywhere.

## Geometry (logomark)

64×64 canvas, centre (32, 32); ring radii **9 / 17 / 25** (even ~8-unit growth spacing); stroke
weights **2.2 / 2.4 / 3.4** (the living ring is heaviest so it dominates); bud at (32, 7) r 3.6, on the
outer ring's top; centre origin dot r ~2.1. Keep clear space ≥ one inner-ring radius around the mark.

## Lineage mark

`cambium-mark-lineage.svg` fuses the tree-rings (growth) with an ascending chain of **status-badged
lineage nodes** climbing to the living tip — MISSING (`#D64545`), GAP (`#E0A32E`), STUB (`#3E7FB5`),
OK (`#2E9E7B`), the four badge colours the Lineage view uses. It is wired as the Eclipse Lineage
view's icon (`plugin.xml`).

## Naming in the UI

The plug-in's **visual** identity was already Cambium (banners, wizard/view icons); its **strings**
now match. The rule mirrors the library principle — *Cambium on top, the `com.humanfactor.emf.emodel`
library underneath* — applied to display text:

- **Cambium names the product surfaces** a user navigates *through*: the **New ▸ Other…** and **Show
  View** category folders (`Cambium`), the plug-in name in *Help ▸ About* (`Cambium (EModel Tooling)`),
  the **Lineage view** tab (`Cambium Lineage`), each **wizard** title (`Cambium — New EModel Project`,
  page banner `Cambium: …`), the **project-menu commands** (`Cambium: Generate Migration Tests`), and
  every **dialog** title (`Cambium`).
- **"EModel" stays the technical qualifier** for the concrete nouns — `EModel Project`, `EModel
  Version`, `EModel Migrator` (the short labels under the *Cambium* wizard folder), and inside the
  branded titles (`Cambium — Add EModel Evolution`). Don't blanket-replace it: it *is* the library
  identity, and these are meaningful terms.
- **Identity ids are never branded** — the project nature, builder, and marker ids/types
  (`com.humanfactor.emf.emodel.ui.nature`/`.builder`/`.problem`) are API, not display text; renaming
  them would break installed projects and registered extensions.
- **The p2 install surfaces** follow the same rule: the feature labels and update-site category names
  a user sees in *Help ▸ Install New Software…* / *Check for Updates* are `Cambium (EModel Tooling)`
  and `Cambium (EModel Runtime)` (with `… Source` for the generated source features), matching the
  *Help ▸ About* plug-in name. Set in `releng/**/feature.xml`, `category.xml`, and the source-feature
  `labelSuffix`; the feature/category *ids* stay `com.humanfactor.emf.emodel[.runtime]`.

When adding a user-facing string, front it with **Cambium** if it names a surface or an entry point,
and keep **EModel** only where it's the precise technical noun.

### Where the strings live (externalized)

Every display string is externalized, so re-wording or re-branding the UI is a **properties edit, never
a Java or XML edit**:

- **`plugin.xml` + the bundle manifest** reference `%keys` resolved from
  [`com.humanfactor.emf.emodel.ui/…/plugin.properties`](../../com.humanfactor.emf.emodel.ui/src/main/resources/plugin.properties)
  (via `Bundle-Localization: plugin`) — the wizard/view/command/marker names + descriptions, the
  category folders, the menu labels, and `Bundle-Name`/`Bundle-Vendor`.
- **Strings set in Java** (wizard titles, field labels, validation/dialog messages, view-action names,
  quick-fix labels) come from an `org.eclipse.osgi.util.NLS` bundle — the `Messages` class backed by
  [`…/messages.properties`](../../com.humanfactor.emf.emodel.ui/src/main/resources/com/humanfactor/emf/emodel/ui/messages.properties).
  Runtime-varying strings use `{0}` placeholders filled with `NLS.bind`.

Both files are the single source of truth for wording and are translatable (drop a
`plugin_<locale>.properties` / `messages_<locale>.properties` alongside). Only default input values
(seed versions/paths like `1.0.0`, `plugin.xml`) remain inline in Java — they are data, not display
chrome. Non-ASCII is `\u`-escaped in both files so they load identically regardless of encoding.

## Wizard banners (`wizards/`)

One action-specific banner per authoring wizard, all built from the ring motif so the set reads as a
family. Intended for each wizard page's banner (`WizardPage.setImageDescriptor`):

| File | Wizard | Idea |
|---|---|---|
| `wizard-new-project.svg` | New Project | a single living ring — the first version |
| `wizard-add-version.svg` | Add Version | a new outer ring forming (dashed) over the existing rings |
| `wizard-new-migrator.svg` | New Migrator | two version nodes joined by an arrow — the step |
| `wizard-freeze-and-bump.svg` | Freeze-and-Bump | a frozen ring (cool tint + frost tick) with the next ring forming |
| `wizard-adopt.svg` | Adopt | an existing (grey) model wrapped by the first dashed Cambium ring — a graft |

## Icons in the plug-in

`plugin.xml` references the marks as SVG (`icons/cambium16.svg` for the wizards,
`icons/cambium-lineage.svg` for the view); the wizard pages load their banners (`icons/wizards/*.svg`)
via `EModelImages`. SVG renders in recent Eclipse; for an older release, generate PNG fallbacks with
[`releng/rasterize-icons.sh`](../../releng/rasterize-icons.sh) and repoint the references (see
[`releng/README.md`](../../releng/README.md)).
