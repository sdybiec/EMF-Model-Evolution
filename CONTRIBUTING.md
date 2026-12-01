# Contributing to Cambium (EMF Model Evolution)

This guide covers the mechanics of working in the source tree. For *what the framework does* see the
[Developer On-Ramp](docs/EModel-Developer-On-Ramp.md); for *how the code is organized* see the
[Architecture & Module Map](docs/EModel-Architecture.md) and the [Glossary](docs/EModel-Glossary.md).

## Build

**Requires JDK 17 or newer** — the whole reactor compiles with `maven.compiler.release=17`, so Maven
itself must run under a JDK ≥ 17 (check the *Java version* line of `mvn -version`, not just
`java -version`). A too-old JDK fails fast via the maven-enforcer guard.

```bash
mvn clean install                 # Central-only core reactor
mvn -Peclipse-ui install          # + the Eclipse tooling plug-in
mvn -Pemf-compare install         # + the EMF Compare rename detector (needs the p2 mirror)
java tools/ReleaseGate.java       # do the five version surfaces and the changelog agree?
```

`tools/ReleaseGate.java` runs on every CI build and needs nothing but the JDK the build already
requires (`java Foo.java` compiles in memory). It is worth running by hand after any edit to a
version, a feature, the self-hosting target or `CHANGELOG.md` — and after `mvn -Pbump`, which writes
five surfaces but cannot know about a sixth. `--self-test` injects each drift it claims to catch;
`--tag vX.Y.Z` adds the release-day checks. See RELEASING.md.

Run a single module's tests with `mvn -pl <module> test` (e.g. `mvn -pl test test` for the
acceptance harness).

`.mvn/maven.config` makes Maven retry a download that Maven Central refuses for the moment: 8 tries instead of 3,
from 10 s apart, backing off to at most 5 minutes (the resolver retries 429 and 503, and honours `Retry-After`).
A cold build downloads a lot, and Central rate-limits busy addresses, CI runners among them, with 429 Too Many
Requests; without the retries one of those fails the build before it compiles anything.

**CI minutes.** The full build (`ci.yml`: Linux and Windows, JDK 17 and 21) runs only when something it builds or
tests changed. A change to documentation, or to a workflow other than `ci.yml`, runs only the cheap `docs.yml`
check, which also runs the release gate. To skip the build for any other push, put `[skip ci]` in its head commit
message (or in the merge commit's). The *Large models* workflow's weekly schedule stays off while the repository
is private; run it by hand when you need it.

## Running the Eclipse tooling from source (F5)

To launch a runtime Eclipse with the Cambium tooling loaded from this repo — for setting breakpoints
in the wizards, builder, or Lineage view — use the committed self-hosting kit in
[`releng/self-hosting/`](releng/self-hosting): a `cambium.target` target-platform definition (pinned to
the same Eclipse 2025-09 the releng build uses) and a `Cambium Tooling.launch` Eclipse Application
launch. The full walkthrough, including the one-time `mvn -Peclipse-ui install` the launch depends on
and why (the plug-ins build with `maven-bundle-plugin`, not PDE), is in
[Contributor Self-Hosting](docs/EModel-Contributor-Self-Hosting.md).

## Branch & PR conventions

- Do development on a feature branch; do not push directly to the default branch.
- A merged pull request is finished — start follow-up work as a fresh branch off the latest default
  branch rather than reusing merged history.
- Keep changes scoped; update the relevant docs and the module `README.md` alongside code.
- The docs site is built from those same files (`docs/`, the top-level Markdown and every module `README.md`).
  Preview it with `pip install -r tools/docs/requirements.txt` and `mkdocs serve`. The `Docs` check builds it in
  strict mode, so a broken link or `#anchor` fails it, and so does a page missing from the nav: a new module
  `README.md` needs an entry under Modules in `mkdocs.yml`.

## Changing the EModel metamodel

The types in `com.humanfactor.emf.emodel` (`EModelEvolution`, `EModel`, `Migrator`, …) are **EMF-
generated code**. The source of truth is:

```
emodel/model/emodel.ecore
emodel/model/emodel.genmodel
```

**Do not hand-edit the generated `*Impl` classes as the authoritative change.** Instead:

1. Edit `emodel.ecore` (and `emodel.genmodel`) to add/modify the feature.
2. Regenerate:
   ```
   mvn -pl emodel -Pgenerate-model generate-sources
   ```
   EMF JMerge preserves members marked `@generated NOT` (hand-written behavior) while regenerating the
   rest. The output lands under `target/generated-sources/emodel`; adopt the changed files into
   `emodel/src/main/java`.
3. Build and run the tests (`mvn -pl emodel test`, then the `test` harness).

Hand-editing the generated Java without updating the `.ecore`/`.genmodel` leaves the model stale: the
next codegen run reconciles against the old model and silently drops the change. (Adding a feature
touches the interface, the `*Impl`, `EModelPackage`, and `EModelPackageImpl` — regeneration keeps all
four consistent; doing it by hand rarely does.)

Other models (user models, the test corpus) are generated the same way via the
[ModelForge](docs/EMF-Codegen-Maven-Plugin.md) code generator / [Headless Code Generation](docs/Headless-Code-Generation.md).

## Authoring logic goes in `emodel-tools-core`

Scaffolding, diffing, and lineage-check logic lives in the dependency-free
[emodel-tools-core](emodel-tools-core/README.md) so the Maven mojos, the Eclipse wizards, and tests
share one implementation. Add a `*Spec` + `*Scaffold`/`*Engine` there and a thin adapter in
[emodel-maven-plugin](emodel-maven-plugin/README.md) (and, if relevant, the UI). Keep
`emodel-tools-core` free of Maven and Eclipse dependencies — EMF Compare-based logic belongs in
[emodel-tools-compare](emodel-tools-compare/README.md).

## Documentation expectations

- Public extension points and runtime entry points carry class-level Javadoc; each core package has a
  `package-info.java` overview.
- New vocabulary → add it to the [Glossary](docs/EModel-Glossary.md).
- A new module → add a `README.md` and a row in the [Architecture map](docs/EModel-Architecture.md).
- A behavior/perf claim in the docs should be backed by a test (see `ClasspathScanBenchmarkTest` for
  the pattern: report the measurement, assert only the robust invariant).
