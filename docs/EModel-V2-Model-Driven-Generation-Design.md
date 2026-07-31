# EModel Design: A Model-Driven v2 for Project & Configuration Generation

The framework's **runtime** (the five bundles that discover a lineage and walk instances between
versions) is sound. The strain is in the **authoring/generation layer** — the engines that scaffold
projects and edit `plugin.xml`, `MANIFEST.MF`, `build.properties`, and genmodels as a lineage evolves.
That layer has grown organically: each new capability (brownfield adopt, the living/legacy/migration
split, native-PDE vs Maven/Tycho packaging, generated-vs-dynamic frozen versions) was added by
patching the existing imperative engines, and a steady stream of bugs has surfaced during ordinary
evolution steps — almost all of them the *same* structural defect wearing different clothes.

This document names that defect, then lays out options for a v2 whose generation layer is driven by an
explicit data model with defined developer flows, so it can be reliable, testable, and maintainable.

It is a **generation-layer** redesign, not a runtime rewrite. For the runtime and module map see the
[Architecture & Module Map](EModel-Architecture.md); for the split this must model see the
[Living/Legacy Split Design](EModel-Living-Legacy-Split-Design.md); for runtime discovery see the
[Registry Evolution & Discovery Spec](EModel-Registry-Evolution-Discovery-Spec.md); for vocabulary see
the [Glossary](EModel-Glossary.md).

---

## 1. Symptom catalog — the bugs are one bug

Every generation-layer defect we have chased reduces to two failure modes. A representative sample:

| Symptom | Where it lived | Underlying failure mode |
|---|---|---|
| `.evolution` had empty `packageEvolutions` for a brownfield model | `URISegmentMetadataExtractor` offsets vs. the packageId segment | **Re-derivation** (identity computed two ways that disagreed) |
| `plugin.xml` accumulated blank lines / reordered attributes | `EvolutionWiringEngine`, `LegacySplitExtractEngine.writePluginXml` (DOM round-trip) | **Imperative patching** (serialize a mutated DOM in place) |
| A generated tip got a spurious `dynamic_package@3.0.0` (two EModels) | `wireSplitDynamicPackages` retargeting a dynamic package for a generated tip | **Imperative patching** (edits not aware of each other) |
| An older frozen version (`1.0.0`) vanished from the legacy bundle | `wireSplitDynamicPackages` registered only the outgoing version | **No model** (nothing enumerated "every version this bundle ships") |
| Generated-frozen versions registered as `dynamic_package` → "both dynamic and generated" at scan | `registerFrozenCorpusVersions` | **Re-derivation** (generation kind decided differently than the runtime reads it) |
| A whole verification run was meaningless because it used a stale installed jar | test module resolving `emodel-tools-core` from `~/.m2` | **Read/write split** (two builds of the same rules) |

The pattern is unmistakable:

- **Re-derivation.** The same facts — `base / host / segment / version` of an nsURI, the packageId,
  the generated class FQN, whether a version is generated or dynamic — are recomputed independently in
  `NsUri.parse` (in `FreezeAndBumpEngine`), `AdoptionScaffold.nsUriVersionPrefixOf`, `ProjectLayout.corpusHost`,
  `URISegmentMetadataExtractor(0, 5, 6, "http")` (hard-coded segment offsets), and again on the runtime
  read side in `PackageDescriptor`. When two derivations disagree, a version silently disappears or
  doubles.
- **Imperative patching.** `plugin.xml` is mutated in place by ~8 operations across
  `EvolutionWiringEngine` (`wire`, `wireTerminalUri`, `declareDynamicPackage`, `declareGeneratedPackage`,
  `retargetLivingDynamicPackage`, `advanceLivingGeneratedPackage`) and `LegacySplitExtractEngine`, each
  with its own idempotency key (`source-package-uri`, `contentTypeIdentifier`, `<package uri>`) and its
  own serializer (regex replace vs. DOM transform vs. hand-written header). Keeping N independent edits
  mutually consistent is the source of the whitespace, ordering, and double-registration bugs.

A telling admission already in the code: the class comment on `EvolutionWiringEngine` explains it
exists because "the migrator list and the code-side evolution builder drift apart." That drift is the
disease, not a quirk to patch around.

---

## 2. Root cause

> There is no single, authoritative representation of a lineage's state. Facts are derived on demand at
> each call site, and artifacts are produced by mutating files toward an *implicit* end-state rather
> than projecting them from an *explicit* one.

Three consequences follow directly:

1. **No invariant enforcement.** The relationships that must hold across artifacts —
   `generated_package/@class == basePackage + versionedPackageName(root) + prefix + "Package"`, the
   migrator's Java package `==` the migration bundle BSN, the frozen genmodel's `modelDirectory` `==`
   the legacy project — are enforced by scattered string concatenation. Nothing checks them; the
   runtime scan discovers the violation later.
2. **Order sensitivity.** `freeze → split → freeze` is a sequence of in-place mutations. Each step
   assumes the file shape the previous step left. Reordering or re-running is unsafe in general.
3. **Read/write asymmetry.** The write side (scaffolds) *constructs* configuration; the read side
   (`PluginEPackageEvolutionBuilder`, project checks) *re-parses and re-derives* it. They are two
   implementations of one contract and can drift — the scaffold can emit something the scan cannot
   discover, or vice versa.

---

## 3. Design thesis for v2

> **One canonical model of the lineage. Every artifact is a pure projection of it. Operations transform
> the model; a single reconcile step renders all artifacts to match. The runtime reads the same model.**

Concretely, four principles:

1. **Single source of truth** — a serialized *lineage manifest* is the authority; files are derived.
2. **Render, don't patch** — artifacts are produced by pure functions `render(model) → bytes`;
   idempotency is a property of purity, not per-edit bookkeeping.
3. **Desired-state + reconcile** — operations compute a new model; reconcile diffs desired files
   against disk and writes. Dry-run and idempotency come for free.
4. **Invariants as code** — cross-artifact relationships are validators over the model, checked after
   every operation and on demand.

---

## 4. The data model

A single value type per model, serialized alongside the project (e.g. `model/<name>.lineage.json`, or
folded into the existing `.evolution`). It is hand-authorable and reviewable, and it is the input to
both generation and the runtime.

### 4.1 Entities

```
Lineage
├── identity: PackageCoordinateScheme      # how nsURIs are built/parsed for THIS model (once)
│   ├── base            e.g. http://acme.com   (or authority-less http:///org/.../extlibrary.ecore)
│   ├── host            corpus grouping dir (authority, or derived last path segment)
│   ├── segment         packageId segment  e.g. "Widget" | "extlibrary.ecore"
│   ├── modelName                              e.g. "Widget" | "EXTLibrary"
│   ├── basePackage                            e.g. "com.acme.model"
│   └── fileBaseName / fileExtension
├── packaging: PDE | MAVEN | TYCHO
├── topology: SINGLE_PROJECT | LIVING_LEGACY_MIGRATION_SPLIT
├── bundles: [Bundle]
├── versions: [Version]
└── steps: [Step]                          # the migrators

Version
├── number: 1.0.0                          # nsURI is DERIVED, never stored twice
├── kind: GENERATED | DYNAMIC
├── status: LIVING | FROZEN                 # exactly one LIVING (the tip)
├── bundleRef                               # which Bundle owns its schema/code
├── ecorePath / genmodelPath (relative)     # corpus location, DERIVED from status+identity
└── (derived) nsURI, generatedClassFqn, corpusDir, versionedPackageName

Step  (migrator)
├── source → target (Version refs)
├── scenario: ADDITIVE | RENAME | TYPE_RELOCATION | ...
├── copierStyle: TYPE_SAFE | REFLECTIVE
├── bundleRef                               # migration bundle
└── renames: [old → new]

Bundle
├── symbolicName / role: MODEL | LIVING | LEGACY | MIGRATION
├── layout: (from packaging) where plugin.xml, build.properties, ecores, java live
└── (derived) the set of extensions it must declare
```

Everything marked **(derived)** is computed by pure functions from stored fields — it is never a
second stored copy that can drift.

### 4.2 The one identity type

All URI/version reasoning moves into a single immutable `PackageCoordinate` (base, host, segment,
version) with a matching `PackageCoordinateScheme` that knows how to `parse(nsURI)` and `format(...)`
for a given model — including the brownfield case where the segment (`extlibrary.ecore`) differs from
the model name (`EXTLibrary`) and the authority is empty. This retires:

- `NsUri.parse` inside `FreezeAndBumpEngine`,
- `AdoptionScaffold.nsUriVersionPrefixOf`,
- `ProjectLayout.corpusHost`,
- the hard-coded `URISegmentMetadataExtractor(0, 5, 6, "http")` segment offsets on the runtime side.

The runtime `MetadataExtractor` becomes a thin adapter over the *same* scheme, so read and write can no
longer disagree about where the version segment is.

### 4.3 Derivation rules (defined once)

| Derived value | Rule |
|---|---|
| `nsURI(version)` | `scheme.format(base, segment, version.number)` |
| `versionedPackageName` | `identifier(rootName).toLowerCase() + version.compact()` → `widget230` |
| `generatedClassFqn` | `basePackage + "." + ecorePackageName + "." + prefix + "Package"` |
| `corpusDir(version)` | LIVING → `model/`; FROZEN → `model/<host>/<segment>/<version>/` |
| `migratorClassFqn` | `migrationBasePackage + ".migrator." + prefix + "MigratorV" + source.classSuffix()` |
| `evolutionLocation` | `modelName.toLowerCase() + ".evolution"` |

These already exist as one-off helpers scattered across `FreezeAndBumpEngine`, `MigratorScaffold`,
`EvolutionWiringEngine`, and `MigratorSpec`. v2 gathers them onto the model as the *only* place they
live.

---

## 5. Projections — render, don't patch

Each artifact becomes a pure function of the model. No in-place edits; the framework **owns** the file
(or an explicitly delimited managed region of it) and re-renders it wholesale.

| Artifact | Projection | Replaces |
|---|---|---|
| `plugin.xml` (per bundle) | `renderPluginXml(bundle, lineage)` — emits every `generated_package` / `dynamic_package` / `content_parser` / `emodel_migrator` / `emodel_evolution` the bundle owns, in canonical order | all of `EvolutionWiringEngine` + `LegacySplitExtractEngine.writePluginXml` |
| `MANIFEST.MF` | `renderManifest(bundle, lineage)` — BSN, exports, BREE | `ManifestEngine` edit methods |
| `build.properties` | `renderBuildProperties(bundle, packaging)` — `bin.includes`, `jre.compilation.profile` | `BuildPropertiesEngine` edit methods |
| genmodel `modelDirectory` / `modelPluginID` / `complianceLevel` | stamped from the owning bundle | `setGenModelAttribute`, `retargetModelDirectory` |
| `.evolution` | projected from the model (or scan-built and **validated** against it) | today's scan-only assembly |

**Idempotency becomes free.** Re-rendering the same model yields byte-identical output; there is no
`contentTypeIdentifier`-keyed "have I already added this?" logic to get wrong, and no DOM round-trip to
reflow whitespace.

**Ownership boundary.** Files developers also edit (chiefly the genmodel and hand-written Java) use a
*managed region* — marker-delimited — so framework re-renders never clobber hand edits and hand edits
never confuse the framework. Fully-generated files (`plugin.xml`, `build.properties`) are framework-owned.

---

## 6. Operations & the reconcile flow

Authoring operations stop touching files directly. Each is a **pure transformation of the model**:

```
adopt(existing project)      → Lineage (initial)
freeze(lineage)              → lineage'  (tip's status LIVING→FROZEN, new schema captured)
bump(lineage, newVersion)    → lineage'  (new LIVING version, nsURI advanced)
split(lineage)               → lineage'  (topology → LIVING_LEGACY_MIGRATION, bundles re-roled)
newStep(lineage, src, tgt)   → lineage'  (a Step added)
```

Then one **reconcile** step does all I/O:

```
reconcile(lineage, projectRoot):
    desired = { path → render(path, lineage) for every projected artifact }
    actual  = read(projectRoot)
    plan    = diff(desired, actual)          # create / update / delete
    apply(plan)                              # or print, for --dry-run
```

This is the Terraform `plan`/`apply` model. Benefits that directly kill this session's bug classes:

- **Order independence** — the end-state is explicit; steps compose by editing the model, and reconcile
  reaches the same files regardless of sequence.
- **Dry-run** — `plan` shows exactly which files change before anything is written.
- **Deletion is handled** — a version leaving a bundle removes its declarations, because the desired set
  no longer contains them. (The "outgoing version left dangling" and "stale exports" fixes become
  automatic.)
- **A trivial test surface** — assert on the model and on `desired` without running the OSGi/standalone
  runtime at all.

---

## 7. Invariants as first-class validators

Encode the cross-artifact rules as checks over the model, run after every operation and exposed as a
standalone `emodel doctor` (and as an Eclipse builder that raises markers):

- Exactly one `LIVING` version; its nsURI matches the living ecore on disk.
- Every `GENERATED` version's `generatedClassFqn` resolves to a class in its owning bundle.
- Every `Step.source`/`target` names an existing version; steps form a connected chain to the tip.
- A `GENERATED` version is never also declared `DYNAMIC` (the "both" defect, caught at author time).
- Each frozen version's `corpusDir` on disk matches its derived location.
- Migrator class package `==` migration bundle BSN.

Most defects this session were invariant violations found *late* by the runtime scan with an opaque
symptom. As model validators they fail at authoring time with a precise message and a fix hint —
reusing the existing marker/quick-fix machinery in the Eclipse tooling.

---

## 8. Collapsing the combinatorial surface

Two axes multiply today's complexity; v2 factors each behind one seam.

- **Packaging (`PDE` / `MAVEN` / `TYCHO`).** A single `BundleLayout` strategy maps `(bundle, packaging)
  → file locations` (where `plugin.xml`, `build.properties`, ecores, and Java live, and whether
  `plugin.xml` must be listed in `bin.includes`). Renderers ask the layout for a path; no engine ever
  branches on packaging again. This replaces the packaging conditionals now sprinkled through
  `ProjectScaffold`, `TychoScaffold`, `PdeScaffold`, `FreezeAndBumpEngine.ensurePluginXmlShipped`, and
  `LegacySplitExtractEngine`.
- **Runtime (`standalone` / `Eclipse`).** Both consume the *same* extension-set projection. The
  standalone `PluginEPackageEvolutionBuilder` and the Eclipse platform registry stop being two ways to
  interpret `plugin.xml`; they read one model (or one canonically-rendered `plugin.xml`) via the shared
  `PackageCoordinateScheme`.

Per-operation flags that are really *state* — generated-vs-dynamic frozen, preserve-original — become
**model attributes** decided once (`Version.kind`, a topology choice) instead of booleans threaded
through call sites.

---

## 9. Developer flows as explicit transitions

Today a developer sequences mojos/wizards by hand (`adopt`, `freeze-and-bump`, `split`, `new-migrator`)
and an out-of-order step fails silently or corrupts state. v2 models the flows as named transitions
with pre/postconditions over `Version.status` — effectively a small state machine:

```
(no lineage) --adopt--> BASELINE --bump--> EVOLVING --freeze--> ... 
BASELINE|EVOLVING --split--> SPLIT (topology change; bundles re-roled)
```

The tooling can then refuse an illegal transition (e.g. `split` before a baseline exists), and each
flow is independently testable as `model → model`. See
[GOLDEN-PATHS.md](GOLDEN-PATHS.md) for the flows this must cover and
[Developer-Journey-Test-Coverage-Plan.md](Developer-Journey-Test-Coverage-Plan.md) for the journeys.

---

## 10. Test architecture

The model-driven shape enables the tests this codebase currently can't have cheaply:

- **Golden-file tests** on `render(path, model)` from fixed models — fast, deterministic, byte-exact, no
  `java.class.path` manipulation. Most of today's headless scan harnesses collapse into these.
- **Property tests** on `PackageCoordinateScheme.parse ∘ format` round-tripping (green-field and
  brownfield/authority-less), which would have caught the segment-offset bug directly.
- **Model-transformation tests** — `freeze`, `bump`, `split` as `model → model`, asserting on structure,
  no file I/O.
- **One end-to-end journey per flow**, still driven by the model, as the acceptance gate.
- **Fix the module boundary** so the test module builds against the reactor, not the installed jar —
  the stale-jar trap that silently invalidated a full verification run this session.

---

## 11. Migration path — strangler, not big-bang

A rewrite is unnecessary and risky. Introduce the model *behind* the existing engines and hollow them
out incrementally, keeping the current test corpus as the acceptance gate throughout. (Status markers:
✅ done · ◑ partial · ○ not started — see [§14](#14-implementation-status-2026-07-30) for detail.)

1. ✅ **Extract the identity type.** Land `PackageCoordinate` / `PackageCoordinateScheme`; route
   `NsUri.parse`, `nsUriVersionPrefixOf`, `corpusHost`, and the runtime read side through it. Pure refactor,
   no behavior change, immediate consistency win. *(Done. The write side routes through `PackageCoordinate`
   (`NsUri.parse` / `nsUriVersionPrefixOf` / `corpusHost`); the runtime read side reads by the same
   trailing-segment convention via `TrailingSegmentMetadataExtractor` (step 6, §14.17). The two live in
   separate modules on purpose — the runtime is not on the generation layer's JDK-only classpath, and vice
   versa — so they share the **convention**, not the type; `ReadWriteIdentityAgreementTest` (§14.21) pins them
   to agree on version + packageId so the read and write sides can never drift apart.)*
2. ✅ **Introduce the model + renderers, shadowed.** Build the `Lineage` model and `renderPluginXml`. Have
   the existing engines *also* produce the model and assert the renderer's output equals what they
   emit (a differential test). This proves the renderer before it's load-bearing. *(Done:
   `Lineage`, `PluginXmlModel`/`PluginXmlRenderer`, `LineageImporter`, `PluginXmlDiff`/`LineagePlan`,
   all proven bundle-for-bundle against the real `FreezeAndBumpEngine` output.)*
3. ✅ **Flip `plugin.xml` to render-don't-patch.** Delete `EvolutionWiringEngine`'s in-place edits; the
   engines mutate the model and call `renderPluginXml`. Retire the whitespace/idempotency machinery.
   *(Done for the freeze-and-bump path: every `plugin.xml` it touches is now projected from the
   `Lineage`. The `new-migrator`/`reconcile-migrator` goals call `EvolutionWiringEngine.wire`, which is
   itself `PluginXmlRenderer.reconcile`-based and derives the migrator by the same convention the model
   uses — a canonical single-step reconcile, not an in-place patch — so they are already render-don't-patch.
   The one cross-goal drift they could still cause (a later reconcile rewriting a hand-named migrator) is
   closed by the `MigratorStep` class override. See §14.)*
4. ✅ **Flip the remaining artifacts** (`MANIFEST.MF`, `build.properties`, genmodel stamping) the same way.
   *(Done: `build.properties`, `MANIFEST.MF`, and the frozen-genmodel stamps each have a `*Model` +
   `*Renderer`; the engines are thin adapters over the renderer — see §14.4. Every artifact the
   freeze-and-bump / scaffold layer writes is now a projection.)*
5. ✅ **Add reconcile + `plan`/`--dry-run`** once all artifacts render from the model. *(Done. Each artifact
   has a path-retaining plan with `apply()` — `LineagePlan` (`plugin.xml`), `ManifestPlan` (`MANIFEST.MF`),
   `BuildPropertiesPlan` (`build.properties`), plus `SettingsMarkerPlan` (the split's group role markers);
   `ProjectReconcile` composes them into one read-only plan applied as a unit behind `--dry-run`. The
   `emodel:reconcile-plugin-xml` goal drives the plugin.xml slice and the combined `emodel:reconcile` goal
   (and the IDE **Reconcile Project** action) drives the whole project — a single bundle or a split trio. The
   `MANIFEST.MF` / `build.properties` extension rode the `BundleLayout` seam (§8) as planned. See §14.5/§14.21.)*
6. ✅ **Point the runtime at the model** (or the canonically-rendered `plugin.xml`) via the shared scheme;
   remove the read-side re-derivation. *(Done for the plugin.xml scan path: `TrailingSegmentMetadataExtractor`
   reads version/packageId by the same trailing-segment convention the write-side `PackageCoordinate` uses,
   computed per-URI, and `ScanConfiguredEvolutionBuilder` no longer re-derives fixed segment offsets from a
   sample nsURI — see §14.17.)*
7. ✅ **Add validators + `doctor`**, wired to the Eclipse markers. *(Done. `LineageDoctor`'s model-level
   invariants (§14.6) plus the disk-dependent checks — artifact drift, generated-code existence <em>and</em>
   stale `eNS_URI`, corpus integrity — run in `ProjectCheckEngine`; the `emodel:doctor` goal runs them in the
   reactor and the Eclipse builder surfaces every finding as a self-clearing marker with a quick-fix, on the
   living project and its split legacy/migration siblings alike. See §14.6/§14.18/§14.19.)*

Each step is shippable and independently valuable; the framework is never broken between steps.

---

## 12. Options summary & recommendation

The pieces above are separable. Ranked by leverage:

| # | Option | Effort | Payoff | Notes |
|---|---|---|---|---|
| 1 | Canonical lineage model (§4) | High | **Foundational** | Enables 3, 4, 6, 7 |
| 2 | Render-don't-patch projections (§5) | Med | **High** | Kills the largest bug class outright |
| 3 | Desired-state + reconcile (§6) | Med | High | Falls out of 1+2; gives dry-run, deletion, idempotency |
| 4 | Invariants + `doctor` (§7) | Low–Med | High | Moves failures left; reuses marker/quick-fix machinery |
| 5 | `BundleLayout` / one runtime projection (§8) | Med | Med | Removes the packaging/runtime combinatorics |
| 6 | Golden-file + property test architecture (§10) | Low | High | Cheap once 1+2 exist; fixes the stale-jar trap |
| 7 | Flows as explicit transitions (§9) | Low–Med | Med | Guards illegal sequences |

**Recommendation.** Options **1 + 2** are the core and directly answer the two things this codebase is
missing — an underlying data model and pure generation. **3, 4, 6** fall out of them almost for free;
**5 and 7** are high-value follow-ons. Pursue them via the strangler path in §11 so value ships
continuously and the existing acceptance tests stay green throughout.

---

## 13. Open questions / constraints to decide

1. **Manifest home** — a new `*.lineage.json`, or extend the existing `.evolution` (which the runtime
   already loads) so there is one file, not two?
2. **`emodel-tools-core` stays JDK-only** (no EMF/Maven/Eclipse deps) — the model, renderers, and
   scheme must respect that boundary, as the current engines do.
3. **Backward compatibility** — v2 must `adopt` an *already-generated* v1 project by reconstructing the
   model from its existing files (an importer), so existing lineages migrate without a re-scaffold.
4. **Managed-region vs. full-ownership** per file type — decide which artifacts the framework fully
   owns and which carry a delimited managed block (genmodel is the hard case).
5. **Primary surface** — is Maven/CLI or Eclipse the reference driver for the reconcile flow? Both must
   work, but one should be the canonical harness the others delegate to.

---

## 14. Implementation status (2026-07-30)

The strangler migration (§11) has landed **all seven steps** — starting with the freeze-and-bump authoring
path, the engine that surfaced most of §1's bugs. Every managed artifact a freeze-and-bump or scaffold touches
(`plugin.xml`, `MANIFEST.MF`, `build.properties`, the frozen genmodel stamps, and the split's group role
markers) is now a pure projection of one canonical `Lineage` / spec, not the product of in-place patches and a
filesystem walk; the read side shares that identity by convention, pinned to agree (§14.21). The existing test
corpus stayed the acceptance gate throughout — the `emodel-tools-core` suite grew from 368 to 439 tests as each
step landed, green at every step — and each seam was proven *by reproduction* against the real engine's output
before the flip. The subsections below narrate the steps in the order they landed; §14.20/§14.21 record the
final state.

### 14.1 Foundation (§11.1–2, §4–5)

| Piece | Type(s) | Role |
|---|---|---|
| Identity | `PackageCoordinate` | The one `(base, host, segment, version)` value type; `ProjectLayout.corpusHost`, `AdoptionScaffold`, `FreezeAndBumpEngine` delegate to it |
| Canonical model | `Lineage` (versions · steps · topology · identity) | The single source of truth; all nsURIs / class FQNs / corpus locations / `plugin.xml` are **derived** |
| Projection | `PluginXmlModel` + `PluginXmlRenderer` | `render` / `reconcile(existing, model)` — strips only framework-managed extension points, preserves foreign content |
| Read-back | `LineageImporter` | Reconstructs a `Lineage` from a project's `plugin.xml`(s) — the inverse of `pluginXmlModel`; corpus-aware |
| Drift / plan | `PluginXmlDiff`, `LineagePlan` | Set-difference between current and desired; per-bundle plan (the reconcile substrate for §11.5) |

Three prerequisites made a live engine rewrite safe — each a real modeling gap, not a workaround:

- **Identity-from-spec** (`LineageIdentity`) — a bundle's owner supplies the case-sensitive facts a
  living bundle's registrations cannot yield (chiefly `modelName`), so the importer need not fail on
  them.
- **Terminal-only tip** (`Lineage.Kind.NONE`) — a version declared by no package (its EPackage
  discovered by the scan, present only via the `emodel_evolution` terminal) is now a first-class state.
- **Corpus-aware construction** — the legacy corpus tree is the authority for which frozen versions
  exist and each one's kind, so pre-split single-project freezes that no `plugin.xml` declares (the
  "no v1.0.0 descriptor" symptom, §1) are merged into the model.

### 14.2 Freeze-and-bump `plugin.xml`: every bundle is now a projection (§11.3)

| Bundle (topology) | How it is produced now | Replaces |
|---|---|---|
| **MODEL** (single project) | import → `bump(Kind.NONE)` → project `MODEL` → reconcile, in one pass | `wire` + `advanceLivingGeneratedPackage` (two overlapping passes) |
| **LIVING** (split) | import → `bump` → project `LIVING` → reconcile | `wireTerminalUri` + `advanceLivingGeneratedPackage` + living-`dynamic_package` retarget |
| **LEGACY** (split) | corpus-aware import → project `LEGACY` → reconcile | `registerFrozenCorpusVersions` (a filesystem walk + DOM inserts) |
| **MIGRATION** (split) | existing steps + new step → project `MIGRATION` → reconcile | `wire` driven by a locally-built `wiringSpecFor` |
| **versioned corpus** (`bumpVersionedCorpus`) | existing declarations + new version → project a **scan-assembled** `MODEL` → reconcile | `wire` with an ad-hoc `dynamicPackageLocation` and `setBumpTerminalUri(false)` |

The single-project MODEL projection turns on the `Kind.NONE` insight: in a single project the frozen
snapshot travels in the bundle's own corpus and is scan-discovered, so it must **not** be declared (a
declaration would double-register the version — the "spurious `dynamic_package`" defect in §1). The
retired `registerFrozenCorpusVersions` walk is exactly the code the "older frozen version vanished" and
"generated-frozen registered as dynamic" rows of §1's catalog lived in; both are now structural
consequences of the projection rather than hand-maintained edits.

The versioned-corpus path (the tip already living in its own version directory) required the first
slice of the **`BundleLayout` seam** (§8): the `Lineage` gained `resourceDir` (the jar-relative
directory the ecores ship under — `model/` by default, `corpus/` here) and `scanAssembled` (every
version, the tip included, at its versioned location; no `emodel_evolution` terminal, since the runtime
builds its evolution by scanning the corpus). Both default to the previous behavior, so the other four
bundles are unaffected. This is the minimal down payment on §8's full `(bundle, packaging) → locations`
strategy.

### 14.3 Lossless migrator round-trip (drift closed across goals)

`MigratorStep` gained an optional explicit `migratorClass`: null → the class is derived by the naming
convention (`<migBase>.migrator.<Model>MigratorV<src>`); non-null → the step's class verbatim. This
closes a real drift the reconciles could otherwise cause — a project's **hand-named or legacy migrator**
(e.g. one the `new-migrator` goal produced under a custom `-Demf.migratorClassPrefix`) would be
**silently rewritten to the convention** the next time any bundle was reconciled. Now:

- `LineageImporter` captures a genuinely non-convention migrator class as the step's override, and leaves
  a convention-named one derivation-driven (null) so a later re-home (`toSplit`) still re-derives it —
  making `import ∘ project` the identity on the migrators, custom names included.
- The freeze-and-bump MIGRATION / versioned-corpus reconciles carry each existing declaration's class
  through, so a hand-named migrator survives a freeze-bump untouched while the new step is still added by
  convention (tested end-to-end against the real engine).

This is why the `new-migrator` / `reconcile-migrator` goals need no rewrite: `EvolutionWiringEngine.wire`
is already a canonical single-step reconcile (§11.3 note), and the only way it could feed drift into a
later reconcile is now sealed at the model.

### 14.4 The remaining artifacts as projections (§11.4 complete)

`build.properties`, `MANIFEST.MF`, and the frozen-genmodel stamps now have the same model + renderer shape
`plugin.xml` does, and — this is the key point — all three are reconciled **additively**, unlike `plugin.xml`
(whose managed extension points are stripped and re-emitted wholesale). `plugin.xml` is framework-owned;
these three carry legitimate developer content (a bundle's own `bin.includes` entries, its
`Bundle-SymbolicName` / `Import-Package` / activator, an entire hand-authored genmodel), so the renderer
folds the managed content in and preserves the rest. §5's ownership boundary is thus **per-file**, not
all-or-nothing — and the spectrum is now visible end to end: fully-owned (`plugin.xml`) → managed entries in
a developer file (`build.properties`, `MANIFEST.MF`) → a handful of managed attributes on an otherwise
untouched file (genmodel, the §13.4 "hard case").

- `BuildPropertiesModel` — the `source..` / `output..` compile roots, the `bin.includes` entries, and an
  optional `jre.compilation.profile`. `BuildPropertiesRenderer.render` (green-field) + `.reconcile`. The PDE
  scaffold's three `build.properties` producers now call `render`; `BuildPropertiesEngine` is a thin adapter
  over `reconcile`.
- `ManifestModel` — the managed headers: `Require-Bundle`, `Export-Package`, and a
  `Bundle-RequiredExecutionEnvironment` floor. `ManifestRenderer.reconcile` unions the two list headers
  (matched by symbolic/package name, ignoring version ranges + directives, folded as continuation lines) and
  raises the EE floor; `.removeExports` clears stale exports + their sub-packages. `ManifestEngine` is a thin
  adapter — its public `header` / `ensureRequireBundle` / `ensureExportPackage` /
  `ensureMinimumExecutionEnvironment` / `removeExportedPackages` and `Result` are unchanged, so every caller
  (`LegacySplitExtractEngine`, `TychoScaffold`, the Eclipse UI) is unaffected. The two formerly-duplicated
  `ensure*` bodies (identical but for the header name) collapse into one `mergeListHeader`.
- `GenmodelModel` — the stamps a freeze puts on a copied genmodel: the frozen packages' gen-package
  reference renames, and (Option B split) the `modelDirectory`, `modelPluginID`, and `complianceLevel` that
  re-home the copy onto the legacy project. `GenmodelRenderer.reconcile` applies them as targeted textual
  edits; there is deliberately **no** green-field `render` (a genmodel is authored in the EMF editor, never
  framework-generated — the §13.4 "hard case"). The cross-package Ecore-reference relocation stays in the
  freeze engine (shared with the Ecore snapshots), the one genmodel edit that is not genmodel-specific.

All three engines' public APIs are unchanged; byte-equivalence held on the existing engine + scaffold tests
(the manifest test asserts byte-exact idempotency; the split genmodel-retarget tests pin the stamps). New
`BuildPropertiesRendererTest` (7), `ManifestRendererTest` (6), and `GenmodelRendererTest` (4) cover
render/reconcile, additive union, foreign preservation, idempotency, the EE-floor comparison, export
removal, and the genmodel stamps.

### 14.5 The plan/apply reconcile with `--dry-run` (§11.5, plugin.xml)

The first step whose payoff is a developer feature, not an internal refactor. `LineagePlan` already joined
import (read reality) and project (desired) into a per-bundle diff + reconciled `desiredContent`; it now
also retains each bundle's **path** (when built from files) and gains **`apply()`**, the deliberate write
step. The plan is still computed read-only — a plan touches no disk — so:

- **dry-run** = build the plan, print it, write nothing (the default);
- **apply** = call `apply()`, which writes each drifted bundle's reconciled content back. Idempotent (a
  re-plan is clean, a second apply a no-op) and path-safe (a content-string plan has no path and is skipped).

The `emodel:reconcile-plugin-xml` Maven goal drives it: point it at a single project's `plugin.xml` or the
split trio, and it reports the drift — a mis-routed extension, a both-dynamic-and-generated version, a
duplicate, or plain non-canonical formatting — writing nothing unless `-Demf.dryRun=false`. This turns the
plan/diff machinery (§6) into the "show me what a reconcile would change, then fix it" UX, for the artifact
that is fully model-projectable. (This was the first slice — `plugin.xml` only; §14.21 extends the same
plan/apply shape to the manifest, `build.properties`, and the split role markers, composed by `ProjectReconcile`.)

<p>(Building the goal also tripped §10's <b>stale-jar trap</b> directly: the plugin module first compiled
against a pre-v2 `emodel-tools-core` in <code>~/.m2</code> and could not see `LineagePlan`'s new API until
tools-core was re-installed — the exact reason §10 calls for building the reactor, not the installed jar.)

### 14.6 The doctor — model invariants as first-class checks (§11.7)

`LineageDoctor` checks a `Lineage`'s internal invariants purely over the model (no disk) — the §7 validator
that runs after any operation. Where `LineagePlan` catches drift between a bundle's `plugin.xml` and its
canonical projection, the doctor catches inconsistency <em>within</em> the model:

- exactly one `LIVING` version (the tip);
- no version number declared twice;
- every migrator step advances the version (`source < target`) and names declared endpoints;
- every non-tip version has a migrator path forward to the tip — no orphan (no outgoing migrator) or gap
  (a chain that dead-ends short of the tip).

Each finding carries a stable machine code (`no-living`, `duplicate-version`, `non-advancing-step`,
`dangling-step-target`, `orphan-version`, `disconnected-version`) and a precise message. Most of §1's
defects were exactly such violations — found late by the runtime scan with an opaque symptom; the doctor
surfaces them at authoring time. The `emodel:doctor` Maven goal reconstructs the `Lineage` from a project's
`plugin.xml`(s) and runs the checks, failing the build on any `ERROR` (`-Demf.failOnError=false` to report
only). The disk-dependent invariants (living nsURI vs the living Ecore, a generated class resolving <em>and</em>
its `eNS_URI` matching, a frozen version's corpus directory) live in the filesystem-aware `ProjectCheckEngine`,
and the Eclipse-marker wiring now surfaces every finding as a self-clearing marker with a quick-fix — see
§14.18/§14.19 (disk checks + markers, on the living project and its split siblings).

### 14.7 The BundleLayout seam (§8, first slice)

`BundleLayout` is the one place that maps a bundle's **packaging** to its **file locations**. Two shapes:
native PDE (bundle-root `plugin.xml`, `src/` + `model/`, `plugin.xml` listed in `bin.includes`) and
Maven/Tycho (the Maven layout — `src/main/java` + `src/main/resources`, `plugin.xml` shipped via the
resources copy). The packaging conditionals that were scattered as `isPde() ? … : …` across the scaffold now
live here once: `javaDir()`, `modelDir()`, `resourceRoot()`, `pluginXmlPath()` / `pluginXml(moduleRoot)`,
`pluginXmlShippedViaBinIncludes()`, and the packaging-independent jar-relative `jarResourceDir()` (`model/`).

`ProjectScaffold`'s four location helpers, its split "`plugin.xml` → `bin.includes`" shipping decision, and
the source-folder-to-guarantee (`resourceSourceDir()` — `model` for PDE, `src/main/resources` for Maven/Tycho,
formerly duplicated as `pde ? "model" : "src/main/resources"` in both `ProjectScaffold` and
`LegacySplitExtractEngine`) now ask `BundleLayout` instead of branching on packaging themselves — byte-equivalent
(the scaffold + split-layout tests pin the output). `LegacySplitExtractEngine` reaches the layout through those
same helpers, so the split path is routed too.

<p><b>The boundary this drew.</b> Chasing the remaining `spec.isPde()` uses clarified what `BundleLayout` owns
and what it does not: it owns <em>file locations</em>. The branches that survive on `spec.isPde()` /
`spec.isTycho()` are <em>build-system / bundle-identity</em> decisions — which reactor to write (PDE
releng+feature vs a Tycho reactor vs a plain pom), which envelope templates to render, and the BSN / artifactId
naming convention. Those are packaging facts the spec legitimately answers; folding them into a
location-mapping type would misscope it.

<p>The one location-guessing wart — `FreezeAndBumpEngine.ensurePluginXmlShipped` inferring "native PDE" from a
`build.properties` beside the `plugin.xml` — is now closed: `FreezeAndBumpSpec` carries an optional
`packaging`, and when it is set the engine asks `BundleLayout.pluginXmlShippedViaBinIncludes()` outright
(the `emodel:freeze-and-bump` goal exposes it as `-Demf.packaging`). The build.properties-beside-plugin.xml
heuristic remains only as the fallback for a spec with no declared packaging, so old call sites are unchanged
while a packaging-aware caller no longer guesses. With that, every packaging <em>location</em> decision in the
generation layer flows through `BundleLayout`.

### 14.8 The bundle-dependency content model (§8, the content half)

`BundleDependencies` is the counterpart to `BundleLayout`: where the layout owns *where* a bundle's files
live, this owns *what a bundle depends on and exposes* — the `Require-Bundle` the generated code needs and the
`Export-Package` a bundle provides, per role (`model` / `legacy` / `migration` / `runtime`). The framework and
EMF bundle sets that were embedded in the manifest scaffold now live here as the single source, and
`TychoScaffold`'s four per-role manifests render from these `Requirements` (byte-equivalent — the scaffold +
extract tests pin the manifests). With this, both halves of a bundle's *managed set* are modeled: the layout
half (is `plugin.xml` in `bin.includes`, in `BundleLayout`) and the content half (require/export, here).

### 14.9 The MANIFEST reconcile tail (§5/§8, the content-half plan)

`ManifestPlan` is the content-half counterpart to `LineagePlan`: where `LineagePlan` reconciles the
framework-owned `plugin.xml` registrations against a `Lineage` imported from the project, `ManifestPlan`
reconciles the framework-owned manifest headers (`Require-Bundle` / `Export-Package`) against the
`BundleDependencies` projection. It closes the §14.8 bridge gap directly: the two plans are keyed differently on
purpose — a `Lineage` is fully recoverable from `plugin.xml` (versions and steps are declared there), but a
bundle's *dependency* content is spec-level knowledge (`basePackage`, model name, sibling BSNs, generated-ness)
that `plugin.xml` does not carry — so `ManifestPlan` takes the `EModelProjectSpec` directly rather than trying to
reconstruct it. Per role it asks `BundleDependencies` for the `Requirements` (`model` for LIVING/MODEL, `legacy`
for LEGACY, `migration(spec, modelArtifactId, migrationBasePackage)` for MIGRATION) and folds them into the
existing manifest *additively* via `ManifestRenderer.reconcile` — developer-owned headers preserved, the
execution-environment floor untouched (that is raised separately at freeze time). Same shape as `LineagePlan`:
`forSingleProject` / `forSplit` in content and `Path` overloads, read-only plan with per-bundle path retention,
and an explicit `apply()` that writes the reconciled content back (the plan/apply split behind `--dry-run`).
A canonical bundle plans clean and the reconcile is idempotent (`ManifestPlanTest`).

With this, both a project's `plugin.xml`s and its `MANIFEST.MF`s have a spec-driven plan/apply reconcile;
`build.properties` (§14.10) completes the set.

### 14.10 The build.properties reconcile tail (§5/§8, the third plan)

`BuildPropertiesPlan` is the third spec-driven plan, alongside `LineagePlan` (`plugin.xml`) and `ManifestPlan`
(`MANIFEST.MF`). Its managed content is the `bin.includes` a bundle must ship, and that is a *layout* fact, so it
comes from a new `BundleLayout.managedBinIncludes(shipsCorpus)` — the `build.properties` counterpart to
`BundleDependencies`'s manifest content. The packaging split is the crux: a native-PDE bundle has no resources
copy, so its Ecores ship only if `bin.includes` names `model/`; a Maven/Tycho bundle copies the corpus to the
output root and ships it via `.`, so listing `model/` there would package a stray second copy — hence
`managedBinIncludes` adds `model/` only for native PDE. Every lineage bundle (`MODEL`/`LIVING`/`LEGACY`/
`MIGRATION`) carries the corpus, matching the single `PdeScaffold.buildProperties()` / `TychoScaffold.buildProperties()`
the split scaffold writes for all three modules.

The plan folds the managed entries in *additively* via `BuildPropertiesRenderer.reconcile` (developer-added
entries — icons, `about.html`, schemas — preserved) and leaves the `jre.compilation.profile` floor untouched
(raised at freeze time, mirroring the manifest EE floor). Because a `build.properties` is a PDE/Tycho artifact —
a plain-Maven-jar bundle has none — the `Path` factories *skip an absent file* rather than create one, mirroring
`BuildPropertiesEngine`'s no-op-when-absent semantics: whether a bundle even carries a `build.properties` stays a
packaging decision the scaffold already made. Same plan/apply shape as its siblings (`forSingleProject` /
`forSplit` content and `Path` overloads, read-only plan with path retention, explicit `apply()`). A canonical
bundle plans clean, a Tycho bundle never gets `model/`, and the reconcile is idempotent (`BuildPropertiesPlanTest`,
`BundleLayoutTest`).

All three framework-owned artifacts now have a spec-driven, read-only plan with an explicit apply; §14.11 folds
them into one composite.

### 14.11 The combined full-project reconcile (§14, the composite)

`ProjectReconcile` is the one plan over a bundle's three framework-owned artifacts — its `plugin.xml`
(`LineagePlan`), its `MANIFEST.MF` (`ManifestPlan`), and its `build.properties` (`BuildPropertiesPlan`) — computed
from the single *spec-plus-lineage* pair and reported / applied as one unit behind the `--dry-run` flag. The
**module root** is the one input that resolves all three: the `plugin.xml` sits at `BundleLayout.pluginXml`
(packaging-dependent), the manifest at `META-INF/MANIFEST.MF`, the `build.properties` at the module root — so a
caller gives a module root per bundle (`forSingleProject` / `forSplit`) rather than nine separate paths.

Each sub-plan keeps its own semantics — the `plugin.xml` re-emitted wholesale (framework-owned), the manifest and
`build.properties` reconciled additively (developer-owned), an absent `build.properties` skipped — and
`ProjectReconcile` only aggregates their `isClean()` / `changed()` / `apply()` / `render()`. So a drift in any one
artifact makes the whole project non-clean, `changed()` names every drifted file across all three, `apply()` writes
them all (the three files are independent, so order is immaterial), and a re-plan of the reconciled project is
clean — the reconcile is idempotent (`ProjectReconcileTest`). This is the endpoint the three plans were built
toward: a caller (a mojo, the doctor, or a UI reconcile action) points it at a project and gets a single
plan/apply over the full managed surface.

### 14.12 The `emodel:reconcile` mojo front-end (§14, the CLI)

`ReconcileMojo` (goal `reconcile`) is the whole-project front-end over `ProjectReconcile`, superseding the
per-artifact `reconcile-plugin-xml`: rather than three separate reconciles it runs the combined plan from a
single spec-plus-lineage pair and reports / applies all three artifacts together. Because the manifest and
`build.properties` content is spec-level knowledge a `plugin.xml` does not carry, the goal takes the model
coordinates that key `BundleDependencies` / `BundleLayout` — `-Demf.modelName`, `-Demf.basePackage`,
`-Demf.artifactId` (split only), `-Demf.packaging` (default `MAVEN`), `-Demf.generated` (default `true`) — plus
the project layout: `-Demf.moduleRoot` for a single project or `-Demf.livingRoot` / `-Demf.legacyRoot` /
`-Demf.migrationRoot` for a split, the module root being the one input that resolves all three artifact paths.
Like its per-artifact predecessor it defaults to a **dry-run** (prints the grouped plan, writes nothing) and
applies on `-Demf.dryRun=false`; applying is idempotent. The older `reconcile-plugin-xml` remains for a
plugin.xml-only reconcile, but `reconcile` is the recommended whole-project entry point.

With this the v2 model-driven reconcile is reachable from the build: every framework-owned artifact of a project
is a projection of the canonical model, and one command plans or applies the drift across all of them.

### 14.13 The UI reconcile action (§14, the IDE front-end)

`ReconcileProjectHandler` (command **Cambium: Reconcile Project**, in the consolidated Cambium submenu) is the
in-IDE counterpart to the `reconcile` goal — `ProjectReconcile` surfaced as a right-click action on an EModel
project. It embodies the plan/apply split as a **preview**: it computes the plan read-only, shows exactly what
would change (the grouped `render()` — per artifact, the drift), and writes only when the user confirms, so a
reconcile is never a surprise. The apply goes through `EngineProgress.runUndoable`, so Edit &gt; Undo reverts the
whole change as one operation.

Where the mojo takes the model coordinates as `-D` flags, the handler rebuilds the `EModelProjectSpec` from the
project itself: model identity from `.settings`, packaging from the layout (native PDE vs Maven/Tycho), the split
siblings from the recorded legacy/migration project names, and — the one value neither the settings nor the flags
carry cleanly — whether the tip is generated, read straight from the lineage reconstructed out of the {@code
plugin.xml} (`livingVersion().kind()`), so the living manifest exports its generated package only when there is
one. A split reconciles all three sibling bundles together; a single project, its one bundle.

The v2 model-driven reconcile is now reachable from both surfaces — `mvn emodel:reconcile` for the build and
Cambium: Reconcile Project for the IDE — over the same `ProjectReconcile` core.

### 14.14 The drift check + reconcile quick-fix (§7/§14, doctor → reconcile)

The reconcile now has a *diagnosis* to answer, closing the loop from "the tooling flags drift" to "one click
fixes it". A new `ProjectCheckEngine` category `artifact-drift` runs the reconcile <b>read-only</b> on every
build — via `ProjectReconcile.forProjectBundle(projectRoot, settings)`, the convenience that derives the spec the
same way the check and its fix both need — and reports a WARNING when the project's `plugin.xml` / `MANIFEST.MF` /
`build.properties` no longer match the model's canonical form. Because it reconciles from the `plugin.xml` rather
than the corpus, the check runs even for a one-version project (hoisted above the single-version early-out), and
a project with no reconstructable model is simply not checked. The builder re-runs it each build, so the marker
<b>self-clears</b> once the drift is reconciled.

The marker's quick-fix is `ReconcileResolution`, which runs the **Reconcile Project** command against the
project — the very same handler as the menu action, so the fix carries the full dry-run preview + confirm + one
undoable apply rather than writing silently. The new category flows through the existing severity machinery
(`CATEGORIES`-driven preference page + per-project property page), so a team can tune or ignore it like any other
check. This is the doctor→reconcile bridge the previous milestone pointed at: the drift is a finding, and the
finding proposes its own fix.

### 14.15 The doctor disk-invariants (§7, model ↔ disk)

`LineageDoctor` runs the model's <em>internal</em> invariants (one tip, no duplicate version, every step
advances and connects) with no disk access, and its javadoc explicitly leaves the <em>disk-dependent</em> ones
"to the filesystem-aware check engines". `ProjectCheckEngine` is that engine, so the first of those lands here as
the `generated-code` category: a <b>generated</b> tip whose `generated_package` class has no `.java` on disk. It
reconstructs the model from the project's `plugin.xml` (only a `GENERATED` tip has a class to resolve — a dynamic
`.ecore`-only tip is skipped) and, to avoid a false positive on a layout it cannot pin down, looks for the class
under the detected source root <em>and</em> the common conventions (`src`, `src-gen`, `src/main/java`), flagging
only when it resolves under none. This is the standing condition behind an opaque runtime
`ClassNotFoundException` at the registry scan — the "you bumped a generated version but didn't regenerate its
model code" gap — surfaced at authoring time instead. Like the drift check it runs before the single-version
early-out and self-clears once the code is generated; its quick-fix (`GenerateModelCodeResolution`) runs the
**Generate Model Code** command, so a second doctor finding gets its own one-click fix.

The remaining two disk-invariants the doctor names land as the `corpus-integrity` category (also reconstructed
from the `plugin.xml`):

- **a frozen version's corpus exists** — every non-tip version the `plugin.xml` registers has its frozen corpus
  ecore on disk (`ModelDiscovery.findVersionEcore`); a registration with no ecore is a dangling package the
  runtime cannot load (a stale registration, or an un-frozen snapshot);
- **the living nsURI matches its Ecore** — every discovered corpus ecore declares the nsURI its filed version
  implies (`Lineage.nsUri(version)` vs the ecore's introspected nsURI); an ecore whose internal nsURI drifted
  from its version is registered under one uri but resolves under another.

Both are diagnostic — the fix is to re-freeze a specific snapshot or correct an ecore's nsURI, not a single
automatable action — so their quick-fix is the `ExplainResolution` dialog, like the lineage-integrity and
terminal-uri findings. With this the doctor's three named disk-invariants (`generated-code` + the two
`corpus-integrity` checks) all run on the `ProjectCheckEngine` seam, each self-clearing and tunable through the
same severity machinery.

### 14.17 The runtime read-side identity (§11.6, read ↔ write agreement)

The write side decomposes an nsURI through `PackageCoordinate` — the version is the last path segment, the
packageId the one before it, the host the authority (or the base's last segment when authority-less). The runtime
read side used `URISegmentMetadataExtractor`, which reads those from <em>absolute</em> segment offsets fixed at
construction — so an extractor derived from one sample nsURI mis-reads a URI of a different depth, the "identity
computed two ways that disagreed" defect §1 catalogues (a brownfield model's primary package and a nested one sit
at different depths).

`TrailingSegmentMetadataExtractor` closes the gap: it reads the version and packageId by the same trailing-segment
convention `PackageCoordinate` encodes, but computed <em>per-URI</em> (last segment / second-to-last), so one
extractor handles every package regardless of depth. `ScanConfiguredEvolutionBuilder` — the runtime twin of a
generated `<Model>EvolutionBuilder`, and the plugin.xml scan's read path — now uses it and no longer re-derives
fixed offsets from a sample nsURI. With this the read and write sides share one decomposition rule and can no
longer disagree about where the version segment is; the full runtime upgrade corpus (the `test` module journeys,
including the brownfield split scan discovery) stays green.

`AdoptionScaffold` now emits `TrailingSegmentMetadataExtractor` too — the generated `Base<Model>VersionCopier`
and `<Model>EvolutionBuilder` (both the versioned and the version-free-baseline shapes) read by the same
trailing-segment convention, so newly-adopted models share the read scheme end-to-end. That retired the
write-side `AdoptionScaffold.segmentOffsets` derivation (the last place the generation layer computed absolute
read-side offsets from an nsURI's depth); the generated code is verified to compile against the runtime, and the
golden-string tests assert the shared extractor. The fixed-offset `URISegmentMetadataExtractor` remains only for
the legacy directory builders that scan a known, uniform layout — compiled for one fixed depth, not the
re-derivation hazard.

### 14.18 The split-sibling disk checks (§7/§14, per-project reach)

A split's legacy/migration bundles are separate, non-EModel-natured projects, so the incremental Eclipse builder
— which runs on the living/model project — never visited them; their frozen generated code was checked only
through the reactor (`emodel:doctor`). `ProjectCheckEngine.checkSiblingBundle(root, settings)` closes that: the
`generated-code` check now covers <em>every</em> generated version a bundle registers (not just the tip), so a
legacy sibling's frozen generated snapshots are verified against its own source. The `EModelBuilder` runs it on
the resolved legacy/migration siblings each build and reports the findings <em>on the sibling</em>, so its markers
and the Generate-Model-Code quick-fix live where the fix runs (cleared + re-derived each build, self-clearing like
the project's own). A migration bundle ships migrators only — nothing to reconstruct — so it yields no findings.

Reconstructing a legacy-only `plugin.xml` (frozen packages, no living tip or terminal to name the model from)
needs the identity from `.settings`, so `checkGeneratedCode` now imports with a `LineageIdentity` built from the
project settings rather than the anonymous `NONE`. Corpus-integrity is deliberately not re-run per-sibling: the
living project's `check` already reaches the legacy corpus through `LEGACY_MODEL_DIRECTORY`, so a per-sibling pass
would double-report the same nsURI drift.

### 14.19 Stale generated-code nsURI (the freeze-and-bump collision)

A live run surfaced the failure mode the disk checks were reaching for: after a freeze-and-bump advances the
living `.ecore` to a new nsURI (2.0.0), the `plugin.xml` registers the living package at 2.0.0, but the
<em>generated</em> `EXTLibraryPackage.eNS_URI` is stale at 1.0.0 until the model code is regenerated. Left stale,
the living package registers its factory under 1.0.0 and collides with the frozen `extlibrary100` package that
legitimately owns 1.0.0 — the frozen package's static init casts the living factory to its own type and throws an
opaque `ClassCastException` at the runtime registry scan (during Write Evolution). The ecores are correct
throughout; only the generated code lags.

The `generated-code` check now catches it: for every generated version it reads the generated `<Prefix>Package`'s
`eNS_URI` constant and flags a mismatch against the version the model registers it under — the code-side twin of
the `corpus-integrity` "ecore nsURI matches its version" check. It reuses `CAT_GENERATED_CODE`, so the fix is the
existing **Generate Model Code** quick-fix; regenerating stamps the fresh nsURI and clears both the marker and the
runtime collision. The gap it closes: the earlier check verified the class merely <em>existed</em>, so it passed
while the runtime crashed.

Prevention, not just detection: the Freeze-and-Bump wizard already ran EMF codegen on the <em>frozen</em>
genmodel (the copier casts to the frozen types); it now also regenerates the <em>living</em> genmodel when the
bump advanced its nsURI, so the living code can't leave the wizard stale in the first place. Both run under the
wizard's "Generate model code" option (on by default — the IDE equivalent of the codegen a Maven build runs); the
`generated-code` check remains the backstop for a project generated some other way or with the option off. The
Maven `freeze-and-bump` needs no change — a subsequent `mvn` build regenerates the living code through the
codegen phase.

### 14.20 What remains

The v2 strangler path (§11.1–7) is complete, and the doctor's model- and disk-level invariants each surface as a
self-clearing marker with a quick-fix, on the living project and its split siblings alike. No architectural work
is outstanding; further checks (e.g. surfacing corpus-integrity on the legacy sibling without the living-project
double-report) would be incremental additions on the same `ProjectCheckEngine` seam.

### 14.21 The full reconcile family + read↔write agreement pinned (§11.5, §11.1)

Two loose ends from the earlier status closed here.

**Reconcile beyond `plugin.xml` (§11.5).** §14.5 shipped the plan/apply reconcile for the one fully
model-projectable artifact; every other managed artifact now has the same shape. `ManifestPlan` and
`BuildPropertiesPlan` join `LineagePlan` — each retains its per-bundle path and gains `apply()`, computed
read-only — with the additive semantics their artifact needs (the developer-owned manifest and
`build.properties` reconcile a managed region, unlike the wholesale `plugin.xml`). `SettingsMarkerPlan` adds
the split's group role markers (§ living/legacy/migration `.settings`), creating a missing one so a split
generated before markers existed is repaired in place. `ProjectReconcile` composes all four into one read-only
plan reported and applied as a unit behind `--dry-run`; the combined `emodel:reconcile` Maven goal and the IDE
**Reconcile Project** action drive it for a single bundle or a split trio. The `MANIFEST.MF` / `build.properties`
extension rode the `BundleLayout` seam (§8/§14.7) — the managed shipping set and file locations come from there —
exactly as §11.5 anticipated.

**Read↔write identity agreement pinned (§11.1).** §14.17 unified the runtime read side onto the trailing-segment
convention `PackageCoordinate` encodes, but the two implementations live in different modules (the JDK-only
generation layer and the EMF runtime, neither on the other's classpath) and so re-implement the convention
independently — they share the rule, not the type. `ReadWriteIdentityAgreementTest` (in the `test` module, the
one place both types are visible) is the seam that keeps them honest: it feeds representative nsURIs — greenfield
with an authority, and the deep authority-less brownfield `extlibrary.ecore` shape — through both and asserts
`TrailingSegmentMetadataExtractor` and `PackageCoordinate` extract the same version and packageId segment. A
change to either side that drifts from the other now fails the build, so the "identity computed two ways that
disagreed" defect class (§1) cannot reopen.

### 14.22 Reconciling a generated `Resource` with the evolution overlay (serialization options)

A brown-field EMF model may generate a `<Model>ResourceFactoryImpl` / `<Model>ResourceImpl` (the genmodel's
`resource` type = Basic/XML/XMI), where a developer customises load/save behaviour by overriding
`getDefaultLoadOptions()` / `getDefaultSaveOptions()` / `doSave` … The evolution has a second option surface —
the overlay's `loadOptions()` / `saveOptions()`, projected onto each version's `ResourceDescriptor` — so the two
must be reconciled.

**The runtime already layers.** `UpgradingResourceSet` registers the generated factory for its content type
(`getFactoryDescriptor()` resolves the generated `<Model>ResourceFactoryImpl` by class name standalone, from the
registry in Eclipse) and creates the source resource with the terminal version's factory — so a generated
`<Model>ResourceImpl` **is** instantiated and its behavioural overrides run. The `.evolution` options are put in
the ResourceSet's load/save maps, which by EMF's merge rules **override** the Resource's default options while
its non-conflicting defaults fill in the rest. So the effective options are *generated-Resource defaults ⊕
`.evolution` options (latter wins)* — the migration-essential options (e.g. `RECORD_UNKNOWN_FEATURE`, to tolerate
an old instance's dropped features) always win, which is the intended contract.

**The overlay defers what the Resource owns.** The gap was only that the overlay's seed *competed* with the
generated Resource on options the Resource owns (encoding). `GenmodelDiscovery.resourceType()` /
`generatesResourceClasses()` read the genmodel's `resource` type; `AdoptionScaffold.renderEvolutionOverlay(…,
generatesResourceClasses)` uses it: when a Resource is generated the overlay **leaves `saveOptions()` empty**
(the `<Model>ResourceImpl.getDefaultSaveOptions()` is the base, un-clobbered) and seeds only the
migration-specific *load* options the Resource would not set; when none is generated the overlay is the sole
surface and owns the save encoding too. The adopt mojo and wizard pass the flag from the adopted genmodel.

**The doctor catches the leftover overlap.** For projects whose overlay predates this (or was hand-edited to set
a save option), `ProjectCheckEngine` adds an advisory `resource-options` check: when the genmodel generates a
Resource *and* the overlay's `saveOptions()` sets one, it flags that the overlay overrides the generated Resource
during migration — remove it to defer, or keep it to override intentionally. Advisory (`INFO`) because a
deliberate migration-time override is legitimate.

### 14.23 Carrying `@generated NOT` customizations into frozen code (freeze-and-bump)

Freeze-and-bump snapshots the living model at version *v* and regenerates that version's Java into a
version-stamped root package (`library` → `library230`; `FreezeAndBumpEngine.versionedPackageName`). That
regenerated code is **plain `@generated`**: any method the developer hand-edited and marked `@generated NOT` in
the living `<Prefix>Impl` — an overridden operation body, a derived-feature getter, a custom `equals` — is *not*
carried into the frozen twin. A migrator that casts to the frozen generated class and relies on that behaviour
then compiles against a stock implementation and silently loses it. (Freeze deliberately does not touch generated
Java — it rewrites only the frozen Ecore's root package name — so the frozen twin is exactly what codegen emits.)

**Detection, aggregated to tame the volume.** Reporting every missing customization against every frozen version
would be *#customizations × #versions* markers. `FrozenCodeCustomizationEngine` (tools-core, JDK-only) instead
pairs each living root with its version-stamped frozen twin under the generated source, parses the EMF
`@generated NOT` Javadoc convention textually (annotation lines stripped so `@Override` / `@SuppressWarnings`
don't masquerade as the member), and reports the living customizations absent (as `@generated NOT`) from the
frozen class. `ProjectCheckEngine` emits **one advisory `frozen-customization` (`INFO`) finding per frozen root**,
each listing that version's missing members — at most *#versions* markers, only for genuinely customized methods.
Self-clearing: once the frozen twin carries the customization the finding disappears.

**Both co-located and cross-project split.** The pairing works off two source trees, not one: `detect` passes the
same root for living and frozen (the co-located freeze-and-bump-within-the-living-project path — the twins are
siblings), while `detectAcrossProjects` pairs each frozen root under the **legacy** project's generated source
with its living root at the same package location under the **living** project's source. So a split — where the
frozen code was extracted to a separate legacy bundle — is checked too: the builder already visits the split
siblings, and now threads the living project's root into `checkSiblingBundle`, so the legacy sibling's markers
(and their quick-fix) land where the frozen code and the fix live. The living project's own co-located check finds
nothing after a split (the frozen twins moved out), so there is no double-report. The migration sibling (copiers
only, no frozen packages) yields nothing.

This holds for a **preserve-original** split too, not just the standard three-module extract:
`LegacySplitExtractEngine` deletes the version-stamped (legacy) packages from the preserved original after copying
them to the legacy project, so the frozen twins end up only in the legacy bundle either way. Pinned by
`preserveSplitDoesNotDoubleReportMissingFrozenCustomizations` — it runs a real preserve split of a living tip that
carries a `@generated NOT` method, then asserts the living project's co-located check reports nothing while the
cross-project check reports each frozen version exactly once, with no frozen root reported by both.

**The point fix.** The `MigrateCustomizationsResolution` quick-fix re-detects the gaps (fresh state, not the
stale marker), migrates the frozen root the marker names — `FrozenCodeCustomizationEngine.migrate` splices each
missing member into the matching frozen class, kept `@generated NOT`, its living-root package reference rewritten
to the frozen root — and reports how many were copied and how many could not be placed (no matching frozen
class). Idempotent: a member already present as `@generated NOT` is skipped, so re-running never duplicates. It is
split-aware the same way the check is: when the marker sits on a legacy sibling it resolves that project's living
owner (`EModelProjects.livingOwnerOf`), detects across the two projects, writes into the legacy project's frozen
classes, and refreshes that project.

**The durable fix.** Copying is a point fix for one version. For an **operation body**, the root-cause remedy is
the model: move the implementation into that `EOperation`'s genmodel `body` annotation (source
`http://www.eclipse.org/emf/2002/GenModel`). EMF then regenerates the body into *every* version, living and frozen
— a freeze carries it automatically and no per-version copy is ever needed. Two pieces make this actionable:

- **Precise classification (C).** The check reads the living tip `.ecore` and tags each missing member as an
  `EOperation` or not (`eOperationKeys` keys `<EClass>#<op>`; `eclassOf` maps `BookImpl` → `Book`). The marker
  then names the operation members specifically — feature accessors and fields are left out of that clause — and
  carries the signal phrase the resolution generator keys on.
- **The `MoveOperationBodiesResolution` quick-fix (B).** Offered *alongside* the copy fix (never instead of it),
  only when the finding names operations. It re-detects the gap to reach the living root — split-aware via
  `EModelProjects.livingOwnerOf` — then `FrozenCodeCustomizationEngine.moveOperationBodiesToModel` writes each
  operation body into its `EOperation`'s GenModel `body` annotation in the living `.ecore` (a DOM edit) and
  re-marks the living method `@generated`, so the model is the single source of truth. It is deliberately
  **forward-looking and best-effort**: it edits the living model only, reports what it moved and what it skipped
  (a member whose operation is not found, or whose body can't be read), and the result dialog states plainly that
  the already-frozen versions still need a re-freeze (or the copy quick-fix) to carry it into their code. A
  non-operation customization is a no-op — the copy fix remains its route.
