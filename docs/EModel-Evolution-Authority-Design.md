# EModel Evolution — Authority & Drift Design

> **Decide who owns which fact.** Structure and behavior stay with the ecores, genmodels, and
> migrator classes. The *lineage graph* is derived from them. The *framework specs* that project
> metadata cannot express — ResourceFactory load/save options, content handlers, terminal/entry
> URIs, the baseline nsURI↔version declaration — become **authored data** in an overlay, merged into
> the derived lineage to produce the full `EModelEvolution`. The committed `.evolution` snapshot is
> the reconciliation point, checked both directions in CI.

This doc records the design for evolving the relationship between **project metadata** and the
**`.evolution`** model. It supersedes the implicit "project metadata is the single source of truth"
assumption with a **layered authority** model.

## 1. Problem

Today the lineage is *derived*: the generated `<Model>EvolutionBuilder` plus `StandaloneProjectMap`
scan the classpath (walking jars for `plugin.xml`) and build an in-memory `EModelEvolution` that
drives upgrades. Derivation guarantees the evolution is always fresh — but it can only carry facts
that live *in* project metadata.

The specs the EMF framework actually needs at load/save time do **not** live there:

- **Load/save options** — `AbstractEvolutionBuilder.createLoadOptionKeys()` /
  `createSaveOptionKeys()` are **hardcoded in framework code**. EMF project metadata (plugin.xml,
  MANIFEST, genmodel, ecore) has no structural slot for `ResourceFactory` options.
- **Content-handler nsURI patterns**, **terminal/entry URIs**, and the **baseline nsURI↔version
  declaration** (the Strategy A version-free tip) are likewise injected from generated builder code,
  not discovered.

So the "single source of truth = project metadata" premise is *already* false: those facts live in a
hidden third source (builder code). The redesign is about giving them a real, reviewable home.

## 2. Two shapes considered

1. **Invert** — `.evolution` becomes the system of record; discovered metadata is used only to
   detect drift.
2. **Augment derivation** — keep metadata authoritative, add a new discoverable carrier (per-version
   sidecar / genmodel annotations) so the scan can populate the options.

Neither is adopted wholesale. §3 explains why; §4 is the chosen design.

### 2.1 Why not full inversion (Option 1 alone)

- **Not self-contained.** Migrators are *classes* referenced by nsURI; the record cannot contain
  behavior, so the runtime still needs the migrator jars regardless. "System of record" ≠
  "self-sufficient."
- **Freshness inverts.** Derivation can never be stale; a canonical record *can* disagree with the
  code it governs. Every authoring goal would have to update the record, and the drift check would
  have to be trustworthy and always-on, or the record silently lies.
- The structural layer (versions, migrator graph) is the part that changes *most* and is *most*
  mechanical — exactly the layer that benefits from derivation and least wants a hand-maintained
  canonical copy.

### 2.2 Why not scattered metadata (Option 2 alone)

- **You invent a carrier anyway** — EMF has no native slot, so any of genmodel `GenAnnotation`s, a
  per-version sidecar, plugin.xml extensions, or MANIFEST headers is proprietary.
- **Options are directional and version-scoped** (a load option may apply only to *old* resources;
  save ≠ load). Encoding "which option, which version, load vs. save" across scattered per-project
  files is *more* complex than one central graph — the shape a model holds well and a properties
  file holds badly.
- **It does not generalize** — it solves options but leaves content handlers, terminal URIs, and the
  baseline declaration homeless. The wall gets re-hit per fact type.

## 3. Fact ownership

The design starts from *who rightfully owns each fact*, not from a single winner:

| Fact | Owner | Mechanism |
|---|---|---|
| EClasses / features / structure | ecore + genmodel | as today |
| Migrator behavior | migrator classes | as today (classpath) |
| Version set, nsURI↔version, migrator **graph** | **derived** from metadata | scan (`StandaloneProjectMap` + builder) |
| Load/save `OptionKey`s | **authored** overlay | metadata cannot express |
| Content-handler nsURI patterns | **authored** overlay | metadata cannot express |
| Terminal / entry URIs | **authored** overlay | editorial decision |
| Baseline nsURI↔version (version-free tip) | **authored** overlay | editorial decision |

> The split is **derived = structural/mechanical**, **authored = editorial/framework-spec**. The
> layer that changes most (structure) stays derived and never drifts; the layer metadata can't hold
> gets a first-class home.

## 4. Chosen design — layered merge

```mermaid
flowchart LR
  MD["Project metadata<br/>(ecore, genmodel, migrators)"] -->|scan/derive| DER["Derived lineage<br/>(versions + migrator graph)"]
  OV["Evolution overlay<br/>(authored: options, handlers,<br/>terminal URIs, baseline)"] --> MERGE
  DER --> MERGE["merge"]
  MERGE --> EVO["EModelEvolution (full)"]
  EVO -->|write-evolution| SNAP[".evolution snapshot (committed)"]
  SNAP -->|ResourceEvolutionSource| RT["Runtime upgrades (O(1))"]
  MD -.->|check-evolution: drift both ways| SNAP
```

- **Derive** the structural layer exactly as today.
- **Author** a small **overlay** — a partial `.evolution` (or a focused "evolution spec") that owns
  *only* the facts in the authored rows of §3.
- **Merge** derived + overlay → the full `EModelEvolution`. The hardcoded defaults in
  `AbstractEvolutionBuilder` move *out of code and into the overlay* (with the current values as the
  scaffolded default, so behavior is unchanged on day one).
- **Snapshot** with `write-evolution`; **read** at runtime with `ResourceEvolutionSource`
  (already O(1) vs. the O(bundles) jar-walk).
- **Check** with `check-evolution`, extended to reconcile **both** directions (see §6).

This captures Option 1's real prize — options/handlers/terminal/baseline get a central, reviewable,
diffable home — **without** taking on stale-record risk on the structural layer. It is also the
incremental path: Option 2's carrier simply *is* this overlay, and more facts can migrate into it
over time; if full inversion is ever wanted, the structural layer is the only thing left to move.

## 5. What already exists (and is reused)

The trajectory is already pointed here; the design makes it authoritative rather than advisory.

| Capability | Class / goal | Role in this design |
|---|---|---|
| Read a `.evolution` at runtime | `ResourceEvolutionSource` | the runtime read path for the snapshot |
| Emit the snapshot from the build | `write-evolution` (`WriteEvolutionMojo` → `WriteEvolutionCli`) | produce the committed snapshot |
| Drift check (two-way) | `check-evolution` (`EvolutionResourceCheckEngine`) | structural (missing + orphan) and overlay (dangling handler) drift — §6 |
| Aggregate across projects | `StandaloneProjectMap` | derive the structural layer (incl. living/legacy split) |
| Option keys (today hardcoded) | `AbstractEvolutionBuilder.create{Load,Save}OptionKeys()` | source values move into the overlay |

## 6. Drift semantics (the real "system of record" decision) — implemented

Placing facts in a file is layout; the authority decision is **what wins on conflict** and **whether
the check gates**. `check-evolution` (`EvolutionResourceCheckEngine`) now reasons both directions,
file-based (no runtime), reporting three kinds of drift:

- **Structural — missing** (an on-disk authored version absent from the snapshot): the snapshot is
  stale. **On-disk metadata wins** — regenerate (`write-evolution`).
- **Structural — orphan** (a versioned nsURI the snapshot declares *for this model* with no on-disk
  Ecore): the snapshot references a removed version. **Metadata wins** — regenerate. (The prefix is
  derived from an authored nsURI, so referenced packages and a version-free tip are never mistaken
  for orphans.)
- **Structural — migrator** (given a Java source root): a concrete migrator on disk the snapshot does
  not wire (**missing** — the snapshot predates a `new-migrator`), or a wired `migratorClassName` whose
  source is gone (**orphan**). Skipped when the source root does not locate the wired migrator
  package(s), so it never false-positives.
- **Overlay — dangling handler** (an authored content-handler nsURI pattern matching none of the
  snapshot's declared nsURIs): the **overlay is intent, but a dangling reference is an error** — the
  authored fact points at nsURIs the lineage no longer contains.
- **CI posture**: advisory by default; `emf.failOnStale` gates **structural** drift (missing/orphan
  versions *and* migrators), `emf.failOnOverlayDrift` gates **overlay** drift, `emf.requireEvolution`
  still fails when the snapshot is absent for a read-mode project. Locked by
  `EvolutionResourceCheckEngineTest`.

> Net: the snapshot is *authoritative for the authored layer* and a *verified cache of the derived
> layer*. That is the pragmatic reading of "the `.evolution` is the system of record" that does not
> overclaim self-containment (§2.1).

## 7. Considerations / risks

- **Round-trip completeness** — the feasibility gate. Everything the scan produces must serialize and
  reload losslessly via `ResourceEvolutionSource`; audit each `EModelEvolution` feature (option keys,
  content handlers, resource/package descriptors, migrator wiring by nsURI) before granting the file
  any authority.
- **Migrators are still code** — the record references them by nsURI; the classpath still matters at
  runtime. Do not let "system of record" imply the jars are optional.
- **Deterministic serialization** — a file that both generators and humans touch needs stable
  ordering, or diffs are noisy and single-file merge conflicts multiply. The overlay should be small
  precisely to keep merges cheap.
- **Bootstrapping** — brown-field `adopt` mints the initial overlay (baseline declaration already
  lands there; option/handler defaults scaffolded from the current hardcoded values).
- **Backward compatibility** — pure scan-derived (no overlay, no snapshot) stays a supported mode;
  the overlay defaults to the current behavior so existing projects are unaffected until they opt in.

## 8. Phasing

1. **Extract, don't invert** — move `AbstractEvolutionBuilder`'s hardcoded option keys and
   content-handler construction into data the builder *merges*, defaulting to today's values. No
   behavior change; the specs now have a home. Lock with round-trip tests. **(Done.)**
   - *Option keys:* `EvolutionOptionOverlay` / `OptionKeyDefinition` / `DefaultEvolutionOptionOverlay`,
     applied via `AbstractEvolutionBuilder.getOptionOverlay()`; the merged 26-key set is byte-identical
     to the former hardcoded methods (`EvolutionOptionOverlayTest`).
   - *Content handlers:* `ContentHandlerDefinition`, applied via
     `AbstractEvolutionBuilder.getContentHandlerDefinitions()` and merged in `buildContentHandler()`;
     the default is the same single handler derived from the model-specific `getNSURIRegExPattern()`
     (id `""`, XMI), and a builder may now declare several (`EvolutionContentHandlerOverlayTest`).
2. **Overlay authoring** — `adopt` / `add-version` write/refresh the overlay; document the schema.
   **(Done for `adopt`.)** `emodel:adopt` (and the Adopt wizard) generate an editable
   `<Model>EvolutionOverlay implements EvolutionOverlay` in `<basePackage>.builder`, seeded from the
   framework defaults (`DefaultEvolutionOptionOverlay.INSTANCE` for options, no extra content
   handlers). The generated `<Model>EvolutionBuilder` holds it and wires `getOptionOverlay()` +
   `getContentHandlerDefinitions()` to it, so the merged evolution is unchanged until the owner edits
   the overlay. Non-destructive/idempotent (skipped if present unless `-Demf.overwrite`); the generated
   overlay+builder pair is compile-verified against the framework jars (`AdoptionScaffoldTest`).
   *Remaining:* `add-version` refresh (the overlay is a durable, non-per-version artifact, so a new
   version does not need to touch it — refresh is only relevant once the overlay carries per-version
   facts) and a data-file overlay form (this ships the overlay as editable Java).
3. **Two-way `check-evolution`** — add overlay-drift detection and the `failOnOverlayDrift` gate.
   **(Done.)** `EvolutionResourceCheckEngine` now reports structural drift in both directions (missing
   *and* orphan versions) and overlay drift (dangling content handlers), with `CheckEvolutionMojo`
   gating structural drift on `emf.failOnStale` and overlay drift on `emf.failOnOverlayDrift`. See §6;
   validated against the real multi-package `library.evolution` (no false positives from the referenced
   `Person` package or the content handler). Structural drift also covers **migrator-graph** drift: the
   snapshot carries each edge's `migratorClassName`, so — given a Java source root
   (`emf.migratorSourceRoot`) — a concrete migrator on disk the snapshot does not wire is a *missing*
   migrator and a wired migrator whose source is gone is an *orphan*. The comparison self-disables when
   the source root does not locate the wired migrator package(s), so a wrong/default root never
   false-positives (validated against the real corpus + its migrator sources).
4. **(Optional) Full inversion** — only if desired: make the snapshot the read path by default and
   the scan a bootstrap/verification tool, once §7's round-trip audit is green.
