<img src="branding/cambium-wordmark.svg" alt="Cambium" width="300">

# EModel Developer On-Ramp

Tooling that gets a developer productive with the EModel framework quickly: start a new
model, add a version, and build a migrator — without hand-copying conventions. Everything
here is driven by a UI-agnostic core (`emodel-tools-core`) so the same logic backs the
Maven goals here and the [Eclipse tooling](EModel-Eclipse-Tooling.md) (nature, checks/markers,
wizards, Lineage view) — two front-ends over one engine.

| I want to… | Use | Produces |
|---|---|---|
| Start a brand-new EModel project | archetype `emodel-archetype` | a compilable starter project (first Ecore version, base copier, evolution builder, README) |
| Add a version to an existing model | goal `emodel:add-version` | the versioned `.ecore` (+ `.genmodel` for generated versions) in the corpus layout |
| Build a migrator for a version step | goal `emodel:new-migrator` | the copier + migrator Java pair for that step |
| Re-sync a copier to the evolved schema | goal `emodel:reconcile-migrator` | a delta-shaped copier (all implied hooks + detected renames), created or safely merged into an existing one |
| Evolve a **live** model to a new version | goal `emodel:freeze-and-bump` | freezes the current schema as a snapshot, bumps the living model's nsURI, and scaffolds the migrator — in one command |
| See what changed between two versions | goal `emodel:diff-versions` | a structural delta (added/removed/changed/renamed/moved classifiers & features) and the migration scenario(s) it implies |
| Check a copier addresses its step's changes | goal `emodel:check-coverage` | the delta's changes that the copier doesn't appear to handle (optionally fails the build) |
| Guard that only the terminal copier is type-safe against the living model | goal `emodel:check-copier-targets` | any non-terminal copier still pinned to the version-free living package (fails the build by default) |
| See the whole lineage's health at a glance | goal `emodel:status` | per-step copier/migrator presence, coverage, and unimplemented-hook status for every version step (optionally fails the build) |
| Guard the lineage's structural integrity | goal `emodel:check-lineage` | unique version nsURIs + a single-terminal, acyclic, fully-reachable migrator graph (fails the build on any violation) |
| List the goals / a goal's parameters | goal `emodel:help` | every goal (`mvn emodel:help`) and, with `-Ddetail -Dgoal=<name>`, its parameters |
| Start testing a migration step | goal `emodel:new-migration-test` (IDE: Lineage view ▸ **Generate Migration Tests**, or the `missing-test` marker quick-fix) | a populated source-version fixture + a delta-driven functional test (green: it drives the facade and asserts the migration's invariants, with a per-change checklist to strengthen); `-Demf.withProfiles` also adds performance + memory profile tests |
| Generate lineage documentation | goal `emodel:lineage-doc` | a Mermaid version graph + per-step delta table, generated from the version Ecores |
| Bulk-upgrade a directory of instances | goal `emodel:batch-upgrade` | every instance in a directory migrated to the target version, per-file failures isolated into a report (optionally fails the build) |
| Onboard an existing generated EMF model | goal `emodel:adopt` | establishes a baseline version and generates the missing `Base<Model>VersionCopier`, additively — Strategy A (`keep` the nsURI, default) or B (`-Demf.nsUriStrategy=reversion`, re-version to a conventional identity + legacy bridge); see the [brown-field tutorial](EModel-Brownfield-Adoption-Tutorial.md) / [spec](EModel-Brownfield-Adoption-Spec.md) |
| Generate the runtime upgrade seam | goal `emodel:generate-runtime` | a `<Model>Upgrade` facade + `<Model>BatchUpgradeConfigurer` that turn a stock `ResourceSet` into one that upgrades old instances on load; see the [SE](EModel-Runtime-Integration-SE-Tutorial.md) / [Eclipse](EModel-Runtime-Integration-Eclipse-Tutorial.md) runtime tutorials |

The goals live in `emodel-maven-plugin` (goal prefix `emodel`, `<goalPrefix>emodel</goalPrefix>`).
The scaffolding goals run standalone (`requiresProject=false`) so they work in or out of a project
checkout; `batch-upgrade` requires a project because it runs the app's *own* upgrade pipeline off
the project's runtime classpath (see §6).

**Interactive or scripted.** Omit any required input and, on an interactive build, the
goal prompts for it. Under `-B`/`--batch-mode` (CI, scripts) it instead fails fast naming
the exact `-Demf.*` property to pass — so the same goal is friendly at a terminal and
deterministic in a pipeline.

**Set the project's constants once.** A model's `modelName`, `basePackage`, `nsUriBase`,
and `modelFileBaseName` don't change between goals — only the version numbers do. Bind the
plugin in your `pom.xml` with a `<configuration>` block and Maven feeds those values to
every CLI-invoked goal, so each command carries only what varies (the archetype ships this
block):

```xml
<plugin>
  <groupId>com.humanfactor.emf</groupId>
  <artifactId>emodel-maven-plugin</artifactId>
  <version>...</version>
  <configuration>
    <modelName>Widget</modelName>
    <basePackage>com.acme.model</basePackage>
    <nsUriBase>http://acme.com</nsUriBase>
    <modelFileBaseName>widget</modelFileBaseName>
  </configuration>
</plugin>
```

Then `mvn emodel:add-version -Demf.version=1.1.0` and
`mvn emodel:new-migrator -Demf.sourceVersion=1.0.0 -Demf.targetVersion=1.1.0` are the whole
commands; a `-Demf.<name>=...` on the command line still overrides a configured value. The
examples below spell out every `-Demf.*` for clarity, but in a configured project you omit
the constant ones.

---

## 1. Start a new project (archetype)

```
mvn archetype:generate \
    -DarchetypeGroupId=com.humanfactor.emf \
    -DarchetypeArtifactId=emodel-archetype \
    -DarchetypeVersion=1.0.0-SNAPSHOT \
    -DgroupId=com.acme -DartifactId=widget-model -Dversion=0.1.0-SNAPSHOT \
    -Dpackage=com.acme.widget \
    -DmodelName=Widget -DinitialVersion=1.0.0 \
    -DnsUriBase=http://www.acme.com -Dhost=www.acme.com -DmodelFileBaseName=widget
```

Generates a project laid out as:

```
src/main/resources/model/<host>/<Model>/<initialVersion>/<base>.ecore   first version
src/main/java/.../upgrade/<Model>BaseVersionCopier.java                 name-matching base copier
src/main/java/.../builder/<Model>EvolutionBuilder.java                  version lineage + migrators
README.md                                                              the walkthrough
```

The starter compiles against the framework out of the box (`mvn compile`). Its
`<Model>EvolutionBuilder` wires the single initial version; grow the chain with the two
goals below. Model discovery (how each version's Ecore is found at runtime) is the one
piece you tailor to your packaging — the builder ships the plugin-scanning factory the
reference `ScanningLibraryEvolutionBuilder` uses; see its `getProjectNames()`.

**Archetype properties**

| Property | Default | Meaning |
|---|---|---|
| `modelName` | `MyModel` | the model this project owns |
| `initialVersion` | `1.0.0` | first version, `major.minor.patch` |
| `nsUriBase` | `http://www.example.com` | nsURI is `<nsUriBase>/<modelName>/<version>` |
| `host` | `www.example.com` | first directory under `model/` (host segment of `nsUriBase`) |
| `modelFileBaseName` | `model` | Ecore/genmodel base name → `<base>.ecore` |
| `emodelVersion` | the archetype's own version | framework version to depend on — defaults to the version the archetype was built/released from (stamped at build time), so a starter matches its archetype |

> The archetype is self-tested: `archetype:integration-test` generates sample projects from
> `src/test/resources/projects/` (`basic`, the worked example, built and tested; `split`, the
> living/legacy/migration reactor, validated) and builds them, so a regression in the template or the
> generated starter is caught. CI runs it on every build. This IT is **opt-in** (`-Parchetype-it`, or
> `-Darchetype.test.skip=false`) and is **skipped by default**, because it spawns a nested Maven
> build that needs a real `maven.home` — under an embedded/daemon Maven (m2e, an IDE-launched build,
> or `mvnd`) `maven.home` is the sentinel `EMBEDDED` and the IT fails. Skipping by default keeps the
> reactor (including `-Peclipse-ui install` for the p2 build) portable; run the IT from a real Maven
> CLI: `mvn -Parchetype-it -pl emodel-archetype verify`. Because the generated sample depends on the
> framework SNAPSHOTs, the archetype module builds **last** in the reactor. Each IT's
> `archetype.properties` must state **every** required property of `archetype-metadata.xml`: the IT,
> unlike `archetype:generate`, does not fall back to their defaults.

---

## 2. Add a version (`add-version`)

Scaffolds the model side of a new version — a minimal but valid one-class Ecore in the
corpus layout (`<host>/<Model>/<version>/<base>.ecore`). Add `-Demf.generated=true` (with
`-Demf.basePackage`) to also emit a matching genmodel.

```
mvn com.humanfactor.emf:emodel-maven-plugin:add-version \
    -Demf.modelName=Library -Demf.version=2.4.0 \
    -Demf.modelDirectory=test.model/src/main/resources/model
```

Then edit the Ecore to describe the real schema (and reload/regenerate the genmodel for a
generated version).

**Key parameters** (all `-Demf.*`): `modelName`, `version` (required); `generated`
(default false), `basePackage` (required when `generated`), `modelDirectory` (default
`src/main/resources/model`), `nsUriBase`, `overwrite` (default false). Convention
overrides: `rootClassName`, `packageName`, `nsPrefix`, `modelFileBaseName`.

The generated Ecore carries the conventional `name` (`<model><digits>`, e.g.
`library240`), `nsURI` (`<nsUriBase>/<Model>/<version>`), and `nsPrefix`, and is
create-if-absent (never clobbers hand edits unless `-Demf.overwrite=true`).

---

## 3. Build a migrator (`new-migrator`)

Scaffolds the copier + migrator pair for one version step, named for the **source**
version and following the corpus conventions so a scanning evolution builder discovers
them without further wiring.

```
mvn com.humanfactor.emf:emodel-maven-plugin:new-migrator \
    -Demf.modelName=Library -Demf.sourceVersion=2.3.0 -Demf.targetVersion=2.4.0 \
    -Demf.basePackage=com.humanfactor.emf.emodel.manager.test \
    -Demf.outputDirectory=test/src/test/java
```

Produces:

- `…upgrade/LibraryUpgradeNameMatchingCopierV2_3_0.java` — extends `Base<Model>VersionCopier`;
  implement the hooks your delta needs (`copyAttribute` / `copyContainment` / `finalize`
  / `getTargetEPackage`).
- `…migrator/LibraryMigratorV2_3_0.java` — extends `CopierMigrator`, carries the
  source/target nsURIs, and returns the copier from `createCopier`.

**Key parameters** (all `-Demf.*`): `modelName`, `sourceVersion`, `targetVersion`,
`basePackage` (required); `outputDirectory` (default `src/main/java`), `nsUriBase`,
`overwrite` (default false); `classRenames`, `featureRenames` (declared renames, below);
`pluginXml` (register the migrator — see below). Convention overrides: `copierPackage`,
`migratorPackage`, `copierClassPrefix`, `migratorClassPrefix`, `copierBaseClass`,
`migratorBaseClass`.

#### Register the migrator in the evolution (`-Demf.pluginXml`)

Scaffolding the migrator class is only half of adding a version — the runtime finds it through a
`<migrator>` entry in `plugin.xml` (consumed by the Eclipse registry and the standalone ProjectMap
scan), and the terminal `emodel_evolution` uri must point at the newest version. Maintained by hand,
that list drifts from the code-side evolution builder (the corpus `plugin.xml` is a live example —
its list trails a version behind). Point either `new-migrator` or `reconcile-migrator` at the file
and it does the registration for you:

```
… new-migrator … -Demf.pluginXml=test/src/test/resources/plugin.xml
```

It adds the `<migrator>` element (id / class / source+target nsURIs derived from the same
conventions the scaffold uses) and bumps the `emodel_evolution` uri to the target when it is newer.
The edit is **textual, minimal-diff, and idempotent** (keyed by `source-package-uri`), so re-running
is a no-op and the rest of the file is untouched; the file is created if absent.

In the IDE the same wiring is a checkbox on the **New Migrator** and **Freeze-and-Bump** wizards
("Register the migrator in plugin.xml"). And the project builder now **flags a lagging terminal**: a
`plugin.xml` that registers migrators but whose `emodel_evolution` `uri` is missing or older than the
newest version's nsURI shows up as a `terminal-uri` Problem marker — so the drift is visible before it
bites, whether you author through the goals or the wizards.

**And the code-side builder discovers migrators too.** `AbstractEvolutionBuilder.autoWireScannedMigrators(migratorPackage)`
scans the classpath for `CopierMigrator` subclasses, registers each in the `IMigrator.Registry` by its
own source nsURI, and links it to its target `EModel` — so a migrator joins the chain simply by
existing in the package, with no hand-written `new XMigrator(); setNextEModel(); registry.put()`. The
generated `<Model>EvolutionBuilder` calls it (and the corpus `ScanningLibraryEvolutionBuilder` now
does too, dropping its nine hand-listed migrators). Because the scan is authoritative, it even
repairs a stale `plugin.xml`. What remains yours in `buildEModels()` is only the per-version *node*
metadata a scan can't derive — GENERATED vs DYNAMIC, and any cross-package (dependent) descriptors.

### Pre-stub the hook your change needs (`-Demf.scenario`)

By default the copier stubs `finalize` and lists the hooks you might override. If you know
the *kind* of schema change, name it and the scaffold pre-stubs the one hook that scenario
uses — with the corpus exemplar referenced in the class comment. For a type-safe step
(below) the stub also casts the hook's `EObject` parameters to the generated classes.

| `-Demf.scenario=` | Pre-stubs | Change it fits | Corpus exemplar |
|---|---|---|---|
| `attribute-transform` | `copyAttribute` | split / parse / retype an attribute | V0_5_0, V1_0_0 |
| `enum-literal-remap` | `copyAttribute` | translate a renamed / removed enum literal | — |
| `multiplicity-change` | `copyAttribute` | an attribute went single ↔ many | — |
| `containment-restructure` | `copyContainment` | split / merge / route a containment | V1_1_0 |
| `type-relocation` | `getTargetEPackage` | move a type to a new/relocated package | V2_1_5 |
| `post-copy-fixup` | `finalize` | populate a new ref, assign ids, de-dup | V2_0_0, V2_1_0 |
| `superclass-extraction` | `finalize` | pull common features up into a new supertype | — |
| `feature-move` | `finalize` | pull a feature up / push it down the hierarchy | — |
| *(omitted)* / `unspecified` | `finalize` + a TODO menu | anything / not yet decided | — |

The last four have no corpus exemplar yet. `superclass-extraction` and `feature-move` stub
`finalize` because name-matching already copies inherited/relocated features transparently when
their names are preserved (declare a rename if a moved feature was *also* renamed) — the hook is
only for a residual fixup. `diff-versions` suggests the fitting scenario automatically: an attribute
multiplicity change → `multiplicity-change`, a removed enum literal → `enum-literal-remap`, a
supertype change → `superclass-extraction`, a detected feature move → `feature-move`.

```
mvn com.humanfactor.emf:emodel-maven-plugin:new-migrator \
    -Demf.modelName=Library -Demf.sourceVersion=1.1.0 -Demf.targetVersion=2.0.0 \
    -Demf.basePackage=com.humanfactor.emf.emodel.manager.test \
    -Demf.generatedSource=true -Demf.generatedTarget=true \
    -Demf.generatedBasePackage=com.humanfactor.emf.emodel.manager.test.model \
    -Demf.scenario=containment-restructure -Demf.outputDirectory=test/src/test/java
```

That step generates a `copyContainment` override already casting `object`/`copyEObject` to
`library110.Library`/`library200.Library` — the exact idiom the hand-written corpus
`…CopierV1_1_0` uses — so you fill in the routing, not the boilerplate.

### Declare the step's locality (`-Demf.locality`)

For [out-of-core migration](EModel-Partitioned-Migration.md) of a partitioned model, each migrator declares how far
its step reaches, with `@MigrationLocality`. The scaffold writes the declaration for you when it can tell:

- **L0** when every scenario's copier, as generated, reads and writes only the objects it copies. That covers the
  plain skeleton, `attribute-transform`, `enum-literal-remap`, `multiplicity-change`, `type-relocation`,
  `superclass-extraction` and `feature-deletion`.
- **Nothing** for the scenarios that can reach further: `containment-restructure`, `split-one-to-many`,
  `post-copy-fixup`, `feature-move` and `cross-model-reference-rewrite`. The migrator's Javadoc says what to
  declare, and out-of-core migration refuses the step until you do.

Set it yourself with `-Demf.locality=L0|L1|L2|L3`. Revisit it when you fill in the copier: code that reads
objects in other partitions makes a step L1. The full-DOM upgrade ignores the annotation.

### Declare renames instead of hand-coding them (`-Demf.classRenames` / `-Demf.featureRenames`)

Renaming a feature or class is one of the most common evolution edits, and pure name-matching
silently *drops* the renamed member (it has no by-name match on the target). The base copier now
carries a **declarative rename map**: rather than hand-writing a `mapToDifferentFeature` /
`mapToDifferentEClass` override, you declare the rename and the copier consults it automatically —
between the by-name lookup and the imperative hook.

```
mvn com.humanfactor.emf:emodel-maven-plugin:new-migrator \
    -Demf.modelName=Library -Demf.sourceVersion=2.3.0 -Demf.targetVersion=2.4.0 \
    -Demf.basePackage=com.humanfactor.emf.emodel.manager.test \
    -Demf.classRenames=Patron:Member \
    -Demf.featureRenames=Book/isbn:isbnNumber,Writer/name:fullName \
    -Demf.outputDirectory=test/src/test/java
```

- `-Demf.classRenames` — comma-separated `Old:New` pairs.
- `-Demf.featureRenames` — comma-separated `Class/old:new` entries, where `Class` is the **source**
  (old) class name (combine with a class rename when the class was also renamed).

The generated copier's constructor gets the declarations baked in:

```java
public LibraryUpgradeNameMatchingCopierV2_3_0(EModel targetEModel) {
    super(targetEModel);
    // Declared renames — a name change handled as a declaration, not hand-code.
    declareClassRename("Patron", "Member");
    declareFeatureRename("Book", "isbn", "isbnNumber");
}
```

At migration time the copier copies `Book.isbn`'s value into the target's `isbnNumber` and maps
`Patron` instances to `Member`, instead of dropping them. The `mapToDifferent*` hooks remain for
what a flat map can't express — a split, a computed target, a cross-package move. Renames compose
with a `-Demf.scenario` too: the scenario hook is still stubbed alongside the declarations.

Other tools can ask a copier where a name goes without migrating anything:
`resolveTargetEClass(targetEPackage, sourceEClass)` and `resolveTargetFeature(targetEPackage, sourceFeature)`
apply the same lookup, by name, then the declared renames, then the hooks, and report nothing. A file that names a
model's classes and features can be brought up to a new version with them, step by step, through each migrator's
`createCopier(targetEModel)`.

#### Detect the renames for you (`-Demf.autoRenames`)

You don't have to type the map. `-Demf.autoRenames=true` diffs the source and target Ecores, detects
the renames, prints them for review, and bakes them into the copier:

```
mvn com.humanfactor.emf:emodel-maven-plugin:new-migrator \
    -Demf.modelName=Library -Demf.sourceVersion=2.3.0 -Demf.targetVersion=2.4.0 \
    -Demf.basePackage=com.humanfactor.emf.emodel.manager.test \
    -Demf.modelDirectory=test.model/src/main/resources/model \
    -Demf.autoRenames=true -Demf.matcher=heuristic \
    -Demf.outputDirectory=test/src/test/java
```

`-Demf.matcher` picks the detector (a `RenameDetector` found by `ServiceLoader`):

| `-Demf.matcher=` | Strategy | Catches | Needs |
|---|---|---|---|
| `heuristic` (default) | DOM, exact-signature 1:1 pairing | class rename by identical feature set; feature rename with an unchanged signature | nothing (built-in) |
| `compare` | EMF Compare proximity/similarity matcher | renames the exact rule misses — notably a feature renamed **and** retyped | `emodel-tools-compare` on the plugin classpath (below) |
| `all` | runs both and **unions** the results | everything either finds (deduped; first wins a conflict) | same as `compare` |

`heuristic` and `compare` are **complementary** — each catches renames the other misses — so `all`
is the most thorough: it picks up a class rename by identical feature set (heuristic's strength)
*and* a renamed-and-retyped feature (compare's strength) in one pass. Detected renames compose with
any you passed manually via `-Demf.classRenames`/`-Demf.featureRenames`.

**Enabling the `compare` matcher.** EMF Compare is mirrored from the Eclipse p2 site (not on Maven
Central), so it lives behind the `emf-compare` Maven profile in a separate module. Mirror it once
(see [`emodel-tools-compare/README.md`](../emodel-tools-compare/README.md)), then add that module to
the plugin's `<dependencies>` so the `compare` detector is on the goal's classpath. Without it,
`-Demf.matcher=compare` fails with a message pointing there; `heuristic` always works.

### Type-safe copiers against generated models

When a version's model is generated (compiled Java classes, not a dynamic `.ecore`), a
migrator can be **type-safe** — casting the source/target to their concrete classes and
using typed getters/setters instead of reflective `eGet`/`eSet`. This is easier for
complex restructurings (splitting a containment, de-duplicating). Opt in per side:

```
mvn com.humanfactor.emf:emodel-maven-plugin:new-migrator \
    -Demf.modelName=Library -Demf.sourceVersion=1.1.0 -Demf.targetVersion=2.0.0 \
    -Demf.basePackage=com.humanfactor.emf.emodel.manager.test \
    -Demf.generatedSource=true -Demf.generatedTarget=true \
    -Demf.generatedBasePackage=com.humanfactor.emf.emodel.manager.test.model \
    -Demf.outputDirectory=test/src/test/java
```

The copier then imports the source root class and casts both ends — e.g.
`library110.Library source = (library110.Library) sourceEObject;` and the target by
fully-qualified name (the version-suffixed leaf packages, `library110`/`library200`, let
both versions coexist on one classpath). Additional `-Demf.*` params:
`generatedSource`/`generatedTarget` (default false), `generatedBasePackage` (required
when either is true), and overrides `generatedClassName`, `sourceGeneratedPackage`,
`targetGeneratedPackage`. As a shorthand, `-Demf.copierStyle=typesafe` sets both generated
sides on (and `reflective` forces both off), overriding the two flags when set — the same knob
`freeze-and-bump` takes.

The generated model classes a type-safe copier imports must actually exist. Produce them
from the version's `.genmodel` with the [ModelForge](./EMF-Codegen-Maven-Plugin.md) code generator:

1. **Scaffold the model** with a genmodel: `add-version --generated` (§2 above) writes the
   `.ecore` with a version-suffixed package `name` (`library240` for 2.4.0) and a matching
   `.genmodel` whose `basePackage` you set with `-Demf.basePackage`.
2. **Edit the Ecore** to add the real schema, then reload the genmodel.
3. **Generate the Java** — point the codegen plugin at that genmodel:
   ```xml
   <plugin>
     <groupId>com.humanfactor.modelforge</groupId>
     <artifactId>modelforge-maven-plugin</artifactId>
     <version>1.0.5</version>
     <configuration>
       <genmodel>model/www.humanfactor.com/Library/2.4.0/library.genmodel</genmodel>
       <outputDirectory>${project.basedir}/src/main/java</outputDirectory>
     </configuration>
   </plugin>
   ```
   `mvn generate-sources` then produces `<basePackage>.library240.*` (`Library`,
   `LibraryPackage`, `LibraryFactory`, `impl/`, `util/`). ModelForge is on Maven Central, so
   nothing else is needed; see [EMF-Codegen-Maven-Plugin.md](./EMF-Codegen-Maven-Plugin.md#getting-modelforge).

The leaf package the codegen produces — `<basePackage>.<model><digits>` (e.g.
`com.acme.model.library240`) — is **exactly** what `new-migrator`'s `generatedBasePackage`
derives and imports, so the two goals line up by construction. The classes must also
resolve to their compiled packages at runtime, which the standalone bootstrap and
`GeneratedVersusDynamicResolutionTest` confirm (see Library-Evolution-Test-Cases.md §3).

### Re-sync the copier as the schema evolves (`reconcile-migrator`)

`new-migrator` scaffolds **once** (create-if-absent), and it runs before you've edited the living
Ecore — so at that point there is no delta, and the copier it writes is a blank skeleton. As you
then evolve the schema, nothing flows that delta back into the copier. `reconcile-migrator` closes
that gap: it reads the frozen↔living delta *each time you run it* and keeps the copier in step.

```
mvn com.humanfactor.emf:emodel-maven-plugin:reconcile-migrator \
    -Demf.modelName=Library -Demf.sourceVersion=2.3.0 -Demf.targetVersion=2.4.0 \
    -Demf.basePackage=com.humanfactor.emf.emodel.manager.test \
    -Demf.modelDirectory=test.model/src/main/resources/model \
    -Demf.matcher=all -Demf.outputDirectory=test/src/test/java
```

- **Copier absent** → generated **delta-shaped**: a hook stubbed for *every* scenario the delta
  implies (not one `-Demf.scenario`), with the detected renames (`-Demf.matcher`) declared.
- **Copier present** → a **safe additive merge**: the machine-managed rename block (between
  `// >>> declared renames` markers) is regenerated to the current detection, and a stub is appended
  for any newly-implied hook. **Your hand-written method bodies are never touched** (pass
  `-Demf.overwrite=true` to regenerate from scratch).

So the iterative loop becomes: edit the living Ecore → regenerate its Java → `reconcile-migrator` →
fill in the (now delta-shaped) hooks → `check-coverage` → run the migration. It takes the same inputs
as `new-migrator` plus the Ecore-resolution params of `diff-versions`/`check-coverage`.

---

## 4. See what changed between two versions (`diff-versions`)

Before you write a migrator, ask the model what the step actually changed. Given two
versions' Ecores — by path or by version against the corpus layout — `diff-versions` reports
the structural delta (classifiers and features added, removed, retyped, re-multiplicity'd,
containment- or kind-changed; enum literals added/removed) and the `MigrationScenario`(s) the
changes imply, so you know which `-Demf.scenario` to pass `new-migrator`.

```
mvn com.humanfactor.emf:emodel-maven-plugin:diff-versions \
    -Demf.modelName=Library -Demf.sourceVersion=2.3.0 -Demf.targetVersion=2.4.0 \
    -Demf.modelDirectory=test.model/src/main/resources/model
```

On the corpus's 2.3.0 → 2.4.0 step this prints, correctly, that `Book.pages` retyped
`EInt -> EString`, that `Library.books` became a containment reference while
`borrowedBooks`/`returnedBooks` were removed, and suggests **attribute-transform,
containment-restructure** — the two scenarios that step's hand-written copier actually uses.

It matches classifiers and features by name (JDK-only, no EMF dependency). A **rename/move
pass** (on by default; `-Demf.detectRenames=false` to disable) then pairs unambiguous
remove/add sets into renames (`Author -> Writer`, `sku -> isbn`) and moves (a feature pulled
up/pushed down to another class). It is conservative — a 1:1 match only — so a containment
*merge* (two removed, one added of the same signature) is left as a merge, not mistaken for a
rename. Pass `-Demf.sourceEcore`/`-Demf.targetEcore` to diff two Ecore files directly instead
of resolving by version.

After the delta, `diff-versions` prints a **ready-to-declare rename block** from the
`-Demf.matcher` you choose (`heuristic` / `compare` / `all` — see §3's matcher table), ending
with the exact `new-migrator -Demf.autoRenames=true -Demf.matcher=… ` command to bake those
renames into the copier — so the diff feeds the migrator directly. `-Demf.matcher=all` runs the
built-in heuristic and the EMF Compare proximity matcher and unions them, catching renames
either alone would miss.

### Guard that a copier handles its step (`check-coverage`)

After writing the copier, check it against the delta: `check-coverage` reports the changes
that need hand-written migration but that the copier's source doesn't mention — "you added
`isbn` but the copier never sets it". It's a textual heuristic, so an *unaddressed* result is
a real gap and *addressed* means "probably handled — verify". `-Demf.failOnGap=true` turns a
gap into a build failure (a CI guard for a step).

```
mvn com.humanfactor.emf:emodel-maven-plugin:check-coverage \
    -Demf.modelName=Library -Demf.sourceVersion=2.3.0 -Demf.targetVersion=2.4.0 \
    -Demf.basePackage=com.humanfactor.emf.emodel.manager.test \
    -Demf.modelDirectory=test.model/src/main/resources/model -Demf.outputDirectory=test/src/test/java
```

It locates the copier by convention from `basePackage`/`sourceVersion`/`outputDirectory`, or
takes it directly with `-Demf.copierSource`. On the corpus 2.3.0 → 2.4.0 step it reports the
hand-written `V2_3_0` copier addresses all four change points; against a do-nothing copier it
flags `Book.pages`, `Library.books` (×2), and the containment change as unaddressed.

### Check at run time that every value was carried across (`ValueCarryPolicy`)

`check-coverage` reads the copier's source; since 2.0 a run can also check what the copy *did*. With a
`ValueCarryPolicy` set, each copier step is checked after it runs: every feature that held a value in the source
must have a counterpart in the copy that holds one (any value: a step may transform it), and a many-valued one as
many values. Containments and references count their elements, so a child or a link the copy left out is caught
too. `WARN` logs each loss; `STRICT` fails the step, naming them; `OFF`, the default, does not check.

```java
upgrader.setValueCarryPolicy(ValueCarryPolicy.STRICT); // or PartitionedMigrationDriver.Options.valueCarry
```

A step that deals with a feature's values itself, carrying them into other features or dropping them on purpose,
says so in its copier's constructor, and the check leaves that feature alone:

```java
declareHandled("Writer", "name");     // split into firstName and lastName by copyAttribute
declareHandled("Library", "version"); // removed in this version; the namespace holds it now
```

A declared rename (`declareFeatureRename`) needs nothing more. `VersionCopier.checkValuesCarried()` returns the
losses themselves (`ValueLoss`: the object, the feature, what it held and what is left), for a test to assert on.

### Property-test the steps on random instances

The acceptance harness runs every step of its lineages on many random instances of the step's source version
(`StepPropertyTest`, with `RandomInstances`, which builds a valid random instance of any metamodel from a seed),
with `ValueCarryPolicy.STRICT`. Each step must not fail, must carry every value across or declare it handled,
must keep every copied object's ID, and must give the same result on the same input twice. A failure names the
step and the seed; `-Dproperty.seed=N` reruns it, and `-Dproperty.runs=N` sets how many instances each step gets
(25 by default). On the Library corpus it found a writer without a name failing the 1.0.0 step, and three
attributes 1.0.0 drops without saying so; both are fixed. The same two classes work for a lineage of your own.

### Test the migration (`new-migration-test`)

`check-coverage` confirms a copier *mentions* each change; only a test proves it *migrates*
correctly. This goal gives a step a running start instead of a blank page. It generates a
**populated source-version fixture** (from the source Ecore, via `SampleInstanceEngine`) and a
**functional round-trip test** that drives the upgrade through your generated `<Model>Upgrade`
facade, asserts the invariants that hold for *any* correct migration (the root upgraded, the
result validates, no reference dangles), and appends a **delta-derived checklist** — one line per
change from the schema diff — for the value-specific assertions only you can write. Unlike a blank
stub it is green from the start (the structural checks are real); you strengthen it per change.

```
mvn com.humanfactor.emf:emodel-maven-plugin:new-migration-test \
    -Demf.modelName=Widget -Demf.sourceVersion=1.0.0 -Demf.targetVersion=2.0.0 \
    -Demf.basePackage=com.acme.model [-Demf.withProfiles=true]
```

The fixture lands under `src/test/resources/fixtures/` and the test under `<basePackage>.upgrade`.
Add `-Demf.withProfiles=true` to also scaffold a **performance** profile (upgrade cost vs model
size, over sized fixtures) and a **memory** profile (repeated upgrades must not accumulate —
`ResourceSetLeakWatch` + `HeapUsage`), both driven through the same facade and runnable as-is; see
[Migration Performance](EModel-Migration-Performance.md) / [Memory](EModel-Migration-Memory.md). The
tests target the runtime adapter, so run `emodel:generate-runtime` first. The corpus's
`ModelVersionUpgradeTest` is the worked reference.

### Generate the lineage doc (`lineage-doc`)

`lineage-doc` writes the whole version lineage — a Mermaid graph plus a per-step table of what
each step changed and its scenario(s) — straight from the version Ecores, so the doc can't
drift from the models. It discovers the versions under the corpus layout, orders them, and
diffs consecutive pairs:

```
mvn com.humanfactor.emf:emodel-maven-plugin:lineage-doc \
    -Demf.modelName=Library -Demf.modelDirectory=test.model/src/main/resources/model \
    -Demf.outputFile=docs/Library-Lineage.generated.md
```

**Bind it to the build so it never drifts.** With an `outputFile` set, `lineage-doc` is safe to
run on every build — it's a no-op until there are two versions, and it rewrites the file only
when the content actually changes. The archetype ships this binding (on `process-resources`), so a
generated project's `docs/<Model>-Lineage.generated.md` regenerates automatically:

```xml
<execution>
  <id>lineage-doc</id>
  <phase>process-resources</phase>
  <goals><goal>lineage-doc</goal></goals>
  <configuration><outputFile>docs/MyModel-Lineage.generated.md</outputFile></configuration>
</execution>
```

### Whole-lineage health at a glance (`status`)

`status` is the "what's the state of my evolution?" command: it discovers every version and,
for each consecutive step, reports in one dashboard whether the copier/migrator pair exists,
whether the copier addresses that step's delta (the same heuristic as `check-coverage`), and
whether the copier still carries unimplemented `TODO` hooks — so you don't run `diff` and
`check-coverage` a pair at a time.

```
mvn com.humanfactor.emf:emodel-maven-plugin:status \
    -Demf.modelName=Library -Demf.basePackage=com.humanfactor.emf.emodel.manager.test \
    -Demf.modelDirectory=test.model/src/main/resources/model -Demf.outputDirectory=test/src/test/java
```

Each step reads as `OK`, `STUB` (copier present, hooks still to fill in), `GAP` (a change the
copier doesn't address), or `MISSING` (no migrator yet); it closes with a summary count. In a
configured project it's just `mvn emodel:status`. Add `-Demf.failOnIssues=true` to make a
missing migrator or a coverage gap fail the build — a single CI gate over the whole lineage. It
assumes the versioned-directory layout (what `add-version` produces); a live-model project's
version-free terminal isn't in a version directory, so run it against the frozen snapshots.

### Guard the lineage's structural integrity (`check-lineage`)

Where `status` reports migration *completeness*, `check-lineage` guards structural *integrity* —
the same invariants the corpus's `LibraryLineageInvariantsTest` asserts at runtime, from the files
so any project can gate on them: every version carries a unique nsURI that ends in the version it
declares; every migrator joins two distinct present versions and increases (source `<` target);
and the step graph has exactly one terminal, no cycles, and every version reaches it.

```
mvn com.humanfactor.emf:emodel-maven-plugin:check-lineage \
    -Demf.modelName=Library -Demf.basePackage=com.humanfactor.emf.emodel.manager.test \
    -Demf.modelDirectory=test.model/src/main/resources/model -Demf.outputDirectory=test/src/test/java
```

Each violation prints with a category (`duplicate-nsuri`, `multiple-terminals`, `non-increasing-step`,
`orphan-migrator`, `unreachable-terminal`, …); the build fails on any unless `-Demf.failOnViolations=false`.
Like `status` it reads the versioned-directory layout.

### Guard migration performance (`check-schema-shape`)

Lints a version's Ecore for **performance-risky shapes** — feature maps (mixed content, XSD
`group`/wildcard), which make large-instance migration O(n²) (see
[Migration Performance](EModel-Migration-Performance.md)). Advisory by default; gate CI with
`-Demf.failOnFinding=true`.

```
mvn com.humanfactor.emf:emodel-maven-plugin:check-schema-shape \
    -Demf.modelName=Library -Demf.targetVersion=2.4.0 [-Demf.sourceVersion=2.3.0] \
    -Demf.modelDirectory=test.model/src/main/resources/model
```

Pass a `sourceVersion` and it reports only the shapes the new version *adds*. It flags only
feature-map shapes (not every unbounded container), to stay signal rather than noise.

## 5. Evolve a live model in one step (`freeze-and-bump`)

There are two shapes for adding a version, and they place the "current" model differently:

- **Snapshot-ahead** — leave the living model where it is and add the new version as
  another frozen versioned package. This is what the Library **test corpus** does (its
  `test.model.library` stays at 2.3.0 while 2.4.0 is a new frozen `library240`). Convenient
  for a fixed corpus; unusual for a shipping app, where "current" should be the newest.
- **Freeze-and-bump** — the live-application shape: the newest schema is the *living
  model* your code compiles against — always the current version, kept at a version-free
  path (its version lives in its `nsURI`, not its path or package name) — and each older
  version is preserved as a frozen, version-suffixed snapshot a migrator can still read.

Done by hand, freeze-and-bump has three order-sensitive steps, and two are easy to get
wrong: you must **freeze the old schema before you edit it** (freeze afterward and the
snapshot silently captures the *new* shape), and you must **bump the living nsURI** (forget
it and two schemas claim one nsURI — version identity is the nsURI, so this collides at
runtime). The goal does all three atomically-in-intent:

```
mvn com.humanfactor.emf:emodel-maven-plugin:freeze-and-bump \
    -Demf.modelName=Widget -Demf.newVersion=2.0.0 \
    -Demf.basePackage=com.acme.model \
    -Demf.livingEcore=src/main/resources/model/widget.ecore \
    -Demf.livingGenmodel=src/main/resources/model/widget.genmodel \
    -Demf.scenario=attribute-transform
```

**What the framework does**, given only the living `.ecore` (it reads the outgoing version,
nsURI base, and living package name from it):

1. **Freeze** — reads the living Ecore into memory *first*, then writes a snapshot under the
   corpus layout `<host>/<Model>/<oldVersion>/`, renaming **only** the root package to the
   version-suffixed `<model><digits>` (e.g. `widget100`) so it coexists with the living
   package on one classpath. The snapshot's nsURI stays the *outgoing* version; the living
   `.genmodel` is copied beside it. Because the snapshot is taken from the pre-bump content,
   it can never capture a half-edited new schema.
2. **Bump** — rewrites the living Ecore's root nsURI in place to the new version (a targeted
   edit, so the diff is just the nsURI). The living package name is left version-free (unsuffixed).
3. **Scaffold the migrator** — a type-safe copier/migrator pair from the frozen snapshot
   (`<basePackage>.<model><digits>`, source) to the living package (`<basePackage>.<name>`,
   target), carrying the old→new nsURIs, honouring `-Demf.scenario` exactly like
   `new-migrator`.
4. **Re-point the previous terminal copier** — the copier scaffolded on the *last* bump was
   type-safe against the living package, which this bump just advanced; since that step still
   produces the outgoing version, its target is rewritten from the living package to the
   freshly-frozen snapshot (`<basePackage>.<model><digits>`) so it stays type-safe against a
   name that no longer moves. This keeps the invariant *only the terminal copier targets the
   living package; every earlier one targets its snapshot*, and it's a no-op when there is no
   earlier step, when that copier is already reflective, or under `-Demf.repointPrevious=false`.

**Multi-package models.** A model that spans several packages — a primary
`library.ecore` plus a dependent `person.ecore`, one shared genmodel — is handled with
`-Demf.additionalEcores=person.ecore` (comma-separated for more). Each dependent is frozen
at *its own* current version into its own `<host>/<Package>/<version>/` snapshot and is
**not** bumped (only the primary version moves). Every cross-Ecore reference is retargeted
to the frozen dirs: the primary's own references into a dependent (e.g. `Library.patrons :
person.ecore#//Person`) and the shared genmodel's `genPackage` references both become
`../../<Package>/<version>/…` — since all snapshots sit at `<host>/<Package>/<version>/`,
the relative hop is always `../../`. The frozen genmodel then codegens *all* the snapshot
packages (`library230` + `person111`) as one. A dependent that itself changes gets its own
`freeze-and-bump` run.

**What's left to you** (the creative work the tool can't do): edit the living `.ecore` to
the real new-version schema and regenerate it; run codegen on the frozen snapshot's genmodel
to produce its Java — [`generate-all`](./EMF-Codegen-Maven-Plugin.md#generating-the-whole-lineage-at-once-generate-all)
codegens the living package and every frozen snapshot in one command; and implement the
copier's migration hooks. Then [`check-lineage`](#guard-the-lineages-structural-integrity-check-lineage)
backs the result against exactly the structural slips this goal was built to prevent.

**Key parameters** (all `-Demf.*`): `modelName`, `newVersion`, `basePackage`, `livingEcore`
(required); `livingGenmodel`, `additionalEcores` (dependent-package Ecores, comma-separated),
`modelDirectory` (default `src/main/resources/model`), `outputDirectory` (default
`src/main/java`), `scenario`, `overwrite` (default false), `repointPrevious` (default true —
re-point the previous terminal copier to the just-frozen snapshot; §5 step 4), `copierStyle`
(`typesafe` default | `reflective` — a reflective copier is never pinned to a package name, so it
needs no re-point on later bumps; choose it for steps you'll hand-maintain across a long lineage).

### Guard the type-safe-copier invariant (`check-copier-targets`)

`freeze-and-bump`'s step-4 re-point keeps *tool-scaffolded* copiers correct, but a hand-authored
or hand-edited copier — or one left stale under `-Demf.repointPrevious=false` — can still end up
type-safe against the version-free living package while producing an *earlier* version. That's a
latent `ClassCastException`: the living package has moved past the version that step produces.
`check-copier-targets` makes it a build failure instead. It reads the terminal version and living
package name from the living `.ecore`, walks the migrator package, and flags any copier whose
migrator targets a non-terminal version yet still references the living package (it should target
that version's frozen snapshot).

```
mvn com.humanfactor.emf:emodel-maven-plugin:check-copier-targets \
    -Demf.basePackage=com.acme.model \
    -Demf.livingEcore=src/main/resources/model/widget.ecore
```

`-Demf.failOnStale=false` reports without failing. Wire it into CI as the standing safety net for
the invariant *only the terminal copier is type-safe against the living package; every earlier one
targets its frozen snapshot*.

## 6. Bulk-upgrade real instances (`batch-upgrade`)

The scaffolding goals above are authoring tools. `batch-upgrade` is an *operating* tool: it runs
your model's own upgrade pipeline over a directory of real instance files, migrating each to the
target version and isolating per-file failures into a report rather than aborting the run.

```
mvn com.humanfactor.emf:emodel-maven-plugin:batch-upgrade \
    -Demf.configurer=com.acme.AcmeBatchUpgradeConfigurer \
    -Demf.input=./instances-old -Demf.output=./instances-new \
    [-Demf.ext=library] [-Demf.strict=true] [-Demf.failOnError=true]
```

Unlike the scaffolding goals, this one drives *runtime* code — the same `UpgradingURIConverter`
pipeline your app uses interactively — which is wired to your evolution, packages, resource
factories, and version content-handlers. That bootstrap is application-specific, so you supply it
once as a **`BatchUpgradeConfigurer`**: a class with a public no-arg constructor that builds the
converter and names the target content type. The goal loads it (and the framework's `BatchUpgradeCli`)
off the **project's runtime classpath** in an isolated classloader, so the plugin needs no
compile-time tie to your model or a particular EMF version. There is also a plain CLI —
`java com.humanfactor.emf.upgrade.BatchUpgradeCli --configurer … --input … --output … [--strict]` —
for use outside a build.

`--strict`/`-Demf.strict` validates each migrated model (EMF `Diagnostician`) and isolates an
invalid one as a per-file failure; `-Demf.failOnError` (default `true`) fails the build if any file
failed. Files already at the target version pass through unchanged. See
[Phase-Corpus-Harness.md](./Phase-Corpus-Harness.md) for the pipeline and the corpus's
`LibraryBatchUpgradeConfigurer` reference implementation.

## How it fits together

The full "add a version to the corpus" recipe is documented step-by-step in
[Library-Evolution-Test-Cases.md §4](./Library-Evolution-Test-Cases.md#4-how-to-add-a-new-version-extend-the-tests).
Steps 1-2 (the Ecore/genmodel) are `add-version`; steps 4-5 (the copier/migrator) are
`new-migrator`. The remaining steps — real instance data, wiring the new EModel into your
evolution builder's `buildEModels()`, and the doc/guard updates — are decisions the tools
leave to you, and the reference `ScanningLibraryEvolutionBuilder` shows exactly how.

## Design note

`emodel-tools-core` is plain Java with no Maven or Eclipse dependency: `Version`,
`MigrationScenario`, `MigratorSpec`/`MigratorScaffold`, `VersionSpec`/`VersionScaffold`,
`FreezeAndBumpSpec`/`FreezeAndBumpEngine` (which composes the scaffolds and does the Ecore
freeze/bump with JDK DOM), `SchemaDelta`/`SchemaDiffEngine` (the version diff with rename/move
detection, DOM-based), `MigrationCoverageEngine` (delta-vs-copier coverage), and
`LineageDocEngine` (generated lineage docs). The Maven mojos (`NewMigratorMojo`,
`AddVersionMojo`, `FreezeAndBumpMojo`, `DiffVersionsMojo`, `CheckCoverageMojo`, `LineageDocMojo`)
are thin adapters over it, mirroring the `GenerationEngine`/`GenerateMojo` split in the codegen
plugin — so the same engines can back an Eclipse "New EModel Version" wizard with no logic
duplicated.

`BatchUpgradeMojo` is the exception: it drives *runtime* code, not `emodel-tools-core`, so instead
of a compile-time dependency it loads `BatchUpgradeCli` off the project's runtime classpath and
invokes it reflectively. The runtime seam itself (`BatchUpgradeConfigurer`, `BatchUpgradeCli`,
`BatchUpgrader`) lives in the `emodel` module, and the mojo, the standalone CLI, and a future
Eclipse action are all thin fronts over that one seam.
