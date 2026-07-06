# EMF Maven Mirror (`emf-p2-mirror`)

The newest EMF releases are published only to the Eclipse **p2** update site, not
to Maven Central — Central trails by several releases. The
[`emf-p2-mirror`](../emf-p2-mirror) module bridges that gap: it turns pinned EMF
p2 bundle jars into ordinary `org.eclipse.emf:*` Maven artifacts (Central GAV
convention, curated POMs) in a flat-file repository, and verifies them offline.

## Motivation

This project depends on EMF at build time (runtime bundles `common` / `ecore` /
`ecore.xmi`, and codegen for `emf-codegen-maven-plugin`). Pinning to Central caps
us at older EMF versions. Consuming p2 bundles directly isn't possible from a
plain (non-Tycho) Maven build. The mirror lets us adopt the current EMF release
through the normal Maven dependency mechanism, on our schedule.

## How it works

1. **Pin** — [`bundles.tsv`](../emf-p2-mirror/bundles.tsv) lists each bundle's id,
   its exact p2 OSGi version, and the target Maven version (OSGi `.v<qualifier>`
   stripped, matching Central's scheme).
2. **Mirror** — `mirror.sh` downloads each `plugins/${id}_${osgiVersion}.jar`
   from the p2 site and `install-file`s it, with a **curated POM**, into a
   flat-file repo under `repository/`. The curated POMs reproduce the dependency
   graph EMF declares in its own Central POMs (inter-EMF deps → the mirrored
   versions; optional Platform deps → the same version ranges). This is the only
   step that needs network.
3. **Verify** — `verify.sh` installs the mirror into a local repository and runs
   a tiny smoke project (`smoke/`) with `mvn -o`, resolving the mirrored runtime
   trio and round-tripping a dynamic model through XMI — proof the artifacts are
   complete and functional with **no network**.

```mermaid
flowchart LR
    P2[(Eclipse p2 site<br/>release 2.46.0/plugins)] -->|mirror.sh<br/>download + curate POM| REPO[(repository/<br/>org.eclipse.emf:*)]
    REPO -->|verify.sh<br/>install + mvn -o| SMOKE[smoke test<br/>ecore + xmi round-trip]
    REPO -.->|file:// repo or ~/.m2| BUILD[any Maven build]
```

## Current pin

EMF p2 release **2.46.0** → `common 2.45.0`, `ecore 2.42.0`, `ecore.xmi 2.40.0`,
`ecore.change 2.17.0`, `codegen 2.28.0`, `codegen.ecore 2.46.0` — all newer than
the versions on Maven Central. Bumping is a `bundles.tsv` + `P2_RELEASE` edit; see
the module [README](../emf-p2-mirror/README.md) for the exact procedure and
configuration knobs.

## Relationship to the rest of the build

The mirror is standalone tooling and is **not** part of the main reactor, so a
normal `mvn` build never depends on network access or on the mirror having been
run. To actually adopt the newer EMF versions project-wide, install the mirror
(`verify.sh` does this, or copy `repository/org/eclipse/emf/*` into `~/.m2`) and
bump the `emf.*.version` properties in the parent `pom.xml`. Until then the
project continues to build against the Central versions.
