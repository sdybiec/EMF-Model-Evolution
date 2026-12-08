# Cambium Versioning & API Compatibility Policy

Cambium follows [Semantic Versioning 2.0.0](https://semver.org) for its **public API**. This document
says what the public API is, what a version bump promises, and how deprecation and the runtime
contracts (threading, trust boundary) work — so downstream projects can depend on Cambium with
confidence.

## Semantic versioning

Given a version `MAJOR.MINOR.PATCH`:

- **MAJOR** — incompatible changes to the public API (a signature removed/changed, behaviour a caller
  relied on changed). Migrating across a major may require code changes.
- **MINOR** — backwards-compatible additions (new API, new optional behaviour). Existing code keeps
  working.
- **PATCH** — backwards-compatible bug fixes only.

`-SNAPSHOT` builds are development builds and carry no compatibility guarantee. The version is a single
source of truth (`release.version` in the root POM); bump it with
`mvn -N -Pbump -Dnewversion=X.Y.Z validate`.

## What is "public API"

Compatibility guarantees apply to the packages below. Everything else — in particular any `*.impl`
package, `*.plugin` (Eclipse glue), the concrete `*.registry` classes, and the package-scanner
internals — is **internal** and may change in any release.

**Stable public API** (semver-guaranteed):

| Package | What it is |
|---|---|
| `com.humanfactor.emf.upgrade` | Runtime entry points: `VersionIdentifier`, `UpgradingURIConverter`, `IModelUpgrader`, `ContentTypeStatus`, `NewerVersionException`, `ModelEvolutionException`, `ValidationPolicy`, `BatchUpgrader`, `BatchUpgradeConfigurer`, `BatchUpgradeReport`, `BatchUpgradeCli`, `SingleUpgradeCli`, `MigrationMetrics`, `MigrationValidator`, `SecureXml` |
| `com.humanfactor.emf.emodel` | The EMF model and core interfaces: `EModel`, `EModelEvolution`, `Migrator`, `VersionedEPackageDescriptor`, `EModelFactory`, the `*.Registry` interfaces (the `*.impl` subpackage is internal) |
| `com.humanfactor.emf.emodel.upgrade`, `.copier`, `.contenthandler` | Migration-authoring API: `EModelEvolutionModelUpgrader`, `NameMatchingVersionCopier`, `CopierMigrator`, `VersionExtractorContentHandler` and its subclasses |
| `com.humanfactor.emf.emodel.evolutionbuilder` | Evolution-builder base: `BaseEvolutionBuilder`, `AbstractEvolutionBuilder`, `IEvolutionBuilder`, `EModelEvolutionBuilderFactory`, `ModelDirectoryEPackageEvolutionBuilderFactory` |
| `com.humanfactor.emf.emodel.packageevolution.factory`, `.metadataextractor`, `.directory` | Package-evolution factory API used when authoring builders: `MetadataExtractor`, `BaseMetadataExtractor`, `URISegmentMetadataExtractor`, `EPackageEvolutionBuilderFactory`, the factory exceptions |
| `com.humanfactor.emf.util.projectmap.standalone` | The standalone bootstrap entry point `EModelRegistrySetup` (the scanner internals in this package are not API) |
| `com.humanfactor.emf.emodel.epackage.util.EModelEvolutionResourceSet` | The resource set that loads given versions of an evolution as they are (stable since 1.1.0; the rest of its package is provisional) |
| `com.humanfactor.emf.emodel.partitioning` | Out-of-core migration (`emodel-partitioning`, since 1.1.0): `PartitionedMigrationDriver`, `PartitionVerifier`, `ModelPartitioner`, `DirectorySwap`, the neighbour readers, `PartitionedUpgradeCli` |

**Provisional API** (public but may evolve in a minor; changes will be noted in the changelog):
`com.humanfactor.emf.emodel.util` (`EMFModelUtil`), `com.humanfactor.emf.emodel.epackage.util`
(`ReflectiveEMFUtils`, `ModelUtils`).

**Separate stability tracks** (not part of the runtime API surface): `emodel-tools-core` (the
build-time authoring engines behind the Maven goals) and `com.humanfactor.emf.emodel.ui` (the Eclipse
tooling). These are developed against their own tests and the Maven-goal / wizard contracts, not
guaranteed at the Java-signature level.

## OSGi package versions

Every released bundle exports each package at its own version, which follows the package's API, not the
bundle's: a backwards-compatible addition moves it by a minor, a break by a major, and a release that does
not touch a package leaves its version alone. An OSGi consumer imports what it uses with a range such as
`[1.1,2)`.

- The versions are set in each module's `pom.xml`.
- Each released bundle's build runs a bnd baseline against the last release, which fails when a package's API
  changed and its version did not. The check is in the root POM; a module turns it on with
  `<baseline.skip>false</baseline.skip>`.
- `com.humanfactor.emf.emodel.impl` is exported for EMF and Eclipse tooling, but marked `x-internal:=true`:
  its version promises nothing. No public or protected signature outside it names a class in it, so no API
  needs it; `ApiImplBoundaryTest` (emodel) checks every class, and the OSGi check that no other Cambium bundle
  imports it. The one exception, `CopierMigratorOrig`, which extended `MigratorImpl`, was deprecated in 1.3.0
  and removed in 2.0.
- `emodel-tools-core` is on its own stability track (below), but its package versions still record every
  change: a break in one of its packages moves that package's major version, though not Cambium's.
- `com.humanfactor.emf.emodel.ui` exports no packages. `emodel-partitioning` is a bundle since 1.2.0, and its
  package's version starts at 1.2.0.

`org.eclipse.emf.codegen.ecore.genmodel`, `org.osgi.framework` and `org.eclipse.core.runtime` are optional
imports. An application that builds its evolution from `.ecore` files, or names its generated classes in the
descriptors, needs none of them; the code that reads a `.genmodel` or looks into an installed bundle says so
when its dependency is missing.

## Deprecation

API is removed only in a MAJOR release, and only after being `@Deprecated` (with a `@deprecated`
javadoc pointing to the replacement) for at least one MINOR release. Deprecations are listed in the
changelog under *Deprecated*.

## Runtime contracts

Two behavioural contracts are part of the public API and will not silently change:

- **Threading / isolation.** A single upgrade is confined to the `EModelEvolution` + `ResourceSet` +
  `UpgradingURIConverter` it is given, so independent lineages can be upgraded concurrently in one JVM
  without cross-talk. The *global discovery registries* (`EModelEvolution.Registry`,
  `IMigrator.Registry`) are concurrency-safe for reads/registration. For multi-tenant use, build each
  lineage its own evolution + resource set + converter (the facade pattern the examples use) rather
  than sharing one through the global registry.
- **Trust boundary.** Model instance files are treated as **untrusted input**: all instance parsing is
  hardened against XXE and entity expansion (`SecureXml`). A well-formed XMI instance has no DOCTYPE;
  an instance carrying one is rejected rather than processed.

## EMF / JDK baseline

Cambium compiles and runs on **JDK 17+** (enforced at build time) against the EMF versions pinned in
the root POM (`emf.*.version` properties). A change to the minimum JDK or the EMF baseline is a MINOR
(if additive/compatible) or MAJOR (if it forces consumer changes) event and is called out in the
changelog. CI builds the reactor on the supported JDK matrix (see `.github/workflows/ci.yml`).

## Release process

See [`RELEASING.md`](../RELEASING.md).
