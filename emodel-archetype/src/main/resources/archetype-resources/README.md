# ${modelName} — an EModel-based model

Generated from the EModel getting-started archetype. This project owns the **${modelName}**
model and evolves it across versions using the [EModel framework](https://github.com/sdybiec/emf-model-evolution),
which migrates persisted model instances from any older version up to the current one.

## What's here

```
src/main/resources/model/${host}/${modelName}/${initialVersion}/${modelFileBaseName}.ecore
                                        the first version of the model (nsURI
                                        ${nsUriBase}/${modelName}/${initialVersion})
src/main/java/.../upgrade/${modelName}BaseVersionCopier.java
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

## Grow the model — add a version

Each new version is one step in the migration chain. Two goals from the
`emodel-maven-plugin` scaffold the mechanical parts (replace `X.Y.Z` with the new
version and `${initialVersion}` with its predecessor):

1. **Model side** — a new Ecore (add `-Demf.generated=true -Demf.basePackage=...` for a
   generated version, which also emits a genmodel):
   ```
   mvn com.humanfactor.emf:emodel-maven-plugin:add-version \
       -Demf.modelName=${modelName} -Demf.version=X.Y.Z \
       -Demf.modelDirectory=src/main/resources/model
   ```
   Then edit the generated Ecore to describe the new schema.

2. **Migration side** — the copier + migrator for the step:
   ```
   mvn com.humanfactor.emf:emodel-maven-plugin:new-migrator \
       -Demf.modelName=${modelName} -Demf.sourceVersion=${initialVersion} -Demf.targetVersion=X.Y.Z \
       -Demf.basePackage=<your.base.package> -Demf.outputDirectory=src/main/java
   ```
   Implement the copier's hooks (`copyAttribute` / `copyContainment` / `finalize` /
   `getTargetEPackage`) for whatever the schema delta requires.

3. **Wire it** into `${modelName}EvolutionBuilder.buildEModels()` — create the new
   EModel and link the predecessor's migrator to it (see the commented pattern in that
   file).

The EModel test corpus's `ScanningLibraryEvolutionBuilder` and its
`docs/Library-Evolution-Test-Cases.md` are the fully-worked, multi-version reference for
every step above.

## Runtime model discovery

`${modelName}EvolutionBuilder` discovers each version's Ecore by scanning the project
named in its `getProjectNames()` (this project's artifact, by default). Adjust that to
match how your model resources are packaged and placed on the classpath at runtime.
