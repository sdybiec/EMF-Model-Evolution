# Headless EMF Code Generation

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

## Adopting generator output as the canonical source

Recommended migration off the hand-written code:

1. Run with `-Demf.gen.outputDir=src/main/java` on a tree from which the
   hand-written `impl/`, `EModelFactory`/`EModelPackage`, interfaces, and enums
   have been removed (keep `com.humanfactor.emf.upgrade.*` and the two exception
   packages — those are referenced instance classes, not generated).
2. Re-apply the Phase-1 method bodies (`findEModel`, `findEPackageDescriptor`,
   `getMostRecentEModelVersion`, `formatURI`) into the generated files and mark
   each with `@generated NOT` so future regenerations preserve them via JMerge.
3. Rebuild and run `mvn test`.
