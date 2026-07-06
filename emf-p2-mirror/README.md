# `emf-p2-mirror`

Compile-and-package **Maven-installable EMF runtime artifacts** by mirroring
pinned EMF bundles from the Eclipse **p2** release repository into a flat-file,
Maven-Central-shaped local repository — with curated POMs — plus an **offline
smoke verification** that resolves against it.

## Why

The newest EMF builds are published only to the Eclipse **p2** update site
(`download.eclipse.org/modeling/emf/...`), *not* to Maven Central. Central lags
by several releases (e.g. this project otherwise pins `org.eclipse.emf.ecore`
`2.35.0`, while p2 release `2.46.0` ships `2.42.0`). A plain Maven build can't
consume p2 bundles directly. This module bridges the gap: it turns the p2 bundle
jars into ordinary `org.eclipse.emf:*` Maven artifacts you can depend on.

## What it produces

For each pinned bundle (see [`bundles.tsv`](bundles.tsv)) a Central-style entry:

```
repository/org/eclipse/emf/org.eclipse.emf.ecore/2.42.0/
    org.eclipse.emf.ecore-2.42.0.jar      # the p2 bundle jar, unchanged
    org.eclipse.emf.ecore-2.42.0.pom      # curated POM (Central-shaped deps)
    …-2.42.0.jar.sha1 / .pom.sha1         # checksums
```

The OSGi `.v<qualifier>` is stripped so consumers use plain 3-part versions
(`2.42.0`), exactly as Maven Central does. The curated POMs reproduce the
dependency graph EMF declares in its own Central POMs (inter-EMF deps point at
the mirrored versions; the optional Eclipse Platform deps use the same version
ranges), so the artifacts drop in as replacements for the Central ones.

Pinned set (EMF p2 release `2.46.0`):

| Maven artifact (`org.eclipse.emf:…`) | Version | p2 OSGi version |
|---|---|---|
| `org.eclipse.emf.common` | 2.45.0 | `2.45.0.v20260311-1301` |
| `org.eclipse.emf.ecore` | 2.42.0 | `2.42.0.v20251210-1145` |
| `org.eclipse.emf.ecore.xmi` | 2.40.0 | `2.40.0.v20251210-1145` |
| `org.eclipse.emf.ecore.change` | 2.17.0 | `2.17.0.v20250910-1205` |
| `org.eclipse.emf.codegen` | 2.28.0 | `2.28.0.v20251210-1145` |
| `org.eclipse.emf.codegen.ecore` | 2.46.0 | `2.46.0.v20260311-1301` |

## Usage

```bash
./mirror.sh     # download from p2 + build the flat-file repo   (needs network)
./verify.sh     # offline smoke test against the mirror          (no network)
```

`mirror.sh` is the only step that touches the network (it fetches from
`download.eclipse.org`). Everything downstream is offline.

### Two ways to consume the mirror

1. **As a repository** (non-offline builds) — point at the flat-file repo:
   ```xml
   <repository>
     <id>emf-p2-mirror</id>
     <url>file:///path/to/emf-p2-mirror/repository</url>
   </repository>
   ```
2. **Installed into a local cache** (offline builds) — copy
   `repository/org/eclipse/emf/*` into `~/.m2/repository/org/eclipse/emf/`
   (this is exactly what `verify.sh` does). Maven's offline mode does not read
   remote repositories — even `file://` ones — so offline resolution requires
   the artifacts to live in the local repository.

Then depend on them normally:

```xml
<dependency>
  <groupId>org.eclipse.emf</groupId>
  <artifactId>org.eclipse.emf.ecore</artifactId>
  <version>2.42.0</version>
</dependency>
```

## The smoke test

[`smoke/`](smoke) is a tiny standalone project (deliberately **not** in the main
reactor) that depends on the mirrored `common` / `ecore` / `ecore.xmi` and, under
`mvn -o`:

- initialises `EcorePackage` and touches an `org.eclipse.emf.common` class, and
- builds a dynamic metamodel + instance and round-trips it through XMI.

Because the pinned versions are not on Maven Central, a green offline build is
proof the mirror supplied them.

## Configuration knobs

All overridable via environment variables (see the scripts):

| Var | Default | Meaning |
|---|---|---|
| `P2_RELEASE` | `2.46.0` | Eclipse EMF p2 release to mirror |
| `P2_BASE` | `…/builds/release/${P2_RELEASE}/plugins` | p2 `plugins/` base URL |
| `REPO_DIR` | `./repository` | output flat-file repo |
| `DOWNLOAD_DIR` | `./downloads` | jar download cache |
| `LOCAL_CACHE` | `~/.m2/repository` | local repo `verify.sh` installs into |

To bump the EMF version: pick a release from
`https://download.eclipse.org/modeling/emf/emf/builds/release/`, read its
`artifacts.jar` for the exact `id_version` of each bundle, update
[`bundles.tsv`](bundles.tsv) and `P2_RELEASE`, then re-run `./mirror.sh`.

## Notes & limits

- **Not committed:** `downloads/`, `repository/`, and `smoke/target/` are
  generated and git-ignored. The checked-in inputs are `bundles.tsv`, the
  scripts, and the smoke project — re-run `./mirror.sh` to reproduce the binary
  repo (needs network once).
- **Codegen transitives:** `codegen` / `codegen.ecore` require JDT
  (`org.eclipse.jdt.core`, `…launching`) and a few Platform bundles. Those *are*
  on Central; the curated POMs reference them by the same ranges EMF uses, so
  they resolve from Central/`~/.m2`. The offline smoke test covers the runtime
  trio (`common`/`ecore`/`xmi`), whose only required deps are each other.
- **Provenance:** the mirrored jars are the exact, unmodified OSGi bundles from
  the Eclipse p2 site; only a Maven POM is added alongside each.
