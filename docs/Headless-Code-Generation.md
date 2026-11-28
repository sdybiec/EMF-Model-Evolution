# Headless EMF Code Generation

> **Update:** the ad-hoc `exec:java` + `EModelGenerator` approach described below
> has been superseded by the reusable code generator **ModelForge**
> (`com.humanfactor.modelforge:modelforge-maven-plugin`, which began as this reactor's
> `emf-codegen-maven-plugin`; see [EMF-Codegen-Maven-Plugin.md](EMF-Codegen-Maven-Plugin.md)). The
> `emodel` `generate-model` profile now runs it. This document is retained for the
> background on how headless EMF generation works.

The EModel model code can be regenerated from the authoritative
`model/emodel.genmodel` **without Eclipse** — reproducibly, from Maven. This
restores the `.ecore`/`.genmodel` as the single source of truth: the checked-in
model code is generator output plus preserved `@generated NOT` bodies, not
hand-maintained code that can silently drift.

## Run it

```bash
mvn -Pgenerate-model process-classes
```

By default the code is written to a **clean, throwaway** directory:

```
target/generated-sources/emodel/
```

so a regeneration never clobbers the checked-in sources. Inspect / diff it there.

Override the destination to regenerate in place:

```bash
mvn -Pgenerate-model process-classes -Demf.gen.outputDir=src/main/java
```

## What it produces

The full EMF *Model* project output (45 Java files) — interfaces, enums,
implementation classes, `EModelFactory`/`EModelPackage`, and the `util` package
(`EModelSwitch`, `EModelAdapterFactory`, `EModelResourceImpl`,
`EModelResourceFactoryImpl`) — plus `plugin.xml`, `plugin.properties`,
`build.properties`, and `META-INF/MANIFEST.MF`.

## How it works

`src/codegen/java/.../EModelGenerator.java` drives EMF's standalone generator:

```mermaid
flowchart LR
    GM[model/emodel.genmodel] --> G[EModelGenerator]
    ECORE[(org.eclipse.emf.ecore jar<br/>model/Ecore.genmodel)] -. URI-mapped .-> G
    G --> GEN[EMF Generator<br/>MODEL_PROJECT_TYPE]
    GEN --> OUT[(outputDir)]
```

Key details that make it work headlessly:

- **`usedGenPackages` resolution** — the genmodel references
  `platform:/plugin/org.eclipse.emf.ecore/model/Ecore.genmodel`; the generator
  URI-maps that (and `Ecore.ecore`) to the copies bundled inside the
  `org.eclipse.emf.ecore` jar.
- **Adapter factory registration** — `GenModelGeneratorAdapterFactory.DESCRIPTOR`
  is registered on the generator; without it, generation silently produces nothing.
- **Output routing** — `modelDirectory` is overridden to `/gen` and
  `platform:/resource/gen/` is mapped (via the global `URIConverter.URI_MAP`) to
  the chosen output directory.
- **Dependencies** — the `generate-model` profile adds `org.eclipse.emf.codegen`
  and `org.eclipse.emf.codegen.ecore` (which pull the Eclipse platform/JDT needed
  by codegen and JMerge); only `jdt.launching` is excluded as unused. These are
  scoped to the profile, so the normal build and tests never see them. The
  generator source lives in `src/codegen/java`, added as a source root only under
  the profile.

> The benign `java.lang.InterruptedException` printed at the end is EMF's daemon
> reference-clearing thread being interrupted at JVM shutdown; the build still
> reports `BUILD SUCCESS`.

## Adopted as the canonical source

The model code under `src/main/java/com/humanfactor/emf/emodel/**` **is** the
generator output. The Phase-1 method bodies are marked `@generated NOT`, so a
subsequent regeneration preserves them via JMerge:

- `EModelEvolutionImpl` — `getMostRecentEModelVersion`, `findEModel(versionId)`,
  `findEModel(contentType)`, `findEPackageDescriptor`
- `EPackageEvolutionImpl` — `findEPackageDescriptor`
- `NamespaceURIFormatterImpl` — `formatURI`
- `EModelFactoryImpl` — the `VersionIdentifier` / `URI` / `Pattern` /
  `ResourceFactoryDescriptor` datatype conversions

The referenced instance classes are **not** generated and are kept by hand:
`com.humanfactor.emf.upgrade.*` and the two exception packages.

### Regenerating in place

```bash
mvn -Pgenerate-model process-classes -Demf.gen.outputDir=src/main/java
```

JMerge merges the fresh output against the existing files, preserving every
`@generated NOT` body (verified: the Phase-1 bodies survive and no
`UnsupportedOperationException` stubs resurface). Two follow-ups after an
in-place run:

1. The generator also emits Eclipse-plugin scaffolding (`plugin.xml`,
   `plugin.properties`, `build.properties`, `META-INF/MANIFEST.MF`) into the
   output root. The canonical `plugin.xml`/`plugin.properties` are maintained
   under `src/main/resources`, and the OSGi manifest is produced by the bundle
   plugin at package time (see [Packaging-and-Deployment.md](./Packaging-and-Deployment.md)),
   so delete the copies dropped into the source root:
   ```bash
   rm -rf src/main/java/plugin.xml src/main/java/plugin.properties \
          src/main/java/build.properties src/main/java/META-INF
   ```
   (If the model's nsURI or the resource-factory class changes, port the relevant
   edit into `src/main/resources/plugin.xml`.)
2. Rebuild and run `mvn test`.

When generating to the default (`target/…`) location these artifacts land under
`target/` and are ignored, so this cleanup only applies to in-place runs.
