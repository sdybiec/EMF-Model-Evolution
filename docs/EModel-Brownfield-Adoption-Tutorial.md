# EModel Brown-Field Adoption — Tutorial

You have an **existing generated EMF model** — `foo.ecore`, `foo.genmodel`, generated code, and
probably persisted `.foo` instances in the wild — and you want it to start **evolving** with the
framework. This tutorial walks the whole on-ramp end to end, and it centers on the one decision that
actually matters: **the baseline identity — Strategy A or B.** Everything else is mechanical.

Companion to the design-time [Tutorial](EModel-Tutorial.md) / [On-Ramp](EModel-Developer-On-Ramp.md),
the [runtime tutorials](EModel-Runtime-Integration-SE-Tutorial.md), and the
[brown-field spec](EModel-Brownfield-Adoption-Spec.md) (the design rationale behind everything here).

## 1. The only hard decision: the baseline identity

The framework identifies a version by its nsURI, conventionally `<base>/<Model>/<version>` — the last
segment *is* the version (`http://acme.com/foo/2.1.0`). Your existing model almost certainly has a
**version-free** nsURI (`http://acme.com/foo`), and your persisted instances carry it. That mismatch
is the whole problem, and there are exactly two ways to resolve it:

```mermaid
flowchart TB
  EX["Existing model<br/>nsURI = http://acme.com/foo<br/>(version-free) + persisted data"]
  EX -->|"A: keep"| A["Baseline 1.0.0 IS the version-free nsURI.<br/>Old data loads untouched.<br/>Identity decision deferred."]
  EX -->|"B: reversion"| B["nsURI → http://acme.com/foo/1.0.0<br/>Old data bridged by the runtime facade.<br/>Conventional identity now."]
  A -->|"when you evolve"| L["standard freeze-and-bump loop"]
  B --> L
```

Both are legitimate; they differ in **when** you take on the identity change and **what** it costs.

## 2. Choose A or B

| | **Strategy A — keep** | **Strategy B — reversion** |
|---|---|---|
| nsURI | unchanged (`http://acme.com/foo`) | re-versioned (`http://acme.com/foo/1.0.0`) |
| Existing instances | load untouched | load via the generated legacy bridge |
| Regenerate the model now? | no | **yes** (the nsURI is baked into `<Model>Package.eNS_URI`) |
| Enters `freeze-and-bump` directly? | **no** — a version-free nsURI has no version to parse | **yes** — turnkey standard loop |
| Best when | you're not cutting a new version yet, or you can't touch existing data | you're ready to evolve, or you can bulk-convert data |
| Cost | ~zero now; you re-version later anyway to evolve | one coordinated, breaking commit now |

The sharp technical point behind the "enters `freeze-and-bump`?" row: **`freeze-and-bump` reads the
outgoing version out of the nsURI** (it requires the `<base>/<Segment>/<version>` shape). A version-free
baseline literally has no version segment to read — so the standard evolution loop only becomes turnkey
once the model carries a versioned identity. That is what re-versioning gives you.

**So A and B are not really rivals — they're the same conversion at different times.** A keeps old
data loading *now* and **defers** the identity change; B does it *now* and unlocks the standard loop
immediately. See §7 for the recommendation.

## 3. Preflight (both paths)

Add the framework runtime to your build (alongside the EMF runtime you already have):

```xml
<dependency><groupId>com.humanfactor.emf</groupId><artifactId>emodel</artifactId></dependency>
<dependency><groupId>com.humanfactor.emf</groupId><artifactId>evolutionbuilder</artifactId></dependency>
<dependency><groupId>com.humanfactor.emf</groupId><artifactId>projectmap.standalone</artifactId></dependency>
```

That's the only manual preflight. `adopt` (§4/§5) generates the artifacts a brown-field model
lacks — the `Base<Model>VersionCopier`, the authored `<Model>EvolutionOverlay` (the editable home for
ResourceFactory load/save options and content handlers, seeded with the framework defaults), **and**
the scan-derived `<Model>EvolutionBuilder` (the class that declares the lineage) — so you don't
hand-write any of them. The builder is **fully scan-derived**:
once generated, adding a version needs no edit to it — it discovers every version from the model
directory and every migrator from `<basePackage>.migrator`. It scans the artifact named by
`-Demf.projectName` (default: the current project's artifactId) for the model resources at runtime, so
pass that if your model ships in a differently-named bundle.

## 4. Path A — keep the nsURI

### 4.1 Adopt

```bash
mvn emodel:adopt \
    -Demf.livingEcore=src/main/resources/model/foo.ecore \
    -Demf.livingGenmodel=src/main/resources/model/foo.genmodel
```

`nsUriStrategy=keep` is the default. Adopt detects the model, reports the recommended pom
`<configuration>`, and **additively** generates the artifacts you're missing — the
`BaseFooVersionCopier` (in `<basePackage>.upgrade`) that per-step copiers extend, the
`FooEvolutionOverlay` (in `<basePackage>.builder`) holding the ResourceFactory options/content
handlers as editable data, and the `FooEvolutionBuilder` (same package) that declares the lineage and
consumes the overlay. It never rewrites your `.ecore` or generated code. Nothing else changes: your
model still says `http://acme.com/foo`, and the overlay starts at the framework defaults so nothing
behaves differently until you edit it.

### 4.2 You're done — for now

With one version there is nothing to migrate, so there's nothing to wire: your existing instances
still carry `http://acme.com/foo`, which is still the model's nsURI, so they keep loading through
**plain EMF** exactly as before. You don't need `generate-runtime` or the `FooUpgrade` facade yet —
those earn their keep only once there are two or more versions. Adopt has simply established the
baseline (the declared 1.0.0 identity + the base copier your first migrator will extend) with **zero
disruption**. If you're not cutting a new version yet, stop here.

### 4.3 Evolving from an A baseline means re-versioning

The moment you want a *second* version, you hit the wall the decision table named: `freeze-and-bump`
reads the outgoing version from the nsURI, and a version-free baseline has none to read — and the
generated `FooEvolutionBuilder` discovers only versions whose nsURI matches its versioned prefix
(`http://acme.com/foo/<version>`), which the bare `http://acme.com/foo` baseline doesn't. So cutting
version 2.0.0 requires giving the model a **versioned identity** — which is exactly Strategy B. At
that point you re-version (§5), keeping the version-free schema as the frozen 1.0.0 baseline that old
data bridges to, and the legacy-bridge facade starts doing real work (now there *is* a migration:
version-free 1.0.0 → 2.0.0).

That is the honest shape of A: **adopt now with zero disruption, and take the identity decision when
you actually evolve.** If you already know you're about to add versions, skip straight to Path B.

## 5. Path B — re-version now

### 5.1 Adopt with reversion

```bash
mvn emodel:adopt \
    -Demf.livingEcore=src/main/resources/model/foo.ecore \
    -Demf.livingGenmodel=src/main/resources/model/foo.genmodel \
    -Demf.nsUriStrategy=reversion
```

This rewrites the `.ecore` nsURI in place — `http://acme.com/foo` → `http://acme.com/foo/1.0.0` —
records the old nsURI as a **legacy alias**, generates the base copier, the `FooEvolutionOverlay`, and
the `FooEvolutionBuilder` (now with the versioned prefix), and warns loudly. Its output tells you
exactly what to do next:

```
[WARNING] adopt: RE-VERSIONED the nsURI: http://acme.com/foo  ->  http://acme.com/foo/1.0.0
[WARNING]   This is a breaking identity change. You MUST regenerate the model ...
[INFO] Next:
[INFO]   0. regenerate the model (the re-versioned nsURI changed <Model>Package.eNS_URI);
[INFO]   3. generate the runtime upgrade seam: mvn emodel:generate-runtime -Demf.livingEcore=foo.ecore
             -Demf.legacyNsUri=http://acme.com/foo=1.0.0 ...
```

### 5.2 Regenerate, then generate the bridged runtime seam

The nsURI is baked into `FooPackage.eNS_URI`, so **regenerate the model** (your usual EMF codegen /
`emf-codegen`). Then generate the facade, passing the legacy alias so old instances still load:

```bash
mvn emodel:generate-runtime \
    -Demf.livingEcore=src/main/resources/model/foo.ecore \
    -Demf.legacyNsUri=http://acme.com/foo=1.0.0
```

The generated `FooUpgrade` facade now declares `LEGACY_NS_URIS` and, at wire time, **aliases** the old
nsURI to the 1.0.0 package (old instances parse) and **feeds** it to the version extractor (old
instances are detected and upgraded).

### 5.3 Both old and new data load — through one ResourceSet

```java
ResourceSet rs = FooUpgrade.upgradingResourceSet();
// A pre-reversion instance (root nsURI http://acme.com/foo) — bridged:
Foo legacy  = (Foo) rs.getResource(URI.createFileURI("legacy/old-widget.foo"),  true).getContents().get(0);
// A post-reversion instance (root nsURI http://acme.com/foo/1.0.0) — native:
Foo current = (Foo) rs.getResource(URI.createFileURI("new/widget.foo"), true).getContents().get(0);
```

Once the fleet of old files is gone (or bulk-converted — §6.4), delete the `-Demf.legacyNsUri` alias
and regenerate the facade; the bridge is the only trace of the old identity, and it's opt-in.

## 6. After either path: evolving from the baseline

With a **versioned** baseline (B directly, or A once you've re-versioned), you're on the standard
green-field live-model loop.

### 6.1 Cut a version

```bash
mvn emodel:freeze-and-bump -Demf.newVersion=2.0.0 \
    -Demf.livingEcore=src/main/resources/model/foo.ecore
```

Freezes the current schema as the `1.0.0` snapshot (in `<host>/<Model>/1.0.0/`), bumps the living
model's nsURI to `.../foo/2.0.0`, and scaffolds the `1.0.0 → 2.0.0` copier + migrator. Fill in the
copier's hooks for whatever the schema change requires.

### 6.2 Generate the versioned types

```bash
mvn emodel:generate-all
```

### 6.3 Check the lineage's health

```bash
mvn emodel:status          # per-step copier/migrator/coverage at a glance
mvn emodel:check-lineage   # unique versions + single-terminal, acyclic, reachable migrator graph
```

Under Strategy A, `check-lineage` waives the "nsURI ends in its version" rule for the version-free
baseline (the P0 baseline exemption); under B every version already satisfies it.

### 6.4 Bulk-convert old files (optional)

Rather than carry the legacy bridge forever, rewrite a directory of old instances to the terminal
version in one job:

```bash
mvn emodel:batch-upgrade \
    -Demf.configurer=com.acme.foo.runtime.FooBatchUpgradeConfigurer \
    -Demf.inputDir=data/old -Demf.outputDir=data/upgraded -Demf.ext=foo --strict
```

## 7. Practical recommendations

The decision comes down to **whether you're ready to evolve** and **whether you can touch existing
data**:

- **You want to cut new versions now → Strategy B (reversion).** Re-version at adoption and the entire
  standard loop (`freeze-and-bump`, `generate-all`, `status`, `check-lineage`) works with no special
  cases, while the legacy bridge keeps old files loading. This is the smoothest long-term path.
- **You have no persisted instances in the wild (or can bulk-convert them) → Strategy B.** It's nearly
  free: re-version, `batch-upgrade` the old files once, drop the bridge, and you never carry the
  version-free special case at all.
- **You can't touch existing data and aren't evolving yet → Strategy A (keep).** Adopt keeps the
  nsURI and old data loads immediately with zero disruption. Treat it as a baseline-only state, and
  re-version when you're actually ready to cut version 2.0.0.
- **Large deployed fleet, evolving soon → Strategy A now, B at first evolution.** Adopt with `keep`
  today so nothing breaks, keep serving old data, and take the coordinated reversion commit when you
  cut your first new version — by then old files are migrating through the bridge anyway.

In short: **B is the destination; A is a way to defer arriving there.** If you're already at the point
of adding versions, go straight to B.

## 8. The decision at a glance

```mermaid
flowchart TD
  Q1{"Cutting a new<br/>version now?"}
  Q1 -->|no| A["Strategy A (keep):<br/>adopt, load old data, revisit later"]
  Q1 -->|yes| Q2{"Can you touch /<br/>bulk-convert existing data?"}
  Q2 -->|yes| B1["Strategy B (reversion) +<br/>batch-upgrade, drop the bridge"]
  Q2 -->|no| B2["Strategy B (reversion) +<br/>keep the legacy bridge"]
```
