# Phase 1 — Implementation Notes

Implements **Phase 1 (Metamodel foundation)** of the
[EModel Framework Specification](./EModel-Framework-Specification.md):

1. Finalized `emodel.ecore` + `emodel.genmodel` (under `model/`).
2. `VersionIdentifier` + exceptions.
3. Generated-style EModel model code (interfaces + impls + factory + package).
4. Phase-1 operation bodies: `mostRecentEModelVersion`, `findEModel(versionId)`,
   `findEModel(contentType)`, `EModelEvolution.findEPackageDescriptor(...)`,
   `EPackageEvolution.findEPackageDescriptor(...)`.

## Build & test

```bash
mvn test
```

Requires JDK 11+ and Maven; EMF (2.35.0) is pulled from Maven Central.
16 tests pass, including an XMI round-trip that exercises the reflective layer,
datatype conversion, and cross-reference resolution.

## Layout

| Path | Contents |
|------|----------|
| `model/emodel.ecore`, `model/emodel.genmodel` | Finalized metamodel + generation config |
| `src/main/java/com/humanfactor/emf/upgrade/` | `VersionIdentifier`, `VersionException`, `ModelEvolutionException` |
| `src/main/java/com/humanfactor/emf/emodel/` | Model interfaces, enums, `EModelFactory`, `EModelPackage` |
| `src/main/java/com/humanfactor/emf/emodel/impl/` | Implementation classes, factory impl, package impl |
| `src/main/java/.../epackage/util/`, `.../packageevolution/factory/` | Exception types |
| `src/test/java/...` | JUnit 5 tests |

## Scope decisions (Phase 1)

These keep Phase 1 self-contained and buildable; later phases fill the gaps.

- **Build system:** Maven (portable and verifiable), not Eclipse/Tycho. Java 11 target.
- **Model code hand-generated:** faithful to EMF's generated output — full reflective
  structural-feature machinery (`eGet`/`eSet`/`eUnset`/`eIsSet`, package init,
  bidirectional-reference wiring) so instances serialize to/from XMI.
  > A reproducible **headless EMF generator** is now wired to the authoritative
  > `model/emodel.genmodel` — run `mvn -Pgenerate-model process-classes`. See
  > [Headless-Code-Generation.md](./Headless-Code-Generation.md). The hand-written
  > code should be treated as a stopgap and migrated to generator output.
- **Operations as Java methods:** metamodel `EOperation`s are exposed as plain Java
  methods (the framework always calls them directly, never via `eInvoke`), so the
  reflective `eInvoke` / `EOperation` metadata is omitted (`operationReflection="false"`).
- **Later-phase members are stubbed:**
  - Operations (`loadEPackage`, `migrate`, `getRootEPackage`, `getLoadOptions`)
    throw `UnsupportedOperationException` with a `TODO Phase N` marker.
  - Derived attributes not needed yet (`valueObject`, `packageImplClassName`,
    `resourceFactoryClassName`) return `null` (safe under reflective/serialization
    access) with a `TODO`.
  - `NamespaceURIFormatter.formatURI` **is** implemented (used by tests).
- **`VersionIdentifier` messages inlined:** the original looked up strings via an
  Eclipse plug-in resource bundle; here messages are inlined so the type is
  self-contained. All comparison/parse semantics are preserved
  (`isGreaterThan` drives the upgrade loop).
- **Registries:** `EModelPackage` registers only into `EPackage.Registry.INSTANCE`
  for its own metamodel; the framework's isolation of *instance* package/factory
  registries is a later-phase concern (Phase 2/5).
