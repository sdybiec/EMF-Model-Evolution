# ${modelName} — an EModel-based model

Generated from the EModel getting-started archetype. This project owns the **${modelName}**
model and evolves it across versions using the [EModel framework](https://github.com/sdybiec/emf-model-evolution),
which migrates persisted model instances from any older version up to the current one.

## What's here

```
src/main/resources/model/${host}/${modelName}/${initialVersion}/${modelFileBaseName}.ecore
                                        the first version of the model (nsURI
                                        ${nsUriBase}/${modelName}/${initialVersion})
src/main/java/.../upgrade/Base${modelName}VersionCopier.java
                                        base copier: matches features by name, reads the
                                        version from the nsURI; per-step copiers extend it
src/main/java/.../builder/${modelName}EvolutionBuilder.java
                                        wires the version lineage + migrators into an
                                        EModelEvolution (starts with ${initialVersion})
```

## Build

```
mvn clean install
```

The build also regenerates `docs/${modelName}-Lineage.generated.md` (a Mermaid graph +
per-step change table) from the version Ecores, so it can't drift — a no-op until you have
a second version. Commit the generated doc; it updates itself when the schema changes.

## Project constants are set once

This project's `pom.xml` binds `emodel-maven-plugin` with a `<configuration>` block that
sets the model's constants — `modelName` (`${modelName}`), `basePackage` (`${package}`),
`nsUriBase`, `modelFileBaseName` — so the goals below need only the parts that vary per
run (the version numbers). Any goal still accepts `-Demf.<name>=...` to override a value.

## Grow the model — add a version

Each new version is one step in the migration chain. Two goals from the
`emodel-maven-plugin` scaffold the mechanical parts (replace `X.Y.Z` with the new
version and `${initialVersion}` with its predecessor):

1. **Model side** — a new Ecore (add `-Demf.generated=true` for a generated version,
   which also emits a genmodel):
   ```
   mvn com.humanfactor.emf:emodel-maven-plugin:add-version -Demf.version=X.Y.Z
   ```
   Then edit the generated Ecore to describe the new schema.

2. **Migration side** — the copier + migrator for the step:
   ```
   mvn com.humanfactor.emf:emodel-maven-plugin:new-migrator \
       -Demf.sourceVersion=${initialVersion} -Demf.targetVersion=X.Y.Z
   ```
   Implement the copier's hooks (`copyAttribute` / `copyContainment` / `finalize` /
   `getTargetEPackage`) for whatever the schema delta requires.

That's it — `${modelName}EvolutionBuilder.buildEModels()` is **fully scan-derived**: it
discovers every version from the model resources and every migrator from the migrator
package, so a new version needs no edit there.

## Check your work

```
mvn com.humanfactor.emf:emodel-maven-plugin:check-coverage -Demf.sourceVersion=${initialVersion} -Demf.targetVersion=X.Y.Z
```

reports any schema change the copier doesn't appear to handle. The EModel test corpus's
`ScanningLibraryEvolutionBuilder` and its `docs/Library-Evolution-Test-Cases.md` are the
fully-worked, multi-version reference.

## Runtime model discovery

`${modelName}EvolutionBuilder` discovers each version's Ecore by scanning the project
named in its `getProjectNames()` (this project's artifact, by default). Adjust that to
match how your model resources are packaged and placed on the classpath at runtime.
