# EMF Codegen Maven Plugin (`emf-codegen-maven-plugin`)

The [`emf-codegen-maven-plugin`](../emf-codegen-maven-plugin) module runs the EMF
code generator from a `.genmodel` during a **plain Maven build** — no
Eclipse/Tycho/p2 runtime — using JMerge so `@generated NOT` hand edits survive
regeneration. It replaces the earlier `exec:java` + hand-written `EModelGenerator`
approach and is reusable by any EMF Maven project.

> **Reference:** the module's [README](../emf-codegen-maven-plugin/README.md) is
> the canonical documentation — goal, full parameter table, class-loader
> isolation, staleness check, and usage. This page covers only how *this project*
> uses the plugin.

## How this project uses it

`emodel`'s `generate-model` profile is wired through the plugin. Because the
project **adopts** generated code into `src/main/java` (so `@generated NOT`
customisations live under version control) rather than compiling from the output
directory, it sets `addCompileSourceRoot=false` and generates into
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

The plugin is built against EMF codegen `2.35.0` / codegen `2.23.0`, carried
inside the plugin. To generate against a **newer** EMF codegen than Maven Central
publishes, use the [`emf-p2-mirror`](./EMF-Maven-Mirror.md) module (p2 release
2.46.0 ships `codegen 2.28.0` / `codegen.ecore 2.46.0`) and bump the
`emf.codegen*.version` properties.

## Generating a versioned model for a migrator

The EModel developer on-ramp uses this plugin to produce the generated model a
**type-safe migrator** imports. `emodel:add-version --generated` writes a `.ecore`
(package `name` = `<model><digits>`, e.g. `library240`) plus a matching `.genmodel`;
running `generate` on that genmodel yields `<basePackage>.library240.*`, which is exactly
what `emodel:new-migrator -Demf.generatedBasePackage=<basePackage>` imports. See
[EModel-Developer-On-Ramp.md](./EModel-Developer-On-Ramp.md#type-safe-copiers-against-generated-models).

## Generating through other templates (`generatorAdapterFactories`)

A genmodel that sets `dynamicTemplates` generates from its `templateDirectory` here as it does in the IDE: EMF
compiles no template outside Eclipse, so the plugin compiles them itself, before anything is written, and the
directory's project is mapped with `uriMappings` (see the plugin
[README](../emf-codegen-maven-plugin/README.md#dynamic-templates-dynamictemplates-templatedirectory)).
`ignoreDynamicTemplates` generates from the precompiled templates instead. To generate from templates precompiled
into a library, name a generator adapter factory whose adapters use them, in `generatorAdapterFactories`, loaded
from the plugin's dependencies or from `generatorClasspath`. The factory replaces EMF's for the GenModel package. See the plugin
[README](../emf-codegen-maven-plugin/README.md#custom-templates-headless-generatoradapterfactories) for
the configuration and the rules.

## Generating the whole lineage at once (`generate-all`)

A versioned model keeps a `.genmodel` per version, and running `generate` on each by hand is
tedious. `generate-all` closes that loop: it finds every `.genmodel` beneath a directory and
generates each in its own fresh, isolated class loader (so their process-global EMF statics
never cross-talk), all into distinct version-suffixed packages under one output root.

```
mvn com.humanfactor.emf:emf-codegen-maven-plugin:generate-all \
    -Demf.modelDirectory=src/main/resources/model -Demf.outputDirectory=src/main/java
```

Each genmodel reports its file count; the run fails if any genmodel fails, listing which. It
is not bound to a phase by default (run it when versions change) — bind it to
`generate-sources` if you want it every compile. This is the codegen step the live-model
tutorial's iteration loop and every `add-version --generated` / `freeze-and-bump` snapshot
feeds into.
