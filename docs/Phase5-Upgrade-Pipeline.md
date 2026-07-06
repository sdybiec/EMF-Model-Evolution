# Phase 5 — Upgrade Pipeline (registry-driven chain walk)

Wires the Phase&nbsp;2 registries and the Phase&nbsp;4 copier engine into a
streaming, multi-version **upgrade pipeline**. Given a serialized model of a
known source content type, the pipeline walks the version lineage one step at a
time until the model reaches a requested target content type, then re-serializes
it — forward-only, linear, and driven entirely by the registries.

## Why registry-driven (not the metamodel `Migrator`)

The attached `EModelEvolutionModelUpgrader` predated Phase&nbsp;2: it walked the
metamodel's `Migrator` containment reference, whose `migrate()` is a Phase&nbsp;1
stub. The framework already has a better source of executable migration code —
the `IMigrator.Registry`, populated from Eclipse extensions (`emodel_migrator`)
or standalone classpath scanning. So the Phase&nbsp;5 upgrader is **registry-driven**:

| Concern | Source |
|---------|--------|
| Version lineage / target `EPackage`s | `EModelEvolution` (`EModelEvolution.Registry`) |
| Executable step migrator | `IMigrator.Registry` |
| "What is the next version?" | `IMigrator.getTargetEModelPackageURI()` |

This works because of the **identity triangle**: the content type *is* the root
package nsURI, so one string keys both registries.

## Pieces (in `emodel`)

| Type | Package | Role |
|------|---------|------|
| `IModelUpgrader` | `…upgrade` | Service contract: `upgradeModel`, `needsUpgrade`, `getNumberOfUpgradesNeeded`, plus result accessors. |
| `EModelEvolutionModelUpgrader` | `…emodel.upgrade` | The pipeline. Loads the source, walks migrators to the target content type, re-serializes. |
| `UpgradingURIConverter` | `…emodel.upgrade` | A `URIConverter` that upgrades bytes **as they are read**, so the parser only ever sees the target version. |
| `UpgradingResourceSet` | `…emodel.upgrade` | Developer entry point: a `ResourceSet` whose loads are transparently upgraded. |
| `SubMonitor` | `…util.progress` | EMF-only progress slice; each step reports proportional progress to the parent monitor. |
| `ResourceLoadException` | `…upgrade` | Carries `Resource.Diagnostic[]` + the version being loaded when a load fails. |

## The chain walk

```mermaid
flowchart TD
    IN["source bytes<br/>+ sourceContentType"] --> LOAD["load into ResourceSet<br/>(source EModel packages<br/>+ content-type factory)"]
    LOAD --> COND{"currentCT == targetCT?"}
    COND -- no --> M["IMigrator.Registry<br/>.getMigrator(currentCT)"]
    M --> NEXT["nextCT = migrator<br/>.getTargetEModelPackageURI()"]
    NEXT --> RES["resolve next EModel<br/>from EModelEvolution"]
    RES --> MIG["migrator.setNextEModel(next)<br/>migrator.migrate(current, SubMonitor)"]
    MIG --> ADV["current = migrated<br/>currentCT = nextCT"]
    ADV --> COND
    COND -- yes --> OUT["serialize current<br/>→ InputStream"]
```

Each `migrate()` call is a `CopierMigrator`: it re-types the instance into the
next version's packages via a `VersionCopier`, so a developer only writes the
*delta* between adjacent versions. The migrated object already lives in a
resource of the next content type, so the final serialization is just a `save`.

### Resolving an `EModel` for a content type

`resolveEModel` prefers the `ResourceDescriptor`-based
`EModelEvolution.findEModel(contentType)`, then falls back to matching a
version's dependent-package `nsURI` (the same string under the identity
triangle). This keeps the pipeline working whether or not an evolution declares
resource descriptors.

### Global content-type factories

`CopierMigrator` re-serializes each step into a fresh `ResourceSetImpl`, which
only sees the **global** `Resource.Factory.Registry` content-type map. The
upgrader therefore registers an `XMIResourceFactoryImpl` for each intermediate /
target content type there **if absent** — the one deliberate touch of a global
registry, and an idempotent one (it never replaces an existing factory, and
never mutates any `EPackage` registry).

## Read-through (transparent) upgrade

`UpgradingResourceSet` installs an `UpgradingURIConverter`. On load it opens the
raw bytes, asks a pluggable `ContentTypeResolver` for the source content type,
and — if that version is older than the target — streams the bytes through the
pipeline so the parser receives the **target** version. Nothing is written back;
a later `save` persists in the target format. This realises the "load old, work
new, save new" contract from the spec.

> **Phase 3 boundary.** *Detecting* the source content type from bytes (matching
> a root nsURI to a registered content type) is Phase&nbsp;3. Phase&nbsp;5 makes
> the strategy pluggable (`ContentTypeResolver`) rather than hard-coding it, so
> the read-through mechanism is complete and testable today and Phase&nbsp;3 just
> supplies the default detector.

## Verified

`PipelineUpgradeTest`:

1. **Three-version chain walk** — builds dynamic packages `1.0.0 → 1.4.0 → 1.5.0`
   (each adds an attribute), registers the evolution in `EModelEvolution.Registry`
   and two `NameMatchingCopierMigrator`s in `IMigrator.Registry`, then upgrades a
   serialized `1.0.0` instance to `1.5.0`. Confirms: `needsUpgrade` and
   `getNumberOfUpgradesNeeded` (== 2) report correctly; the result deserializes
   into the `1.5.0` package; `name` attributes and the non-containment `peer`
   cross-reference survive **both** hops (peer re-targeted to the migrated
   object); features added along the way exist on the result.
2. **Missing migrator** — with only the first hop registered, the upgrade fails
   with a `ModelEvolutionException` that names the content type lacking a
   migrator.

25 emodel tests pass; the 4-module reactor builds green and the `emodel` bundle
now exports `…emodel.upgrade` and `…util.progress`.

## Deferred

- **Phase 3** — byte-level content-type detection to auto-select the source
  version (plugs into `UpgradingURIConverter.ContentTypeResolver`).
- **Phase 6** — honouring `SerializationOption`/`OptionKey` when the pipeline
  saves (load/save options, XMI encoding, namespace URI formatting).
- Progress cancellation is surfaced (`SubMonitor.isCanceled()`), but the copier
  steps do not yet poll it mid-copy.
