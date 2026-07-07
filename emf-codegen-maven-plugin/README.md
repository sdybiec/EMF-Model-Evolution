# `emf-codegen-maven-plugin`

Runs the EMF code generator from a `.genmodel` during a **plain Maven build** —
no Eclipse / Tycho / p2 runtime — using **JMerge** so `@generated NOT` hand edits
survive regeneration. It packages the common `exec:java` + hand-written generator
pattern as a proper, reusable plugin: one `<plugin>` entry, the codegen
dependencies carried **inside** the plugin (consumers need none), a lifecycle
binding, a staleness check, and class-loader isolation.

Goal: **`emf-codegen:generate`**, bound to `generate-sources` by default.

## Why

The official EMF codegen ships as an Eclipse/Ant/Tycho citizen; there is no
lightweight Maven plugin for non-Tycho projects, which is why the `exec:java`
pattern is common. This does it properly and reproducibly.

## Design

| Piece | Role |
|-------|------|
| `GenerationEngine` | Plain library (no Maven/Eclipse API): loads the genmodel, URI-maps `platform:/plugin/org.eclipse.emf.ecore/model/Ecore.genmodel` (and `Ecore.ecore`) to the copies inside the ecore jar, routes the genmodel's output directories to `outputDirectory`, registers the `GenModelGeneratorAdapterFactory`, and generates the requested project types. Snapshots/restores the global `URIConverter.URI_MAP` keys it adds, and throws on any ERROR diagnostic. |
| `GenerateMojo` | Binds to `generate-sources`, (optionally) registers the output as a compile source root, does a staleness check, refreshes the `BuildContext` (m2e), and — by default — runs the engine in a **fresh, isolated class loader**. |
| `GenerationException` | Checked failure carrying the underlying diagnostic/cause. |

### Class-loader isolation (the subtle part)

The EMF generator mutates process-global statics (`URIConverter.URI_MAP`, the
package registries, the JMerge facade). In a shared build JVM — multi-module
reactors, `-T` parallel builds, the Maven daemon — those can leak between
executions. With `isolatedClassLoader=true` (default) the mojo reloads EMF and
the engine from the plugin's own jars under a **JDK-only parent**, invokes
`GenerationEngine.run` reflectively (config crosses the boundary as JDK types
only, so there is no cast conflict), and discards the loader afterwards. If the
plugin loader is not a `URLClassLoader`, it falls back to in-process generation
with a warning. Set `isolatedClassLoader=false` only to debug.

### Staleness check

With `checkStaleness=true` (default) generation is skipped when the oldest
generated `.java` under `outputDirectory` is newer than the genmodel **and** its
sibling `.ecore`. Delete the output (or touch the genmodel/ecore) to force a
regeneration.

## Goal & parameters — `emf-codegen:generate`

| Parameter | Property | Default | Notes |
|-----------|----------|---------|-------|
| `genmodel` | `emf.genmodel` | — (required) | the `.genmodel` to generate from |
| `outputDirectory` | `emf.outputDirectory` | `${project.build.directory}/generated-sources/emf` | where sources are written |
| `projectTypes` | `emf.projectTypes` | `MODEL` | any of `MODEL`, `EDIT`, `EDITOR`, `TESTS` |
| `forceOverwrite` | `emf.forceOverwrite` | `true` | overwrite even where JMerge would skip |
| `uriMappings` | — | — | extra `sourceURI → targetURI` entries for the global URI map (e.g. to resolve `platform:/plugin/...` references) |
| `addCompileSourceRoot` | `emf.addCompileSourceRoot` | `true` | register the output as a compile source root |
| `checkStaleness` | `emf.checkStaleness` | `true` | skip when outputs are newer than the genmodel (+ sibling `.ecore`) |
| `isolatedClassLoader` | `emf.isolatedClassLoader` | `true` | run in a dedicated class loader |
| `skip` | `emf.skip` | `false` | skip entirely |

## Usage

Typical — generate into `target/generated-sources` and compile it as part of the
build:

```xml
<plugin>
  <groupId>com.humanfactor.emf</groupId>
  <artifactId>emf-codegen-maven-plugin</artifactId>
  <version>1.0.0-SNAPSHOT</version>
  <executions>
    <execution>
      <goals><goal>generate</goal></goals>
      <configuration>
        <genmodel>${project.basedir}/model/MyModel.genmodel</genmodel>
      </configuration>
    </execution>
  </executions>
</plugin>
```

Resolving a `platform:/plugin/...` reference the genmodel depends on:

```xml
<configuration>
  <genmodel>${project.basedir}/model/MyModel.genmodel</genmodel>
  <uriMappings>
    <platform:/plugin/some.other.model/model/Other.genmodel>${project.basedir}/../other/model/Other.genmodel</platform:/plugin/some.other.model/model/Other.genmodel>
  </uriMappings>
</configuration>
```

## How this project uses it

`emodel`'s `generate-model` profile is wired through the plugin. Because this
project **adopts** generated code into `src/main/java` (so `@generated NOT`
customisations live under version control) rather than compiling from the output
dir, it sets `addCompileSourceRoot=false` and generates into `${emf.gen.outputDir}`:

```bash
mvn -Pgenerate-model generate-sources   # from the emodel module
```

Verified: regenerates the 45 model classes from `emodel.genmodel`; a second run
reports "up to date" and skips. See
[../docs/EMF-Codegen-Maven-Plugin.md](../docs/EMF-Codegen-Maven-Plugin.md) and
[../docs/Headless-Code-Generation.md](../docs/Headless-Code-Generation.md) for
the project-specific adoption story (JMerge, plugin-scaffolding cleanup).

## EMF baseline

Built against EMF codegen `2.35.0` / codegen `2.23.0` (the plugin's own
`pom.xml`). These are carried inside the plugin, so consuming projects add none
of it to their classpath. To build against a **newer** EMF codegen than Maven
Central offers, see the [`emf-p2-mirror`](../emf-p2-mirror) module (which mirrors
p2 release 2.46.0, including `codegen 2.28.0` / `codegen.ecore 2.46.0`) and bump
the `emf.codegen*.version` properties.

## IDE integration (m2e)

The plugin ships an embedded m2e lifecycle mapping
(`META-INF/m2e/lifecycle-mapping-metadata.xml` inside the plugin jar), so Eclipse
users get a **frictionless mapping with no workspace configuration** — the
`generate` goal is executed by m2e rather than flagged *"Plugin execution not
covered by lifecycle configuration"*. It maps `generate` to `<execute>` with
`runOnConfiguration=true` (runs on project import / configuration update, so the
generated sources exist and the added compile source root resolves) and
`runOnIncremental=true` (regenerates on incremental builds; the staleness check
skips when the genmodel and sibling `.ecore` are unchanged, and the mojo refreshes
the `BuildContext` as m2e requires). No project-level `<pluginManagement>` /
`lifecycle-mapping` boilerplate is needed in consuming POMs.

## Known limitations / future hardening

- **`fork`** — an out-of-process mode (separate JVM) would fully sidestep the
  static-state problem for extreme cases; the isolated class loader covers the
  common ones. Not yet implemented.
- **Multi-project output** — `EDIT`/`EDITOR`/`TESTS` route to the same
  `outputDirectory`; split-module output would need per-type directories.
