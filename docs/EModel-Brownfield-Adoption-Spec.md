# EModel Brown-Field Adoption — Specification

Status: draft spec (design). How an **existing generated EMF model** — a living model only
(`.ecore`, `.genmodel`, generated code; an Eclipse EMF bundle or a Maven `emf-codegen` project) —
gains the ability to evolve. Companion to the green-field [On-Ramp](EModel-Developer-On-Ramp.md) and
the [Eclipse tooling spec](EModel-Eclipse-Tooling-Spec.md). For the hands-on walkthrough, see the
[brown-field adoption tutorial](EModel-Brownfield-Adoption-Tutorial.md).

## 1. Mental model

Adoption is not scaffolding a new project; it is **reconciling an existing one** with the framework's
conventions. It reduces to one idea:

> **Establish a baseline version for the existing living model. From there, it is the green-field
> live-model flow** (`freeze-and-bump` → snapshot + migrator, `generate-all`, checks).

```mermaid
flowchart LR
  EX["Existing EMF project<br/>(living model only)"] -->|adopt| RD["EModel-ready<br/>(baseline v1 declared)"]
  RD -->|freeze-and-bump| EV["Evolving<br/>(v1 → v2 → …)"]
```

Everything hard concentrates in the baseline decision (§3); the rest is additive and mechanical.

## 2. The gap

| Needed | Existing project has | Adoption supplies |
|---|---|---|
| Baseline version identity (version ↔ nsURI) | version-free / ad-hoc nsURI + persisted data | §3 |
| `Base<Model>VersionCopier`, `<Model>EvolutionOverlay`, `<Model>EvolutionBuilder` | — | generated additively |
| ResourceFactory load/save options + content handlers | not in EMF project metadata | authored `<Model>EvolutionOverlay` (seeded with framework defaults) |
| Runtime facade + registration | plain `ResourceSet` (SE) / `plugin.xml` (OSGi) | generated facade; `EvolutionWiringEngine` for OSGi |
| Tooling config (`modelDirectory`→existing dir, `basePackage`, `nsUriBase`, ext) | flat `model/foo.ecore` + genmodel | `.settings` / pom `<configuration>` pointed at the existing layout |
| Framework runtime deps | EMF only | added to pom / `MANIFEST.MF` |

## 3. Baseline identity — Strategy A (chosen)

The framework's identity is "the nsURI's last segment **is** the version." An existing model's nsURI
is usually version-free, and **persisted instances already carry it** — so re-versioning would break
them. **Strategy A keeps the existing nsURI immutable** and declares its version explicitly:

- The baseline version (e.g. `1.0.0`) is mapped to the **existing nsURI as-is**
  (`http://acme.com/foo`, unchanged). Pre-adoption instances keep loading, untouched.
- Version *ordering* uses the `VersionIdentifier` (already decoupled from the nsURI string), so
  `1.0.0 < 2.0.0` regardless of what the baseline nsURI reads.

This needs three small framework affordances (§7):
1. a baseline **`VersionedEPackageDescriptor` whose nsURI need not embed the version** (the descriptor
   model already separates `versionId` from `nsURI`);
2. an **evolution-backed version extractor** — a content handler that resolves a resource's version by
   looking the nsURI up among the evolution's declared descriptors (rather than parsing a version out
   of the nsURI), so a version-free baseline nsURI resolves correctly;
3. a **`check-lineage` baseline exemption** — the "nsURI ends in its version" rule is skipped for the
   declared baseline; uniqueness and the migrator-graph rules still apply.

> Strategy B (re-version the nsURI + a generated legacy nsURI→v1 bridge) is available for teams that
> want conventional versioned identities and accept a coordinated data migration
> (`emodel:adopt -Demf.nsUriStrategy=reversion`, §9 P5) — but A is the default: *keep your nsURI, keep
> your data.* Under B the same P0 evolution-backed version extractor does the bridging, now keyed by
> the old nsURI instead of the kept one, so both strategies share one mechanism.

## 4. The `adopt` operation

`emodel:adopt` (Maven) and an Eclipse **"Add EModel Evolution"** command (pairs with the EModel
nature). It mostly *composes existing engines*.

```mermaid
flowchart TB
  D["Detect: read .ecore + .genmodel →<br/>nsURI, package, basePackage, ext, referenced ecores"]
  B["Decide baseline: version number + Strategy A;<br/>optional immediate freeze (§5)"]
  G["Generate additively: base copier, evolution overlay, evolution builder,<br/>runtime facade + BatchUpgradeConfigurer, deps, .settings/pom"]
  W["Wire registration: none (SE scan) / plugin.xml (OSGi, EvolutionWiringEngine)"]
  V["Verify: status + check-lineage → clean 1-version baseline, 0 migrators"]
  D --> B --> G --> W --> V
```

Properties: **non-destructive** (never rewrites the existing `.ecore`/generated code), **idempotent**
(re-runnable; skips what exists), **layout-preserving** (configure the tooling to the project; no file
moves). Multi-package models are detected via the reference graph so the first `freeze-and-bump`
knows its `additionalEcores`.

## 5. Optional baseline freeze (chosen)

`adopt` optionally **freezes the baseline immediately** instead of waiting for the first
`freeze-and-bump`:

- Snapshot the current schema into `<host>/<Model>/1.0.0/` (root package renamed `foo100`), copy the
  genmodel — a **freeze-only** step (freeze at the current version, **no bump**, no migrator; there is
  no predecessor).
- Optionally run `generate-all` so the v1 **generated types** exist now (usable as a type-safe source
  for the first migrator, and as a durable v1 record).

Reuses `FreezeAndBumpEngine`'s freeze half. It is idempotent with the first real bump: `freeze-and-bump`
to v2 finds the v1 snapshot already present and skips re-freezing it, then bumps + scaffolds v1→v2.
Default: **off** (leave the first snapshot to the first bump) unless the developer opts in.

## 6. Surfaces

- **Maven**: `emodel:adopt` (interactive or `-Demf.*`), plus `-Demf.freezeBaseline=true`,
  `-Demf.baselineVersion=1.0.0`, `-Demf.nsUriStrategy=keep|reversion`.
- **Eclipse**: right-click project ▸ **Configure ▸ Add EModel Evolution** — a short wizard collecting
  the baseline version, strategy (A default), and the freeze-now toggle; it adds the nature/builder,
  generates the artifacts, and opens the Lineage view.

## 7. Framework changes required — implemented (P0)

Small, additive, and independently useful. All six are in place:
1. **Decoupled-nsURI baseline descriptor** — confirmed: `VersionedEPackageDescriptor` already keeps
   `nsURI` independent of `versionId` (locked by `BaselineDescriptorTest`).
2. **Evolution-backed version extractor** — `EvolutionVersionExtractorContentHandler` maps a
   resource's root nsURI to a version via an explicit `nsURI -> version` map, so a version-free
   baseline nsURI resolves correctly.
3. **`check-lineage` baseline exemption** — `LineageIntegrityEngine.analyze(..., baselineNsUri)` skips
   the nsURI/version-suffix rule for the declared baseline; uniqueness and the graph rules still apply.
4. **Freeze-only mode** — `FreezeAndBumpSpec.freezeOnly` makes `FreezeAndBumpEngine` snapshot the
   current version without bumping/scaffolding/re-pointing (idempotent with a later `freeze-and-bump`).
5. **Baseline declaration in the generated builder** — for a version-free tip, `emodel:adopt` scaffolds
   the `<Model>EvolutionBuilder` to wrap the segment extractor in a `BaselineMetadataExtractor`, so the
   build-side scan declares the tip's version-free nsURI at the collected baseline (default `1.0.0`).
   The tip therefore becomes a real versioned `EModel` in the evolution — every EModel carries a
   version even when its nsURI does not encode one — and the runtime `nsURI -> version` map (#2) is
   populated from it automatically. Locked by `BaselineMetadataExtractorTest` + `AdoptionScaffoldTest`.
6. **Authored overlay for the framework specs** — the `ResourceFactory` load/save options and content
   handlers that project metadata cannot express are held as data in a generated, editable
   `<Model>EvolutionOverlay` (`EvolutionOverlay` / `OptionKeyDefinition` / `ContentHandlerDefinition`),
   which the generated builder consumes (`getOptionOverlay()`; its `contentHandlers()` are appended to
   the nsURI-derived primary handler). Seeded with the framework defaults, so behavior is unchanged
   until edited — phase 1–2 of [the authority design](EModel-Evolution-Authority-Design.md). Locked by
   `EvolutionOptionOverlayTest`, `EvolutionContentHandlerOverlayTest`, `AdoptionScaffoldTest`.

## 8. Considerations / risks
- **Data migration is a decision, not just config** — the A/B choice affects existing instances;
  document it for the team.
- **SE vs OSGi** — two registration targets; the generated facade is environment-aware.
- **Generated baseline** — the current model is generated; the evolution records it as GENERATED
  (auto-detect handles this).
- **VCS/coordination** — under Strategy B the nsURI change is a breaking, coordinated commit; adopt
  warns loudly. Under A, adoption is purely additive.

## 9. Implementation plan

```mermaid
flowchart LR
  P0 --> P1 --> P2 --> P3 --> P4 --> P5
  P0["P0 framework affordances (§7): decoupled descriptor, evolution version extractor, check-lineage exemption, freeze-only"]
  P1["P1 ModelIntrospector: read .ecore/.genmodel → adoption facts"]
  P2["P2 emodel:adopt goal (Strategy A): detect → generate additively → wire → verify"]
  P3["P3 optional baseline freeze + generate-all"]
  P4["P4 Eclipse 'Add EModel Evolution' command + wizard"]
  P5["P5 Strategy B (re-version + generated legacy bridge) + brown-field tutorial — done"]
```

1. **P0 — Framework affordances. ✅ Done.** The four small changes in §7 are implemented and tested
   (baseline descriptor decoupling, evolution-backed version extractor, `check-lineage` exemption,
   freeze-only mode). *Prereq for the rest.*
2. **P1 — Introspection. ✅ Done.** `ModelIntrospector` (tools-core) reads an existing `.ecore` +
   `.genmodel` and returns the adoption facts (nsURI, package, `basePackage`, model name, file base,
   generated flag, host/nsURI-base, root class, referenced ecores). Pure, tested.
3. **P2 — `adopt` goal (Strategy A). ✅ Done.** `emodel:adopt` detects the model (P1), establishes
   the baseline under Strategy A (keep the nsURI), and additively generates the authoring artifacts the
   model lacks — the `Base<Model>VersionCopier`, the authored `<Model>EvolutionOverlay`, **and** the
   scan-derived `<Model>EvolutionBuilder`
   (`AdoptionScaffold`; packageId = the nsURI segment, regex from the version prefix, extractor offsets
   from the nsURI depth, migrator package `<basePackage>.migrator`, scanned project via
   `-Demf.projectName`) — so `freeze-and-bump`/`new-migrator` and the runtime facade work against it; it
   reports the recommended pom `<configuration>` and next steps, and can freeze the baseline
   (`-Demf.freezeBaseline`, when the nsURI is versioned). Non-destructive, idempotent; the generated
   builder is compile-verified against the framework jars.
   *Runtime adapter — done (separate goal).* `emodel:generate-runtime` (`RuntimeAdapterScaffold`)
   generates the runtime facade `<Model>Upgrade` + `<Model>BatchUpgradeConfigurer` into
   `<basePackage>.runtime` — the load-time `UpgradingURIConverter` seam, using the evolution-backed
   version extractor so a version-free baseline nsURI resolves (Strategy A). The rendered code is
   compile-verified against the framework jars and taught in the [SE](EModel-Runtime-Integration-SE-Tutorial.md)
   / [Eclipse](EModel-Runtime-Integration-Eclipse-Tutorial.md) runtime tutorials.
   *Still deferred:* dependency/`plugin.xml` auto-wiring from `adopt`, and version-free baseline freeze
   (needs a settled snapshot identity). The evolution builder is now generated (was deferred).
4. **P3 — Baseline freeze.** `-Demf.freezeBaseline` → freeze-only + optional `generate-all`.
5. **P4 — Eclipse command.** "Add EModel Evolution" over an existing EMF project (nature, generate,
   open view).
6. **P5 — Strategy B. ✅ Done.** `emodel:adopt -Demf.nsUriStrategy=reversion` re-versions the living
   nsURI to the conventional `<nsUri>/<version>` form (`AdoptionScaffold.rewriteEcoreNsUri`, in place,
   idempotent), records the old nsURI as a legacy alias, and warns loudly (regenerate; instances still
   carry the old nsURI). The **legacy bridge** is generated by `emodel:generate-runtime
   -Demf.legacyNsUri=<old>=<version>`: the `<Model>Upgrade` facade declares the alias in
   `LEGACY_NS_URIS` and, at wire time, both feeds it to the version extractor (old instances are
   detected) and aliases it in the package registry (old instances parse into the new package). The
   rendered bridge is compile-verified against the framework jars. The A-vs-B baseline decision is
   taught end to end in the [brown-field adoption tutorial](EModel-Brownfield-Adoption-Tutorial.md).
```
