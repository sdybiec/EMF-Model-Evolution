# EModel Runtime Integration — Java SE

How an application **loads old-version instances and gets current-version objects** at runtime, in
plain Java SE (no OSGi). Assumes you already have an evolving model — versions and migrators — built
with the design-time flow ([Tutorial](EModel-Tutorial.md), [On-Ramp](EModel-Developer-On-Ramp.md)).
This is the *read side*: your users have `.library` files written by older versions of the app, and
you want `resourceSet.getResource(uri, true)` to return the newest version, migrated on the fly.

The [Eclipse variant](EModel-Runtime-Integration-Eclipse-Tutorial.md) covers the OSGi/plug-in case.

## 1. What "upgrade on load" actually is

EMF loads a resource through its `ResourceSet`'s **`URIConverter`** — everything a resource reads
comes through `URIConverter.createInputStream(uri)`. The framework's `UpgradingURIConverter` wraps
that one seam: when it opens an instance it (1) detects the instance's version, (2) runs the migrator
chain from that version up to the terminal version, and (3) hands EMF the *migrated* bytes. The
resource EMF actually parses is already current — nothing downstream knows a migration happened.

```mermaid
flowchart LR
  A["getResource(oldUri, true)"] --> B["UpgradingURIConverter.createInputStream"]
  B --> C["detect version<br/>(content handler)"]
  C --> D["EModelEvolutionModelUpgrader<br/>run migrator chain → terminal"]
  D --> E["migrated bytes"] --> F["EMF parses → current-version EObject"]
```

So runtime integration is exactly: **build the evolution, wrap the ResourceSet's URIConverter.** Four
things have to be in place before that wrap works:

| Requirement | Why | Supplied by |
|---|---|---|
| The migrator/evolution registries populated | the upgrader resolves the chain from them | `EModelRegistrySetup.initialize(resourceSet)` |
| Every version's `EPackage` + resource factory registered | so each intermediate version can be read/written | the registration loop (§2) |
| A **version extractor** content handler | to read a version out of each instance file | `…contenthandler.*VersionExtractorContentHandler` |
| The `UpgradingURIConverter` installed on the set | the actual seam | `resourceSet.setURIConverter(…)` |

## 2. The raw seam, by hand

This is the whole thing, and it is worth writing once by hand so the generated facade in §3 is not a
black box. It mirrors the corpus's `ModelVersionUpgradeTest.setUp()` and `LibraryBatchUpgradeConfigurer`
— the tested reference wiring.

```java
ResourceSet resourceSet = new ResourceSetImpl();

// (a) Populate the EModel registries. In SE this is a classpath scan of the model's
//     plugin.xml contributions (the same ones Eclipse reads); it also registers the
//     compiled generated EPackages so descriptors resolve to them.
EModelRegistrySetup.initialize(resourceSet);

// (b) Build the evolution — the lineage of versions + the migrators between them —
//     from your generated builder (see the archetype's <Model>EvolutionBuilder).
EModelEvolution evolution =
        new EModelEvolutionBuilderFactory(new LibraryEvolutionBuilder()).createEModelEvolution();

// (c) Register each version's dependent EPackages and its resource factory, on the set
//     AND on the global registry (throwaway ResourceSets deep in the migration pipeline
//     fall back to the global one, which nothing else populates in standalone mode).
for (EModel model : evolution.getModels()) {
    for (VersionedEPackageDescriptor d : model.getDependentEPackages()) {
        resourceSet.getPackageRegistry().put(d.getNsURI(), d);
    }
    ResourceDescriptor rd = model.getResourceDescriptor();
    resourceSet.getResourceFactoryRegistry().getContentTypeToFactoryMap()
            .put(rd.getContentType(), rd.getFactoryDescriptor());
    Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap()
            .put(rd.getContentType(), rd.getFactoryDescriptor());
}

// (d) The upgrader + the converter that wraps the set's seam.
EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(evolution);
upgrader.setResourceSet(resourceSet);
upgrader.setValidationPolicy(ValidationPolicy.WARN);   // or STRICT to fail on invalid output
UpgradingURIConverter converter = new UpgradingURIConverter((IModelUpgrader) upgrader);

// (e) Teach the converter how a version is stamped in each instance file. The namespace
//     extractor reads it from the root element's nsURI (…/Library/2.1.0 -> 2.1.0).
Pattern ns = Pattern.compile("http://www.humanfactor.com/Library/\\d+\\.\\d+\\.\\d+$");
converter.getContentHandlers().add(new NamespaceVersionExtractorContentHandler(
        null, new String[] { "library" }, RootXMLContentHandlerImpl.XMI_KIND,
        ns, null, "\\d+\\.\\d+\\.\\d+"));

// (f) Install it. From here, ordinary EMF loads upgrade transparently.
resourceSet.setURIConverter(converter);
```

Now a normal load returns current-version objects:

```java
Resource r = resourceSet.getResource(URI.createFileURI("old/gutenberg.library"), true);
Library current = (Library) r.getContents().get(0);   // migrated to the terminal version
```

### Version extractors — pick the one that matches your instances

The version has to be recoverable from the *instance file* before any package is loaded. Choose the
handler that matches how your instances carry it (all in
`com.humanfactor.emf.emodel.upgrade.contenthandler`):

- **`NamespaceVersionExtractorContentHandler`** — the version is the last segment of the root
  element's nsURI (`…/Library/2.1.0`). The common case for framework-managed models.
- **`SingleAttributeVersionExtractorContentHandler`** / **`MultipleAttributeVersionExtractorContentHandler`**
  — the version is in a root attribute (`version="2.1.0"`) or split across attributes
  (`release`/`modification`).
- **`EvolutionVersionExtractorContentHandler`** — resolves the version by looking the instance's
  root nsURI up in the evolution's declared descriptors. This is the one to use for a **brown-field
  baseline** whose nsURI is *version-free* (`http://acme.com/foo`, no version segment to parse) — see
  the [Brown-field spec](EModel-Brownfield-Adoption-Spec.md). The generated facade uses this handler.

You can add more than one; the converter tries each.

## 3. The generated facade — `<Model>Upgrade`

Writing §2 once is instructive; regenerating it by hand every time the lineage grows is not. The
`emodel:generate-runtime` goal emits that wiring as a thin, regenerable facade so the application
sees a few calls instead of the whole seam:

```bash
mvn com.humanfactor.emf:emodel-maven-plugin:generate-runtime \
    -Demf.livingEcore=src/main/resources/model/library.ecore \
    -Demf.livingGenmodel=src/main/resources/model/library.genmodel
```

It detects the model (nsURI, file extension, model name, base package, and the
`<basePackage>.builder.<Model>EvolutionBuilder`) and writes two classes into `<basePackage>.runtime`:

- **`<Model>Upgrade`** — the facade. Its `install()` is exactly §2 (a)–(f); it uses the
  `EvolutionVersionExtractorContentHandler` (nsURI→version from the evolution's descriptors), which is
  correct for both versioned and version-free baseline nsURIs.
- **`<Model>BatchUpgradeConfigurer`** — the hook `emodel:batch-upgrade` / `BatchUpgradeCli` loads to
  bulk-migrate a directory, reusing the same converter.

The application then reads:

```java
ResourceSet rs = LibraryUpgrade.upgradingResourceSet();          // fully wired, one call
Library current = (Library) rs.getResource(oldUri, true).getContents().get(0);
```

or wraps a `ResourceSet` it already built (its own factories, options, and adapters intact):

```java
LibraryUpgrade.install(myResourceSet);                            // WARN policy
LibraryUpgrade.install(myResourceSet, ValidationPolicy.STRICT);   // fail on invalid migration output
```

The facade **defaults** the seam; it does not hide it. `LibraryUpgrade.converter(rs, evolution, policy)`
and `LibraryUpgrade.evolution()` are public, so anything you would have hand-tuned in §2 stays reachable.
Regenerate it (or just re-run the goal with `-Demf.overwrite=true`) whenever you add a version — it is
generated code, not something to maintain by hand.

### Re-emitting a portable `<model>.evolution` resource

If you declare an `emodel_evolution` `<resource location="library.evolution" …>` in `plugin.xml`, that
`.evolution` file is a serialized snapshot of the lineage. Built by scanning, a live evolution carries
**machine-specific** URIs (`archive:file:/…/.m2/…!/model/…`), so a snapshot dumped naïvely won't resolve
elsewhere. The facade exposes a re-emit that rewrites those to portable `platform:/plugin/<project>/…`:

```java
LibraryUpgrade.writeEvolutionResource("src/main/resources/library.evolution");
```

Run it after `add-version` / `freeze-and-bump` so the committed `.evolution` stays valid on any
machine. The scaffolding goals update `plugin.xml` (new `<migrator>`, bumped terminal `<resource
uri>`) but do **not** rewrite the `.evolution` file itself — this step does. Rather than a hand-rolled
`main`, use the Maven goal (or the Eclipse **Write Evolution Resource** action), which invokes the
facade on your project's runtime classpath:

```
mvn com.humanfactor.emf:emodel-maven-plugin:write-evolution \
    -Demf.modelName=Library -Demf.basePackage=com.acme.model \
    -Demf.output=src/main/resources/library.evolution
```

Guard it in CI with `emodel:check-evolution` (or the Eclipse builder's `evolution-resource` marker),
which compares the committed snapshot against the on-disk lineage **both ways** — so read-mode never
upgrades against a snapshot that has fallen behind (a **missing** version) or run ahead (an **orphan**
version whose Ecore is gone), and never trusts an authored content handler that matches nothing (a
**dangling** overlay handler):

```
mvn com.humanfactor.emf:emodel-maven-plugin:check-evolution \
    -Demf.modelName=Library -Demf.evolution=src/main/resources/library.evolution \
    -Demf.modelDirectory=src/main/resources/model \
    -Demf.failOnStale=true -Demf.failOnOverlayDrift=true
```

`emf.failOnStale` gates structural drift (missing or orphan versions); `emf.failOnOverlayDrift` gates
overlay drift (a dangling content handler).

### Optional: read the `.evolution` file instead of scanning the classpath

By default the facade builds the lineage by **scanning** `java.class.path` for `plugin.xml`
contributions — O(number of bundles), which can be slow with a large classpath. As an opt-in, point
the facade at the re-emitted resource and it builds the lineage by **reading** it instead:

```
java -Dcom.acme.model.evolution.resource=model/library.evolution  …
```

(the property name is `<basePackage>.evolution.resource`, exposed as
`LibraryUpgrade.EVOLUTION_RESOURCE_PROPERTY`.) In this mode `install()` skips the full classpath scan:
`ResourceEvolutionSource` deserializes the lineage and resolves each package's ecore via the class
loader (one lookup per file, not a jar walk). Generated packages resolve by class name.

The migrator *implementation* classes are also read from the file: `writeEvolutionResource(...)` records
each step's migrator class name (a `migratorClassName` attribute on the metamodel's `Migrator`), and
read-mode instantiates each by `Class.forName` — **no migrator scan at all**. A file re-emitted before
that attribute existed carries no class names; read-mode detects this (`ResourceEvolutionSource
.needsMigratorScan(...)`) and falls back to a narrow scan of the single migrator package
(`<basePackage>.migrator`) — never the whole classpath. Regenerate the resource to drop even that.

**Why it's faster on a big classpath.** The default scan opens every jar to look for a `plugin.xml`
and SAX-parses each it finds — so its cost grows with the number of bundles, while reading the
`.evolution` is independent of the classpath. `ClasspathScanBenchmarkTest` (in the `test` module)
measures exactly this: it times a fresh classpath scan over N synthetic OSGi bundles against a
`.evolution` read at N = 50 → 400. A representative run:

```
bundles      scan (ms)      read (ms)
50           10.1           6.9
100          21.1           6.2
200          25.7           4.9
400          59.9           4.0
```

Scan cost climbs roughly linearly with the bundle count; read cost stays flat. (Absolute numbers are
host-dependent; the *shapes* — O(bundles) vs O(1) — are the point. The scan here is timed over the
synthetic bundles alone, so it understates a real app, which re-pays the base-classpath scan every
time too.) Run it with `mvn -pl test test -Dtest=ClasspathScanBenchmarkTest`
(`-Demodel.benchmark.pad=<N>` to change the top bundle count).

**Caveats.** The resource is a snapshot: **regenerate it** with `writeEvolutionResource(...)` on every
version bump, or read-mode sees a stale lineage. Leave the property unset to keep the default scan
behavior, unchanged.

### Brown-field Strategy B: bridging a re-versioned nsURI

If you adopted the framework by **re-versioning** your nsURI (`emodel:adopt
-Demf.nsUriStrategy=reversion` — `http://acme.com/foo` → `http://acme.com/foo/1.0.0`; see the
[brown-field spec](EModel-Brownfield-Adoption-Spec.md)), instances written *before* the change still
carry the old nsURI. Pass that legacy nsURI when generating the facade:

```bash
mvn emodel:generate-runtime -Demf.livingEcore=… -Demf.legacyNsUri=http://acme.com/foo=1.0.0
```

The facade then declares it in `LEGACY_NS_URIS` and, at wire time, **aliases** the old nsURI to the
1.0.0 package (so old instances parse) and feeds it to the version extractor (so they are detected and
upgraded). No application code changes — legacy files keep loading, and everything written from now on
uses the conventional versioned identity. (Strategy A — keeping the nsURI — needs no bridge; its
version-free nsURI is already the 1.0.0 package's own, which the facade handles by default.)

## 4. Dependencies and model discovery

Add the framework runtime to the application's `pom.xml` (alongside the EMF runtime you already have):

```xml
<dependency><groupId>com.humanfactor.emf</groupId><artifactId>emodel</artifactId></dependency>
<dependency><groupId>com.humanfactor.emf</groupId><artifactId>evolutionbuilder</artifactId></dependency>
<dependency><groupId>com.humanfactor.emf</groupId><artifactId>projectmap.standalone</artifactId></dependency>
```

**Model discovery is the one SE-specific gotcha.** `EModelRegistrySetup.initialize` and the evolution
builder find each version by a **classpath scan** of the project(s) named in the builder's
`getProjectNames()` (the archetype defaults it to the model's own artifactId). So at runtime the
model's `.ecore`/`.genmodel` resources, its generated classes, and its `plugin.xml` contributions must
be **on the classpath** — normally automatic, since they ship in the model artifact the app already
depends on. If a version's package will not resolve, that is almost always a missing model resource on
the runtime classpath, not a wiring bug.

**One lineage per evolution, and per upgrader.** An `EModelEvolution` holds the versions of **one** root
package; each version's `EModel` carries the packages that version depends on. Two independent packages in one
evolution give it two lineages, and "what is the newest version?" then has two answers: before 2.0 the upgrader
gave the newest of either, so `getMostRecentContentType()`, `needsUpgrade`, `classify` and the converter's
default target were wrong for one of them. An application with two models builds an evolution, an upgrader and
a converter for each, one per root package.

What an upgrader does when it is given an evolution with more than one lineage is its policy,
`EModelEvolutionModelUpgrader.Lineages` (since 1.3.0), passed to the constructor:

- **`PER_LINEAGE`**, the default since 2.0: it answers each question within the lineage of the model it is
  about. `needsUpgrade`, `classify`, the number of upgrades, an upgrade's default target and the converter's
  default target are the newest version of the document's own lineage, `getMostRecentContentType(String
  contentType)` says which, and an upgrade from one lineage to another is refused.
  `getMostRecentContentType()`, which is about no model in particular, has no one answer and throws
  `IllegalStateException`.
- **`REFUSE`**: the constructor throws `IllegalArgumentException`, naming them. Use it to make the rule a check.
- **`WARN`**, the 1.x default: it logs a warning naming the lineages, and answers with the newest version of
  any of them. Ask for it to keep 1.x's answers.

```java
IModelUpgrader upgrader = new EModelEvolutionModelUpgrader(evolution, Lineages.REFUSE);
```

With one lineage, as recommended, every policy answers alike.

## 5. Choosing a validation policy

`ValidationPolicy` decides what happens when a migration produces an invalid model:

- **`WARN`** (facade default) — log and keep going. Right for interactive load, where a slightly
  non-conformant legacy instance is better opened than refused.
- **`STRICT`** — treat invalid output as a failure. Right for batch upgrades and tests, where you want
  a bad migration to surface as an isolated, inspectable failure rather than a silently-written bad
  file. `emodel:batch-upgrade --strict` selects it.

## 6. Bulk-upgrading files on disk

Beyond load-time upgrade, `emodel:batch-upgrade` rewrites a directory of instances to the terminal
version through the same converter — a migration job, not a load. It loads your
`<Model>BatchUpgradeConfigurer` off the project's runtime classpath:

```bash
mvn com.humanfactor.emf:emodel-maven-plugin:batch-upgrade \
    -Demf.configurer=com.acme.model.runtime.LibraryBatchUpgradeConfigurer \
    -Demf.inputDir=data/old -Demf.outputDir=data/upgraded -Demf.ext=library --strict
```

Failures are isolated per file: one corrupt instance is reported, the rest still upgrade. This is the
same `BatchUpgrader` the corpus's `testBatchUpgradeIsolatesFailures` exercises.

## 7. Checklist

1. `mvn emodel:generate-runtime …` → `<Model>Upgrade` + `<Model>BatchUpgradeConfigurer`.
2. Add the three runtime deps; make sure the model artifact (resources + generated classes) is on the
   runtime classpath.
3. Load through `<Model>Upgrade.upgradingResourceSet()` (or `install()` your own set).
4. Pick a `ValidationPolicy` — `WARN` for load, `STRICT` for batch/tests.
5. Regenerate the facade whenever you add a version.
6. One evolution, and one upgrader, per root package (§4).
