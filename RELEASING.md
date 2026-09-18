# Releasing Cambium

The release process for both channels Cambium ships on: **Maven artifacts** (the runtime + tooling
jars) and the **p2 update site** (the Eclipse feature). Versioning and the compatibility contract are
defined in [`docs/EModel-Versioning-and-API-Policy.md`](docs/EModel-Versioning-and-API-Policy.md).

The version is a single source of truth (`release.version` in the root POM); every module is
`${revision}` and flatten-maven-plugin resolves it in the deployed POMs. Dev builds are
`X.Y.Z-SNAPSHOT`; the `release` profile drops the `-SNAPSHOT`.

## One-time prerequisites

- **JDK 17+** (the build enforces it).
- **Credentials in `~/.m2/settings.xml`**, never in the POM:
  - a `<server>` whose `<id>` matches `publish.releases.id` / `publish.snapshots.id` (default `ossrh`)
    with your repository username/token;
  - a published **GPG key** and its passphrase (`<gpg.passphrase>` in an active profile, or
    `-Dgpg.passphrase=…`) — Maven Central requires signed artifacts.
- For Maven Central: an account with the **`com.humanfactor.emf` group** verified (domain ownership).
  For a private Nexus/Artifactory instead, override `publish.releases.url` / `publish.snapshots.url`
  (and the ids) — no GPG needed there.

## Cut a release

1. **Green main.** `mvn clean verify` passes (including `examples/`).
2. **Bump the version.** `mvn -N -Pbump -Dnewversion=X.Y.Z validate` — updates `release.version` in the
   root and releng POMs and the two Tycho targets in lockstep. Pick the number per semver (see the
   policy): breaking API → MAJOR, additions → MINOR, fixes → PATCH.
3. **Update the changelog.** In `CHANGELOG.md`, rename `[Unreleased]` to `[X.Y.Z] — <date>`, add a fresh
   empty `[Unreleased]`, and fix the compare/tag links at the bottom.
4. **Commit & tag.** `git commit -am "Release X.Y.Z"` then `git tag -a vX.Y.Z -m "Cambium X.Y.Z"`.
5. **Build the release.** `mvn -Prelease clean verify` — the reactor becomes `X.Y.Z` (no `-SNAPSHOT`),
   tests run, `-sources.jar`s are produced.
6. **Publish Maven artifacts.** `mvn -Prelease,publish deploy` — the `publish` profile attaches
   `-javadoc.jar`s and GPG-signs every artifact, then `deploy` uploads to the configured repository.
   For Central, then release the staging repository (Sonatype UI or `nexus-staging:release`).
7. **Publish the p2 update site.** Build the Tycho releng module (`releng/`), which assembles the
   feature + update site under `releng/…/repository/target/repository`. Host that directory as the p2
   site (e.g. GitHub Pages or a static server) and record the URL in the release notes.
8. **GitHub release.** Create a release from `vX.Y.Z` with the changelog section as the notes.
9. **Back to development.** `mvn -N -Pbump -Dnewversion=X.Y.(Z+1) validate` so `main` builds
   `X.Y.(Z+1)-SNAPSHOT` again; commit.

## Publishing the codegen plugin to GitHub Packages

`emf-codegen-maven-plugin` is also published to this repository's **GitHub Packages** Maven registry, so
other projects depend on it instead of vendoring a copy. This is independent of the Maven Central / p2
flow above: it uses the `github-packages` profile (which retargets `distributionManagement` at
`https://maven.pkg.github.com/sdybiec/EMF-Model-Evolution`) and **no GPG** — GitHub Packages does not
require signed artifacts. Publishing deploys the plugin **and its parent POM** (`emodel-parent`); the
plugin's EMF runtime dependencies resolve from Maven Central.

**Publish (CI).** Run the **“Release codegen plugin”** workflow (`.github/workflows/release.yml`):
`workflow_dispatch` it (optionally entering a version), or push a `v*` tag. It deploys as a release
(`-Prelease` drops `-SNAPSHOT`) using the built-in `GITHUB_TOKEN` (`packages: write`). GitHub Packages
rejects re-publishing an existing release version, so bump (`mvn -N -Pbump -Dnewversion=X.Y.Z validate`)
before re-running.

**Publish (local).** With a `<server id="github">` in `settings.xml` (username = your GitHub login,
password = a PAT with `write:packages`):

```sh
mvn -Prelease,github-packages -pl :emf-codegen-maven-plugin -am -DskipTests deploy
```

**Consume it (retire the vendored copy).** In the downstream project:

1. `settings.xml` — a token to read the registry (a PAT with `read:packages`; GitHub Packages requires
   auth even for reads):
   ```xml
   <server>
     <id>github-emodel</id>
     <username>YOUR_GITHUB_LOGIN</username>
     <password>${env.GITHUB_TOKEN}</password>
   </server>
   ```
2. `pom.xml` — point plugin resolution at the registry (one `<pluginRepository>` covers the plugin *and*
   its parent POM; the EMF runtime deps come from Central):
   ```xml
   <pluginRepositories>
     <pluginRepository>
       <id>github-emodel</id>
       <url>https://maven.pkg.github.com/sdybiec/EMF-Model-Evolution</url>
     </pluginRepository>
   </pluginRepositories>
   ```
3. Use the plugin (drop the vendored module):
   ```xml
   <plugin>
     <groupId>com.humanfactor.emf</groupId>
     <artifactId>emf-codegen-maven-plugin</artifactId>
     <version>4.2.0</version>
     <!-- executions / genmodel config as before -->
   </plugin>
   ```

The `<pluginRepository>` `<id>` must match the `settings.xml` `<server>` `<id>`.

## Notes

- **`publish` is opt-in.** Javadoc generation and GPG signing run only under `-Ppublish`, so ordinary
  `build`/`test`/`install` and CI never sign or generate javadoc. Javadoc is lenient (doclint off) so
  the large generated-EMF sources can't block a release.
- **`distributionManagement`** in the root POM is inert except during `deploy`; it is driven by the
  `publish.*` properties so you can retarget it without editing the POM.
- **Dry run.** `mvn -Prelease,publish clean verify` (stopping before `deploy`) builds, signs, and
  javadocs everything locally so you can inspect the artifacts before uploading.
