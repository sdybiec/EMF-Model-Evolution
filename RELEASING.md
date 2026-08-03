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

## Notes

- **`publish` is opt-in.** Javadoc generation and GPG signing run only under `-Ppublish`, so ordinary
  `build`/`test`/`install` and CI never sign or generate javadoc. Javadoc is lenient (doclint off) so
  the large generated-EMF sources can't block a release.
- **`distributionManagement`** in the root POM is inert except during `deploy`; it is driven by the
  `publish.*` properties so you can retarget it without editing the POM.
- **Dry run.** `mvn -Prelease,publish clean verify` (stopping before `deploy`) builds, signs, and
  javadocs everything locally so you can inspect the artifacts before uploading.
