# emodel-archetype — getting-started project generator

A Maven archetype that scaffolds a ready-to-build EModel project.

```
mvn archetype:generate -DarchetypeGroupId=com.humanfactor.emf \
    -DarchetypeArtifactId=emodel-archetype
```

By default (`example=true`) it generates a **worked, runnable reactor**:

- a parent aggregator (`pom.xml`),
- a **`model/`** OSGi bundle — two versions of a concrete model (`v1` plus an additive `v1.1.0`
  that adds `Item.quantity`), the version copier and step migrator, and the `plugin.xml` runtime
  wiring, and
- a **`consumer/`** module whose `Consume<Model>Test` persists a `v1` instance and reads it back
  through an `UpgradingURIConverter`, asserting it arrives upgraded — the last-mile lesson in how to
  *consume* an evolvable model.

`mvn verify` on the generated reactor builds the model bundle and runs that round-trip. Pass
`-Dexample=false` for a plain single-module model project instead (a first `.ecore`, the copier and
builder, and the EModel-managed build) with no consumer.

The archetype's own templates are only a throwaway stub: an `archetype-post-generate.groovy` hook
resolves `emodel-tools-core` and regenerates the whole project through **`ProjectScaffold`** — the
same JDK engine the Eclipse *New EModel Project* wizard uses — so the layout has a single source of
truth and the CLI and IDE on-ramps never drift.

From there, grow the lineage with the [Maven goals](../emodel-maven-plugin/README.md)
(`add-version`, `new-migrator`, …) — see the
[Developer On-Ramp](../docs/EModel-Developer-On-Ramp.md). Packaged as a `maven-archetype`; a
post-generation integration test (`mvn -Parchetype-it -pl emodel-archetype verify`) generates the
example reactor and runs its consumer round-trip, and generates and validates a split reactor. CI runs it on
every build. Its fixtures (`src/test/resources/projects/*/archetype.properties`) must state every required
property, defaults included: the integration test does not fall back to `archetype-metadata.xml`'s defaults.

Locally, the IT is **opt-in** and **skipped by default** — it spawns a nested Maven build that needs a real
`maven.home`, which an embedded/daemon Maven (m2e, an IDE-launched build, or `mvnd`) doesn't provide
(`maven.home` is the sentinel `EMBEDDED`, and the IT fails). So the default reactor stays portable;
run the IT from a real Maven CLI with `mvn -Parchetype-it -pl emodel-archetype verify` (or
`-Darchetype.test.skip=false`). See the [Architecture map](../docs/EModel-Architecture.md).
