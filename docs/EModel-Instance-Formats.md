# Instance formats (XMI, binary, JSON, …)

The migration engine works on EMF `EObject`s, not bytes — the copier chain that upgrades an instance one
version at a time never looks at the serialization. Serialization enters at only two seams: **loading** the
source instance and **saving** the result. So a migration is format-agnostic as long as those two seams use a
format EMF can read/write.

## The two entry points

**Stream / XMI (the default, auto-detecting).** `EModelEvolutionModelUpgrader.upgradeModel(InputStream, …)` —
driven by `UpgradingURIConverter`, the batch/single CLIs, and the generated `<Model>Upgrade` facade — reads
the source **bytes**, detects the version with the framework's content handlers, upgrades, and writes the
result. The version detectors (`VersionExtractorContentHandler` and friends) parse the instance as **XML**,
so this path is bound to XMI/XML instances. This is what almost every adopter uses.

**Object-level (format-agnostic).** `EModelEvolutionModelUpgrader.upgrade(EObject source, EModel sourceEModel,
EModel targetEModel, Monitor)` takes an already-loaded object and returns the upgraded object. Loading and
saving are the caller's — done with whatever `Resource.Factory` they choose — so the same migration runs over
**any** EMF-supported serialization:

- **XMI/XML** — `XMIResourceImpl` (the default);
- **binary** — `BinaryResourceImpl` (native EMF, no extra dependency), demonstrated by
  `MultiFormatUpgradeTest`;
- **JSON** — an EMF-JSON `Resource.Factory` (e.g. `emfjson-jackson`) added by the application;
- a **custom** `Resource.Factory`.

Post-migration validation (per the configured `ValidationPolicy`) and per-run metrics
(`getLastRunMetrics()`) apply on this path exactly as on the stream path.

## Recipe: upgrade a non-XMI instance

```java
EModelEvolutionModelUpgrader upgrader =
        (EModelEvolutionModelUpgrader) converter.getModelUpgrader();

// 1. Load with your chosen factory (here: EMF binary).
ResourceSet rs = new ResourceSetImpl();
rs.getPackageRegistry().put(sourcePackage.getNsURI(), sourcePackage);
Resource in = new BinaryResourceImpl(URI.createURI("instance.bin"));
rs.getResources().add(in);
in.load(bytes, null);
EObject root = in.getContents().get(0);

// 2. Upgrade (version identified from the loaded object's nsURI).
EModel source = upgrader.findEModelForInstance(root);
EModel target = upgrader.getMostRecentEModel();
EObject upgraded = upgrader.upgrade(root, source, target, new BasicMonitor());

// 3. Save with your chosen factory.
Resource out = new BinaryResourceImpl(URI.createURI("instance.bin"));
out.getContents().add(upgraded);
out.save(outputStream, null);
```

`findEModelForInstance(root)` resolves the source version from the loaded object's root-package nsURI — the
byte-peeking version detection the stream path uses is XML-only, so for a non-XMI instance the source version
comes from the loaded object instead. A detached root (one built or copied in memory rather than loaded) is
tolerated — `upgrade(…)` gives it a holder resource so the copier's id-copy step still works.

## Limits / follow-ups

- **Auto-detection is XML-only.** A non-XMI instance cannot be version-detected from its bytes by the stream
  path; use the object-level entry point (above), which identifies the version from the loaded object.
- **Batch over non-XMI** is not wired into `BatchUpgradeCli` yet (it uses the XML stream path); an application
  can loop the object-level entry point with its own factory. Composing this with the large-model/streaming
  work (PR-6) is the natural next step.
