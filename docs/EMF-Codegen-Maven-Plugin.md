# EMF code generation with ModelForge

Cambium generates EMF code with **[ModelForge](https://github.com/sdybiec/ModelForge)**
(`com.humanfactor.modelforge:modelforge-maven-plugin`). It runs the EMF code generator from a
`.genmodel` during a **plain Maven build** — no Eclipse/Tycho/p2 runtime — using JMerge so
`@generated NOT` hand edits survive regeneration. ModelForge was this reactor's
`emf-codegen-maven-plugin` module until it moved to its own repository, so that projects that are
not Cambium can share and version it on their own.

> **Reference:** ModelForge's [README](https://github.com/sdybiec/ModelForge#readme) is the
> canonical documentation — goals, the full parameter table, class-loader isolation, the staleness
> check, dynamic templates, and usage. This page covers only how *Cambium* uses it.

## Getting ModelForge

ModelForge is published to its repository's **GitHub Packages** registry,
`https://maven.pkg.github.com/sdybiec/ModelForge`, which needs a token even to read. Add a server to
`~/.m2/settings.xml` with a GitHub token that has the `read:packages` scope:

```xml
<server>
  <id>github-modelforge</id>
  <username>YOUR_GITHUB_LOGIN</username>
  <password>${env.GITHUB_TOKEN}</password>
</server>
```

Its `<id>` matches the `<pluginRepository>` that `emodel`'s `generate-model` profile declares. That
profile is the only place in the build that uses ModelForge, so the **default build needs no token**:
it resolves from Maven Central alone.

Coming from `emf-codegen-maven-plugin`? It is a change of coordinates: `com.humanfactor.emf` →
`com.humanfactor.modelforge`, `emf-codegen-maven-plugin` → `modelforge-maven-plugin`, and the goal
prefix `emf-codegen:` → `modelforge:`. Goals, parameters and the `emf.*` properties are unchanged.

## How this project uses it

`emodel`'s `generate-model` profile is wired through ModelForge (the version is the
`modelforge.version` property in `emodel/pom.xml`). Because the project **adopts** generated code into
`src/main/java` (so `@generated NOT` customisations live under version control) rather than compiling
from the output directory, it sets `addCompileSourceRoot=false` and generates into
`${emf.gen.outputDir}`:

```bash
mvn -Pgenerate-model generate-sources   # from the emodel module
```

Verified: regenerates the 45 model classes from `emodel.genmodel`; a second run
reports "up to date" and skips.

Two follow-ups apply only when regenerating **in place** (`-Demf.gen.outputDir=src/main/java`),
covered in [Headless-Code-Generation.md](./Headless-Code-Generation.md):

1. JMerge merges the fresh output against existing files, preserving every
   `@generated NOT` body. The Phase-1 bodies (`EModelEvolutionImpl`,
   `EPackageEvolutionImpl`, `NamespaceURIFormatterImpl`, `EModelFactoryImpl`)
   survive; no `UnsupportedOperationException` stubs resurface.
2. Delete the Eclipse-plugin scaffolding the generator drops into the source root
   (`plugin.xml`, `plugin.properties`, `build.properties`, `META-INF/`) — the
   canonical copies live under `src/main/resources` and the OSGi manifest is
   produced by the bundle plugin at package time.

## EMF baseline & newer codegen

ModelForge 1.0.3 generates with the **EMF 2.43.0 train** (`codegen.ecore 2.43.0`, `codegen 2.27.0`),
carried inside the plugin — the same train as Cambium's own `emodel-parent` — with the Eclipse platform
under it pinned in full (since ModelForge 1.0.2), so the generator's runtime is the same on every build.
To generate against a **newer** EMF codegen than Maven Central publishes, mirror it with
[`emf-p2-mirror`](./EMF-Maven-Mirror.md) and build ModelForge with its `emf.*` properties bumped
together and its platform re-pinned (see ModelForge's RELEASING.md, *Bump EMF*).

## Generating a versioned model for a migrator

The EModel developer on-ramp uses ModelForge to produce the generated model a
**type-safe migrator** imports. `emodel:add-version --generated` writes a `.ecore`
(package `name` = `<model><digits>`, e.g. `library240`) plus a matching `.genmodel`;
running `generate` on that genmodel yields `<basePackage>.library240.*`, which is exactly
what `emodel:new-migrator -Demf.generatedBasePackage=<basePackage>` imports. See
[EModel-Developer-On-Ramp.md](./EModel-Developer-On-Ramp.md#type-safe-copiers-against-generated-models).

## Generating through other templates (`generatorAdapterFactories`)

A genmodel that sets `dynamicTemplates` generates from its `templateDirectory` here as it does in the
IDE: EMF compiles no template outside Eclipse, so ModelForge compiles them itself, before anything is
written, and the directory's project is mapped with `uriMappings` (see ModelForge's
[README](https://github.com/sdybiec/ModelForge#dynamic-templates-dynamictemplates-templatedirectory)).
`ignoreDynamicTemplates` generates from the precompiled templates instead. To generate from templates
precompiled into a library, name a generator adapter factory whose adapters use them, in
`generatorAdapterFactories`, loaded from the plugin's dependencies or from `generatorClasspath`. The
factory replaces EMF's for the GenModel package. See ModelForge's
[README](https://github.com/sdybiec/ModelForge#custom-templates-headless-generatoradapterfactories)
for the configuration and the rules.

## Generating the whole lineage at once (`generate-all`)

A versioned model keeps a `.genmodel` per version, and running `generate` on each by hand is
tedious. `generate-all` closes that loop: it finds every `.genmodel` beneath a directory and
generates each in its own fresh, isolated class loader (so their process-global EMF statics
never cross-talk), all into distinct version-suffixed packages under one output root.

```
mvn com.humanfactor.modelforge:modelforge-maven-plugin:1.0.3:generate-all \
    -Demf.modelDirectory=src/main/resources/model -Demf.outputDirectory=src/main/java
```

(Outside a project that declares ModelForge's registry, add it as a plugin repository, or install it
locally from a ModelForge checkout with `mvn install`.) Each genmodel reports its file count; the run
fails if any genmodel fails, listing which. It is not bound to a phase by default (run it when
versions change) — bind it to `generate-sources` if you want it every compile. This is the codegen
step the live-model tutorial's iteration loop and every `add-version --generated` / `freeze-and-bump`
snapshot feeds into.
