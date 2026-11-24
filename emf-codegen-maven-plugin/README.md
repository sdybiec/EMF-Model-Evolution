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

With `checkStaleness=true` (default) generation is skipped when every requested
output directory holds `.java` files and the oldest of them (across all
directories) is newer than the genmodel **and** its sibling `.ecore`. A missing or
empty requested directory counts as stale, so adding a project type triggers a
regeneration. Delete an output (or touch the genmodel/ecore) to force one.

### Per-type output (split-module layout)

Each requested project type is routed to its **own** directory
(`MODEL`→`outputDirectory`, `EDIT`→`editOutputDirectory`, etc.), so you can
generate the model, edit, editor, and tests code into separate locations from one
invocation — or, more commonly, run the plugin once per module with a single
`projectTypes` value and that module's `outputDirectory`:

```xml
<configuration>
  <genmodel>${project.basedir}/../model/model/MyModel.genmodel</genmodel>
  <projectTypes>
    <projectType>EDIT</projectType>
  </projectTypes>
  <editOutputDirectory>${project.build.directory}/generated-sources/emf</editOutputDirectory>
</configuration>
```

(`outputDirectory` always feeds `MODEL`; per-type overrides only apply to the
types you actually request.)

## Goal & parameters — `emf-codegen:generate`

| Parameter | Property | Default | Notes |
|-----------|----------|---------|-------|
| `genmodel` | `emf.genmodel` | — (required) | the `.genmodel` to generate from |
| `projectTypes` | `emf.projectTypes` | `MODEL` | any of `MODEL`, `EDIT`, `EDITOR`, `TESTS` |
| `outputDirectory` | `emf.outputDirectory` | `${project.build.directory}/generated-sources/emf` | where `MODEL` sources are written |
| `editOutputDirectory` | `emf.editOutputDirectory` | `…/generated-sources/emf-edit` | where `EDIT` sources are written |
| `editorOutputDirectory` | `emf.editorOutputDirectory` | `…/generated-sources/emf-editor` | where `EDITOR` sources are written |
| `testsOutputDirectory` | `emf.testsOutputDirectory` | `…/generated-sources/emf-tests` | where `TESTS` sources are written |
| `forceOverwrite` | `emf.forceOverwrite` | `true` | make a **read-only** generated file writable and write it (EMF's `forceOverwrite`); when `false`, such a file is left as it was, its new content goes beside it as `.<name>.new`, and the plugin warns. Overrides the genmodel's own `forceOverwrite`. |
| `uriMappings` | — | — | extra `sourceURI → targetURI` entries for the global URI map (e.g. to resolve `platform:/plugin/...` references), each a `<property>` with `<name>` and `<value>`; see *Usage* |
| `addCompileSourceRoot` | `emf.addCompileSourceRoot` | `true` | register each requested output directory as a compile source root |
| `checkStaleness` | `emf.checkStaleness` | `true` | skip when every requested output is newer than the genmodel (+ sibling `.ecore`) |
| `verbose` | `emf.verbose` | `false` | compact (default) logs the generated-file **count**; verbose lists **each** generated file. The list is always emitted at `-X` debug level. |
| `isolatedClassLoader` | `emf.isolatedClassLoader` | `true` | run in a dedicated class loader |
| `generatorAdapterFactories` | — | — (EMF's) | `GeneratorAdapterFactory` class names to generate through **in place of** EMF's `GenModelGeneratorAdapterFactory`; see *Custom templates* below |
| `generatorClasspath` | — | — | jars or class directories the factories load from, besides the plugin's dependencies |
| `ignoreDynamicTemplates` | `emf.ignoreDynamicTemplates` | `false` | generate from precompiled templates even when the genmodel sets `dynamicTemplates`, whose templates the plugin otherwise compiles; see *Dynamic templates* below |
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
    <property>
      <name>platform:/plugin/some.other.model/</name>
      <value>${project.baseUri}../other/</value>
    </property>
  </uriMappings>
</configuration>
```

- **Each mapping is a `<property>`**, with the source URI as its `<name>` and the target as its `<value>`. A URI
  cannot be an XML element name, so the `<source>target</source>` form a `Map` parameter would take is not
  available. Until the parameter became a `Properties`, writing such a mapping meant a POM Maven refuses to parse.
- **A source ending in `/` maps every URI under it**, so one entry covers a whole plug-in: here,
  `platform:/plugin/some.other.model/model/Other.genmodel` and its `.ecore` alike.
- **Write the target as a URI.** `${project.baseUri}` is the project directory as a `file:` URI, ending in `/`. A
  bare path works on Unix but not on Windows, where `C:` reads as a URI scheme.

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

## Dynamic templates (`dynamicTemplates`, `templateDirectory`)

A genmodel with `dynamicTemplates="true"` generates from its `templateDirectory` first and EMF's own templates
after, so the directory can hold whole templates or only the include files EMF's templates look for. Inside Eclipse,
EMF compiles those templates as it generates. Outside one it compiles none: `JETEmitter` compiles only when
`EMFPlugin.IS_ECLIPSE_RUNNING`, and the precompiled classes are skipped too, so every template would generate an
empty string, and in place JMerge would empty the existing files of every `@generated` member. (Measured on EMF
2.43: a 59,448-byte generated editor came back as 5,825 bytes, with a successful build.)

So **the plugin compiles them itself**, the way Eclipse does, and `templateDirectory` means in the build what it means
in the IDE:

- each adapter's own template path is used, with `JETCompiler`, and the Java is compiled with the JDK's compiler, or
  with ECJ (a dependency of the plugin) when Maven runs on a JRE;
- a compiled class keeps its template's package and class, with `_` appended as EMF does in the IDE
  (`Editor` becomes `Editor_`), so that it does not collide with EMF's precompiled class of that name;
- icons (`edit/Item.gif`, …) and merge rules (`emf-merge.xml`) are taken from the template directory too, as in the
  IDE;
- everything is compiled **before anything is written**. A template that does not compile fails the run, naming the
  template and the compiler's message, and leaves the output as it was.

With no `templateDirectory`, the compiled templates are EMF's own, and they generate byte-identical output to the
precompiled classes, fresh and in place, for all four project types. Compiling costs a few seconds per genmodel.

**Map the template directory.** A `templateDirectory` such as `/my.project/templates` is a workspace path, and outside
Eclipse there is no workspace. Map its project with `uriMappings`, both URIs ending in `/`:

```xml
<uriMappings>
  <property>
    <name>platform:/resource/my.project/</name>
    <value>file:${project.basedir}/</value>
  </property>
</uriMappings>
```

An unmapped template directory is refused before anything is written. EMF would otherwise fall through to its own
templates without a word.

Where the genmodel keeps `dynamicTemplates` for the IDE and the build should use the precompiled templates instead,
set `ignoreDynamicTemplates` (`-Demf.ignoreDynamicTemplates=true`): the attribute is turned off on the loaded genmodel,
with a warning, and the genmodel file is not changed.

And a run that writes any **empty** file fails, naming it. That catches a precompiled template class that could not
be loaded, since EMF's adapters skip a missing class quietly and the template then generates nothing.

## Custom templates, headless (`generatorAdapterFactories`)

The other route is the one EMF's generator already exposes: precompile the templates (EMF's `JETCompiler`), and write
a generator adapter factory whose adapters name those classes in `getJETEmitterDescriptors()`. It suits templates
that ship as a library rather than as a project directory, and it needs no compiler at generation time.
`generatorAdapterFactories` tells the plugin to generate through that factory instead of EMF's:

```xml
<execution>
  <!-- process-classes, so that the factory this project compiles exists -->
  <phase>process-classes</phase>
  <goals><goal>generate</goal></goals>
  <configuration>
    <genmodel>${project.basedir}/model/MyModel.genmodel</genmodel>
    <projectTypes>EDITOR</projectTypes>
    <generatorAdapterFactories>
      <factory>com.example.codegen.MyGeneratorAdapterFactory</factory>
    </generatorAdapterFactories>
    <generatorClasspath>
      <element>${project.build.outputDirectory}</element>
    </generatorClasspath>
  </configuration>
</execution>
```

- **In place of, not beside.** Two factories registered for the GenModel package would each generate
  every file. A factory that only changes some templates should extend `GenModelGeneratorAdapterFactory`
  and override the adapters it changes. To run an additional factory beside EMF's, list
  `org.eclipse.emf.codegen.ecore.genmodel.generator.GenModelGeneratorAdapterFactory` too.
- **How a factory is created.** From a `public static GeneratorAdapterFactory.Descriptor DESCRIPTOR` the
  class declares itself, otherwise from its public no-argument constructor. A `DESCRIPTOR` inherited from
  EMF's factory does not count, since it would create EMF's factory and not the one named.
- **Where it is loaded from.** The plugin's own dependencies (declare the factory's jar under the
  plugin's `<dependencies>`), or `generatorClasspath`, through a class loader whose parent holds the
  plugin's EMF. Either way the factory must not bring its own copy of EMF codegen, or it is not a
  `GeneratorAdapterFactory` as the plugin sees it. The plugin refuses that case, a class it cannot load,
  and a `generatorClasspath` element that does not exist, each naming the remedy.

`generate-all` takes the same two parameters.

## Known limitations / future hardening

- **`fork`** — an out-of-process mode (separate JVM) would fully sidestep the
  static-state problem for extreme cases; the isolated class loader covers the
  common ones. Not yet implemented.
