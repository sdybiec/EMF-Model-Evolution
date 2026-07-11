# test.model — the versioned Library corpus

The test fixtures the [acceptance harness](../test/README.md) runs against: the Library model's full
version history plus real instance data. Not shipped.

- `src/main/resources/model/www.humanfactor.com/Library/<version>/` — the `.ecore` (and, for dynamic
  versions, no generated Java) for each Library version in the lineage.
- `src/main/resources/model/www.humanfactor.com/Person/<version>/` — the nested Person package
  versions a Library version depends on.
- `src/main/resources/gutenberg-book-data/` — source data for generating realistic instances.
- The per-step migrators (`…manager.test.migrator`) and known-good target instances the harness
  content-verifies against.

This corpus intentionally covers hard cases (dynamic vs generated packages, nested packages,
merges/renames) so the framework is exercised, not just demonstrated. The compiled Library packages
live in [test.model.library](../test.model.library/README.md). Packaged as an OSGi bundle. See the
[Architecture map](../docs/EModel-Architecture.md).
