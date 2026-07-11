# emodel-archetype — getting-started project generator

A Maven archetype that scaffolds a ready-to-build EModel project: a first model version
(`.ecore`/`.genmodel`), the `plugin.xml` wiring, and the build so `mvn package` works out of the box.

```
mvn archetype:generate -DarchetypeGroupId=com.humanfactor.emf \
    -DarchetypeArtifactId=emodel-archetype
```

From there, grow the lineage with the [Maven goals](../emodel-maven-plugin/README.md)
(`add-version`, `new-migrator`, …) — see the
[Developer On-Ramp](../docs/EModel-Developer-On-Ramp.md). Packaged as a `maven-archetype`; a
post-generation integration test verifies the generated project builds. See the
[Architecture map](../docs/EModel-Architecture.md).
