# test.model.library — the Library model bundle

The compiled **Library** (and nested **Person**) EMF model used by the corpus: the `.ecore` /
`.genmodel` and the generated Java packages that the *generated*-descriptor code paths resolve
against (as opposed to the *dynamic*, `.ecore`-only versions carried in
[test.model](../test.model/README.md)).

- `src/main/resources/model/library.ecore`, `library.genmodel`, `person.ecore` — the model.
- The generated `LibraryPackage`/`PersonPackage` and friends.

Having the Library available both as a compiled bundle here and as versioned `.ecore`s in `test.model`
is what lets the harness exercise generated-vs-dynamic resolution side by side. Packaged as an OSGi
bundle. See the [Architecture map](../docs/EModel-Architecture.md).
