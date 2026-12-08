# EModel Runtime Integration — Eclipse / OSGi

How an Eclipse plug-in (or RCP app) **loads old-version instances and gets current-version objects**
at runtime. The load-time seam is identical to [Java SE](EModel-Runtime-Integration-SE-Tutorial.md) —
an `UpgradingURIConverter` wrapping the `ResourceSet` — so read §1–§2 there first for *what* upgrade
on load is. This tutorial covers the two things that differ under OSGi:

1. **Model discovery** comes from the **platform extension registry**, not a classpath scan.
2. **The lineage is declared in `plugin.xml`** — the `emodel_migrator` and `emodel_evolution`
   extension points — and the framework tooling maintains those declarations for you.

## 1. Same seam, different bootstrap

The corpus test's `setUp()` and the generated `<Model>Upgrade` facade run the **same code** in both
environments — the environment-awareness lives inside one call:

```java
EModelRegistrySetup.initialize(resourceSet);
```

- **Standalone**: classpath-scans the model's `plugin.xml` contributions and populates the
  ResourceSet's package/resource-factory registries.
- **Eclipse/OSGi**: delegates to `EModelExtensionReader.readAll()`, which reads the `emodel_migrator`
  and `emodel_evolution` extension points from the platform registry. The EMF package and
  resource-factory registries are **already** populated by the platform (from your model bundle's
  `dynamic_package`/`generated_package` and `content_parser` extensions), so the framework only reads
  its own custom registries.

Because that difference is encapsulated, **the facade from the SE tutorial's §3 works unchanged in
Eclipse**:

```java
ResourceSet rs = LibraryUpgrade.upgradingResourceSet();
Library current = (Library) rs.getResource(oldUri, true).getContents().get(0);
```

What you must get right in Eclipse is the **plug-in metadata** the platform reads — dependencies and
the extension declarations — covered next.

## 2. Bundle dependencies

Your model plug-in already requires the EMF bundles. Add the framework runtime bundles to its
`MANIFEST.MF`:

```
Require-Bundle: org.eclipse.emf.ecore,
 com.humanfactor.emf.emodel,
 com.humanfactor.emf.evolutionbuilder
```

Standalone-only bundles (`projectmap.standalone`) are **not** needed in a pure OSGi deployment — the
platform provides the discovery the standalone project-map does. If the same bundle must run both in
Eclipse and headless SE, keep `projectmap.standalone` on the classpath; `EModelRegistrySetup` picks
the right path via `EModelPlugin.IS_ECLIPSE_RUNNING`. Since 2.0 it is also a plain OSGi bundle: it has no
activator and needs neither Eclipse's runtime nor its workspace, so it resolves and starts in any framework,
Equinox or Felix, without Eclipse.

## 3. Declaring the lineage in `plugin.xml`

Two framework extension points make a version and its migrator visible to the platform registry (and
therefore to `EModelExtensionReader.readAll()`):

**Each version's package + resource factory** — standard EMF, one pair per version:

```xml
<extension point="org.eclipse.emf.ecore.dynamic_package">
  <resource location="model/.../Library/2.1.0/library.ecore"
            uri="http://www.humanfactor.com/Library/2.1.0"/>
</extension>
<extension point="org.eclipse.emf.ecore.content_parser">
  <parser class="…library210.util.LibraryResourceFactoryImpl"
          contentTypeIdentifier="http://www.humanfactor.com/Library/2.1.0"/>
</extension>
```

(Use `org.eclipse.emf.ecore.generated_package` for a generated version, `dynamic_package` while a
version is still `.ecore`-only.)

**Each migrator** — the `P.Q.R -> X.Y.Z` step, keyed by its source/target nsURIs:

```xml
<extension point="com.humanfactor.emf.emodel.emodel_migrator">
  <migrator id="com.acme.library_migratorV2_0_0"
            migrator="com.acme.model.migrator.LibraryMigratorV2_0_0"
            source-package-uri="http://www.humanfactor.com/Library/2.0.0"
            target-package-uri="http://www.humanfactor.com/Library/2.1.0"/>
</extension>
```

**The evolution's terminal version** — the newest version the registry-discovered evolution resolves to:

```xml
<extension point="com.humanfactor.emf.emodel.emodel_evolution">
  <resource location="library.evolution" uri="http://www.humanfactor.com/Library/2.1.0"/>
</extension>
```

### Let the tooling maintain it

Hand-editing `plugin.xml` on every version is exactly the drift the framework removes. The scaffolding
goals wire it for you when you pass the file:

```bash
mvn emodel:new-migrator -Demf.modelName=Library \
    -Demf.sourceVersion=2.0.0 -Demf.targetVersion=2.1.0 -Demf.basePackage=com.acme.model \
    -Demf.pluginXml=src/main/resources/plugin.xml
```

That adds the `<migrator>` element and bumps the `emodel_evolution` terminal `uri` atomically, by the
same conventions the migrator class uses (`EvolutionWiringEngine`). `emodel:reconcile-migrator` keeps
an existing declaration in sync, and `emodel:check-lineage` fails the build if the `plugin.xml`
migrator graph and the model directory disagree — so the wiring can't silently rot.

## 4. Installing the converter where the app reads

`<Model>Upgrade.upgradingResourceSet()` gives you a wired set. In a real plug-in you usually want to
upgrade loads through the ResourceSet the app **already** uses — an editor's editing domain, a builder,
a headless job. Wrap that set in place instead of making a new one:

```java
// e.g. in a generated EMF editor, over the editing domain's ResourceSet:
LibraryUpgrade.install(editingDomain.getResourceSet());
```

`install(resourceSet)` runs the §2 wiring (SE tutorial) against your set and calls
`setURIConverter(...)` on it, leaving its factories, load options, and adapters intact. From then on,
every `getResource(uri, true)` through that domain returns current-version objects — the editor opens
a legacy `.library` as if it had always been current.

> **Editors and the command stack.** Upgrade-on-load changes the in-memory model, not the file. If the
> user saves, the file is rewritten in the *current* version — a real (and usually desirable) format
> migration. If you must preserve originals, upgrade into a copy or gate the save. Choose a
> `ValidationPolicy` accordingly: `WARN` to always open, `STRICT` to refuse a bad migration (SE
> tutorial §5).

## 5. Where the evolution comes from

The generated facade builds the evolution from your `<Model>EvolutionBuilder`, which itself
scans the `plugin.xml` contributions — so it works uniformly in Eclipse and SE, and is the
recommended path. If you would rather the platform registry be the single source of truth, an Eclipse
app can instead resolve the registry-declared evolution (populated by the `emodel_evolution`
extension) after `EModelRegistrySetup.initialize()`; the facade's `converter(rs, evolution, policy)`
accepts any `EModelEvolution` you hand it, so either source drops into the same seam.

Either way, an evolution holds one lineage: the versions of one root package, with the packages each version
depends on. Two independent models need two evolutions, and two upgraders and converters (see the
[SE tutorial, §4](EModel-Runtime-Integration-SE-Tutorial.md#4-dependencies-and-model-discovery)).

A builder that scans a model directory (`DynamicEPackageEvolutionBuilder`, `GeneratedEPackageEvolutionBuilder`)
reads a `platform:/plugin` folder through its bundle. Since 1.2.1 it also reads any folder on the file system
inside Eclipse: a `file:` URI, a relative path, or a `platform:/resource` folder of the workspace. Before 1.2.1,
inside Eclipse it read `platform:/plugin` folders only, and logged "Only support platform:/plugin at this time"
for anything else.

Since 1.3.0 it also reads a folder that only a bundle URL reaches, in any OSGi framework, with or without Eclipse:
what `bundle.getEntry("models/")` returns (`bundleentry:`), a bundle class loader's resource URL
(`bundleresource:`), or Felix's `bundle:`. It finds the files through the bundle, in the bundle and its fragments,
and gives them as URLs into it. Cambium's bundle must be started (it activates lazily, on its first class load), as
it looks the bundle up by the ID in the URL.

```java
URL models = FrameworkUtil.getBundle(MyApp.class).getEntry("models/");
VersionedEPackageEvolutionBuilder builder = new DynamicEPackageEvolutionBuilder(URI.createURI(models.toString()),
        new String[] { "library.ecore" });
```

## 6. Checklist

1. `MANIFEST.MF`: `Require-Bundle` the framework runtime bundles (drop `projectmap.standalone` for
   pure OSGi).
2. `plugin.xml`: declare each version's `dynamic_package`/`generated_package` + `content_parser`, each
   `emodel_migrator`, and the `emodel_evolution` terminal uri — via `emodel:new-migrator
   -Demf.pluginXml=…`, not by hand.
3. `mvn emodel:generate-runtime …` → `<Model>Upgrade` (same facade as SE).
4. `LibraryUpgrade.install(editingDomain.getResourceSet())` — upgrade loads where the app reads.
5. `emodel:check-lineage` in the build so `plugin.xml` and the model directory can't drift.
