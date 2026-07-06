# `emf-codegen-maven-plugin`

A small, standalone Maven plugin that runs the EMF code generator from a
`.genmodel` during a **plain Maven build** — no Eclipse/Tycho/p2 runtime — using
JMerge so `@generated NOT` hand edits survive regeneration. It replaces the
earlier `exec:java` + hand-written `EModelGenerator` approach and is reusable by
any EMF Maven project.

## Why it exists

The official EMF codegen ships as an Eclipse/Ant/Tycho citizen; there's no
lightweight Maven plugin for non-Tycho projects, which is why the `exec:java`
pattern is common. This packages that pattern properly: one `<plugin>` entry,
the codegen dependencies carried **inside** the plugin (consumers need none), a
lifecycle binding, staleness checking, and class-loader isolation.

## Design

| Piece | Role |
|-------|------|
| `GenerationEngine` | Plain library (no Maven/Eclipse dep): loads the genmodel, URI-maps `platform:/plugin/org.eclipse.emf.ecore/model/Ecore.genmodel` to the copy inside the ecore jar, routes the genmodel's output directories to `outputDirectory`, registers the `GenModelGeneratorAdapterFactory`, and generates the requested project types. Snapshots/restores the global `URIConverter.URI_MAP` keys it adds. |
| `GenerateMojo` (`emf-codegen:generate`) | Binds to `generate-sources`, registers the output as a compile source root, does a staleness check, refreshes the `BuildContext` (m2e), and — by default — runs the engine in a **fresh, isolated class loader** so EMF's process-global statics are discarded per execution. |

### Class-loader isolation (the subtle part)

The EMF generator mutates process-global statics (`URIConverter.URI_MAP`, the
package registries, the JMerge facade). In a shared build JVM — multi-module
reactors, `-T` parallel builds, the Maven daemon — those can leak between
executions. With `isolatedClassLoader=true` (default) the mojo reloads EMF and
the engine from the plugin's own jars under a JDK-only parent, invokes
`GenerationEngine.run` reflectively (config crosses the boundary as JDK types
only), and discards the loader. Set `isolatedClassLoader=false` only to debug.

## Goal & parameters — `emf-codegen:generate`

| Parameter | Property | Default | Notes |
|-----------|----------|---------|-------|
| `genmodel` | `emf.genmodel` | — (required) | the `.genmodel` to generate from |
| `outputDirectory` | `emf.outputDirectory` | `${project.build.directory}/generated-sources/emf` | where sources are written |
| `projectTypes` | `emf.projectTypes` | `MODEL` | any of `MODEL`, `EDIT`, `EDITOR`, `TESTS` |
| `forceOverwrite` | `emf.forceOverwrite` | `true` | overwrite where JMerge would skip |
| `uriMappings` | — | — | extra `sourceURI → targetURI` map entries for the global URI map |
| `addCompileSourceRoot` | `emf.addCompileSourceRoot` | `true` | register the output as a compile source root |
| `checkStaleness` | `emf.checkStaleness` | `true` | skip when outputs are newer than the genmodel (+ sibling `.ecore`) |
| `isolatedClassLoader` | `emf.isolatedClassLoader` | `true` | run in a dedicated class loader |
| `skip` | `emf.skip` | `false` | skip entirely |

## Usage

Typical (generate into `target/generated-sources`, compiled as part of the build):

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

## How this project uses it

`emodel`'s `generate-model` profile is wired through the plugin. Because this
project **adopts** generated code into `src/main/java` (so `@generated NOT`
customisations live under version control) rather than compiling from the output
dir, it sets `addCompileSourceRoot=false` and generates into
`${emf.gen.outputDir}`:

```
mvn -Pgenerate-model generate-sources   # from the emodel module
```

Verified: regenerates the 45 model classes from `emodel.genmodel`; a second run
reports "up to date" and skips.

## Known limitations / future hardening

- **`fork`** — an out-of-process mode (separate JVM) would fully sidestep the
  static-state problem for extreme cases; the isolated class loader covers the
  common ones. Not yet implemented.
- **m2e** — `BuildContext.refresh` is called, but a `lifecycle-mapping-metadata`
  descriptor for a frictionless IDE mapping is not yet shipped.
- **Multi-project output** — `EDIT`/`EDITOR`/`TESTS` route to the same
  `outputDirectory`; split-module output would need per-type directories.
- **EMF baseline** — built against EMF codegen `2.35.0` / codegen `2.23.0`.
