<img src="branding/cambium-wordmark.svg" alt="Cambium" width="300">

# EModel Golden Paths

The paved roads through the EModel framework. Cambium has many primitives (see the
[On-Ramp](EModel-Developer-On-Ramp.md) for the full goal/wizard catalog); this page is the shorter
story: **the two or three journeys almost everyone actually takes, with the branch points already
decided.** Follow one of these and you never have to hold the whole framework in your head.

Everything here works from both front-ends over the [one engine](EModel-Architecture.md): the Maven
goals (prefix `emodel`) and the [Eclipse tooling](EModel-Eclipse-Tooling.md) (`Cambium: …` wizards
and actions). Each step below lists the CLI and the IDE equivalent.

## The one rule

> **However you start — new model or existing one — you converge on the same loop:**
> **`freeze-and-bump` to cut each version, then `generate-runtime` so consumers upgrade on load.**

Green-field *starts* on that loop; brown-field **adopt** *joins* it. Learn the loop once and both
journeys are the same after step 1.

## Pick your path

```mermaid
flowchart TD
    Start(["What are you doing?"]) --> Q1{"Do you have the model,<br/>or just consume it?"}

    Q1 -->|"I author the schema"| Q2{"Does the model<br/>exist already?"}
    Q1 -->|"I only read its instances"| CONS["GF-3 Consume<br/>depend on the bundle,<br/>use the generated facade"]
    Q1 -->|"I have old instance<br/>files to migrate"| BULK["BF-3 Bulk upgrade<br/>emodel:batch-upgrade"]

    Q2 -->|"No, starting fresh"| GF["GF-1 New model<br/>archetype / New EModel Project"]
    Q2 -->|"Yes, an existing<br/>EMF .ecore / .genmodel"| ADOPT["BF-1 Adopt<br/>emodel:adopt"]

    ADOPT --> QSTRAT{"Is the current nsURI<br/>a contract you<br/>must not change?"}
    QSTRAT -->|"No (recommended)"| REV["Strategy B, reversion:<br/>versioned identity +<br/>legacy alias"]
    QSTRAT -->|"Yes"| KEEP["Strategy A, keep:<br/>version-free tip"]

    GF --> LOOP
    REV --> LOOP
    KEEP --> LOOP

    LOOP["GF-2 The evolve loop<br/>emodel:freeze-and-bump<br/>per version"]
    LOOP --> QADD{"Is the change<br/>purely additive?"}
    QADD -->|"Yes"| DONE1["Done: name-matching<br/>copier needs no code"]
    QADD -->|"No"| HOOK["Fill the copier hooks<br/>(rename detection helps)"]

    DONE1 --> RT["emodel:generate-runtime:<br/>the Upgrade facade"]
    HOOK --> RT
    RT --> QBIG{"Many frozen versions?<br/>Move history out of<br/>the living bundle?"}
    QBIG -->|"Yes"| SPLIT["BF-2 Split:<br/>living / legacy / migration<br/>(+ runtime)"]
    QBIG -->|"Not yet"| SHIP["Ship. Consumers use GF-3."]
    SPLIT --> SHIP
```

In the IDE, the **`Cambium: Start Here`** front door enacts this top fork — it routes to the right
wizard with these defaults pre-selected (see the [Eclipse tooling](EModel-Eclipse-Tooling.md)). To
verify it in a running Eclipse, follow the [Start Here Smoke Test](Start-Here-Smoke-Test.md).

## The paths

### GF-1 · Start a new evolvable model *(once per model)*

You get a project that is **already a versioned EModel** — corpus layout, `.settings`, base copier,
and evolution builder — not a bare `.ecore`. It is an OSGi bundle whose `src/main/resources/plugin.xml`
registers its versions, so its runtime finds them; Freeze and Bump keeps that file up to date.

```bash
mvn archetype:generate \
    -DarchetypeGroupId=com.humanfactor.emf -DarchetypeArtifactId=emodel-archetype \
    -DgroupId=com.acme -DartifactId=widget-model -Dpackage=com.acme.widget \
    -DmodelName=Widget -DinitialVersion=1.0.0 \
    -DnsUriBase=http://www.acme.com -Dhost=www.acme.com -DmodelFileBaseName=widget
```

- **IDE:** `Cambium: New EModel Project`.
- Add `-Dexample=true` for the worked two-module reactor (a model + a consumer round-trip) — the
  best way to *see* the whole story before building your own. See the [Tutorial](EModel-Tutorial.md).
- Then you live in **GF-2**.

### GF-2 · Cut the next version *(the workhorse — every schema change)*

One command snapshots the current schema as frozen v*N*, bumps the living nsURI, and scaffolds the
migrator:

```bash
mvn emodel:freeze-and-bump -Demf.newVersion=1.1.0
mvn emodel:status                     # confirm the step is badged OK
```

- After freezing, the goal also re-emits the `<model>.evolution` snapshot the bumped terminal `uri`
  now points at (over the project's runtime classpath) — best-effort, so a standalone run or an
  unbuilt project just logs guidance and skips; disable with `-Demf.writeEvolution=false`. It reflects
  the current build output, so build between the freeze and relying on the snapshot.
- **IDE:** `Cambium: Freeze and Bump`, then the **Cambium Lineage** view.
- **Additive change → you're done** (the name-matching copier copies everything by name).
- **Non-additive change →** fill the copier's hooks; `emodel:new-migrator`/`Cambium: New Migrator`
  can detect renames (EMF Compare) to pre-fill them. `emodel:check-coverage` tells you what's unhandled.
- Repeat per version. This *is* the framework's value; keep it frictionless.

### GF-3 · Consume an evolvable model *(the highest-headcount journey)*

Depend on the model bundle and turn a stock `ResourceSet` into one that upgrades old instances on
load. **The paved default is the generated facade:**

```java
ResourceSet rs = WidgetUpgrade.upgradingResourceSet();   // from emodel:generate-runtime
EObject current = rs.getResource(oldUri, true).getContents().get(0);   // current version
```

Generate the facade once (`emodel:generate-runtime` / `Cambium: Generate Runtime Adapter`) and
regenerate as the lineage grows. The four other consumption styles (raw `UpgradingResourceSet`,
`EModelUpgrades.install`, `installGlobally`, pure registry discovery) are **escape hatches** for more
control or less coupling — see the [SE](EModel-Runtime-Integration-SE-Tutorial.md) /
[Eclipse](EModel-Runtime-Integration-Eclipse-Tutorial.md) runtime tutorials. Pick the facade unless
you have a reason not to.

### BF-1 · Adopt an existing EMF model *(the brown-field on-ramp)*

Point `adopt` at an existing `.ecore`/`.genmodel`. It introspects and *additively* scaffolds the base
copier + evolution builder + settings + nature — the original model is left intact.

```bash
mvn emodel:adopt -Demf.nsUriStrategy=reversion -Demf.baselineVersion=1.0.0
```

- **IDE:** `Cambium: Add EModel Evolution`.
- **The one real decision — Strategy A vs B:**
  - **B (`reversion`, recommended):** rewrite the nsURI to a conventional `…/<segment>/<version>`
    identity and record the old one as a **legacy alias**, so instances already in the wild still
    resolve. Choose this unless the nsURI is a contract you cannot change.
  - **A (`keep`, the default):** the current nsURI is the baseline, version-free tip. Least
    disruptive; the tip just isn't visibly versioned.
- After adopt you are on **GF-2** — same evolve loop as a green-field model. See the brown-field
  [tutorial](EModel-Brownfield-Adoption-Tutorial.md) / [spec](EModel-Brownfield-Adoption-Spec.md).

### BF-2 · Split history out of the living bundle *(structural, after a few versions)*

When frozen versions pile up, separate them from the living tip into a living / legacy / migration
(+ runtime) reactor.

```bash
mvn emodel:split
```

- **IDE:** `Cambium: Split into Living/Legacy/Migration`.
- Only meaningful **once frozen versions exist to move out** — the action gates on this, so don't
  reach for it on a one-version model.
- `-Demf.preserveOriginal=true` keeps the original living bundle untouched. See the
  [split design](EModel-Living-Legacy-Split-Design.md).

### BF-3 · Bulk-upgrade instance files *(data / ops)*

Bring a directory of old instances current in one pass, driven by the generated
`<Model>BatchUpgradeConfigurer`:

```bash
mvn emodel:batch-upgrade -Demf.configurer=com.acme.widget.runtime.WidgetBatchUpgradeConfigurer \
    -Demf.input=./old -Demf.output=./upgraded -Demf.ext=widget
```

- **IDE:** `Cambium: Batch Upgrade`. Per-file failures are isolated into a report.

## The branch points — decide these once

A golden path is defined by what it **pre-decides**. These are the only forks that carry real
cognitive load; here are the defaults to reach for:

| Decision | Default to pave | Deviate when… |
|---|---|---|
| **Packaging** (`-Demf.packaging`) | **Maven** — portable, CI-friendly | Tycho / native-PDE **only** if you ship an Eclipse plugin |
| **Adopt strategy** (`-Demf.nsUriStrategy`) | **B — reversion** | the nsURI is a hard external contract → keep (A) |
| **Split or not** | **not yet** | frozen versions have piled up in the living bundle (BF-2) |
| **Migrator** | **additive → nothing to write** | the diff is non-additive → fill copier hooks |
| **Generated vs dynamic model** (`-Demf.generated`) | **dynamic** (`.ecore`-only, no codegen) | consumers need typed Java against the schema |
| **Consumption style** | **the generated facade** (GF-3) | you need the four advanced hatches |

## When you're off the path

The paths above cover the common journeys; the [On-Ramp](EModel-Developer-On-Ramp.md) catalogs every
goal (diffing, coverage/lineage guards, migration-test generation, lineage docs, `reconcile-migrator`
for re-syncing a hand-edited copier). The Cambium builder flags drift as you go — the
[Eclipse tooling](EModel-Eclipse-Tooling.md) surfaces it as markers with quick-fixes, so straying
off the path shows up as a fixable warning rather than a silent mistake.
