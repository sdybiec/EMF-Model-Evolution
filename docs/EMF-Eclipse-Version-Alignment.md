# Eclipse Version Alignment

How the versions a developer has to reconcile — **Java**, **EMF**, and the
**OSGi / Equinox** runtime, plus the **Tycho** build tool — line up with each
Eclipse simultaneous release ("SimRel"), from **Mars (4.5)** to the current
train.

This project is aligned to **Eclipse 2025-09 (4.37)**, which ships **EMF 2.43**.
That is the coherent set the Maven reactor's bundles are built against
([`emodel-parent`](../pom.xml) pins the whole EMF 2.43.0 train), the p2 platform
the [releng](../releng/pom.xml) Tycho build targets, and the SDK the tooling is
compiled and installed against. The table below is the reference for *why* those
are the numbers, and what a build targeting any other release would have to line
up instead.

> Every `org.eclipse.osgi` / `org.eclipse.osgi.services` value is the exact
> bundle published on that quarter's SimRel date (Maven Central `org.eclipse.platform`).
> A value marked with a trailing `~` is **inferred, not confirmed** on a release
> page or a Maven publish for that exact SimRel — see [Confidence](#confidence).

> **Interactive version:** a self-contained, themed HTML rendering of the same
> table (sticky header, per-row docs links, hover tooltips on inferred values)
> lives alongside this file at
> [`EMF-Eclipse-Version-Alignment.html`](./EMF-Eclipse-Version-Alignment.html) —
> open it in a browser. This Markdown page is the source of truth; the two carry
> identical data.

## The table

| Year | Eclipse | Release | Released (GA) | Java (min) | EMF | ecore | OSGi Core | `org.eclipse.osgi` | `osgi.services` | Tycho (at GA) |
|---|---|---|---|---|---|---|---|---|---|---|
| 2015 | 4.5 | Mars | 2015-06-24 | 7 | 2.11 | 2.11.x~ | R6~ | 3.10.x~ | 3.5.x~ | 0.23.0 |
| 2016 | 4.6 | Neon | 2016-06-22 | **8** ▲ | 2.12 | 2.12.0 | R6 | 3.11.0 | 3.5.100~ | 0.25.0 |
| 2017 | 4.7 | Oxygen | 2017-06-28 | 8 | 2.13 | 2.13.x~ | R6 | 3.12.0 | 3.6.0~ | 1.0.0 |
| 2018 | 4.8 | Photon | 2018-06-27 | 8 | 2.14 | 2.14.x~ | **R7** | 3.13.0 | 3.7.0 | 1.2.0 |
| 2018 | 4.9 | 2018-09 | 2018-09-19 | 8 | 2.15 | 2.15.0 | R7 | 3.13.100 | 3.7.100 | 1.2.0 |
| 2018 | 4.10 | 2018-12 | 2018-12-19 | 8 | 2.16 | 2.15.x~ | R7 | 3.13.200 | 3.7.100 | 1.3.0 |
| 2019 | 4.11 | 2019-03 | 2019-03-20 | 8 | 2.17 | 2.15.x~ | R7 | 3.13.300 | 3.8.0 | 1.3.0 |
| 2019 | 4.12 | 2019-06 | 2019-06-19 | 8 | 2.18 | 2.18.0 | R7 | 3.14.0 | 3.8.0 | 1.4.0 |
| 2019 | 4.13 | 2019-09 | 2019-09-18 | 8 | 2.18 | 2.19.0 | R7 | 3.15.0 | 3.8.0 | 1.4.0 |
| 2019 | 4.14 | 2019-12 | 2019-12-18 | 8 | 2.20 | 2.20.0 | R7 | 3.15.100 | 3.8.0 | 1.5.1 |
| 2020 | 4.15 | 2020-03 | 2020-03-18 | 8 | 2.21 | 2.21.0 | R7 | 3.15.200 | 3.8.0 | 1.6.0 |
| 2020 | 4.16 | 2020-06 | 2020-06-17 | 8 | 2.22 | 2.22.0 | R7 | 3.15.300 | 3.8.0 | 1.7.0 |
| 2020 | 4.17 | 2020-09 | 2020-09-16 | **11** ▲ | 2.23 | 2.23.0 | R7 | 3.16.0 | 3.9.0 | 2.0.0 |
| 2020 | 4.18 | 2020-12 | 2020-12-16 | 11 | 2.24 | 2.23.x~ | R7 | 3.16.100 | 3.9.0 | 2.1.0 |
| 2021 | 4.19 | 2021-03 | 2021-03-17 | 11 | 2.24 | 2.23.x~ | **R8** | 3.16.200 | 3.10.0 | 2.2.0 |
| 2021 | 4.20 | 2021-06 | 2021-06-16 | 11 | 2.26 | 2.24.0 | R8 | 3.16.300 | 3.10.100 | 2.3.0 |
| 2021 | 4.21 | 2021-09 | 2021-09-15 | 11 | 2.27 | 2.25.0 | R8 | 3.17.0 | 3.10.200 | 2.4.0 |
| 2021 | 4.22 | 2021-12 | 2021-12-08 | 11 | 2.28 | 2.25.x~ | R8 | 3.17.100 | 3.10.200 | 2.5.0 |
| 2022 | 4.23 | 2022-03 | 2022-03-16 | 11 | 2.28 | 2.26.0 | R8 | 3.17.200 | 3.10.200 | 2.7.0 |
| 2022 | 4.24 | 2022-06 | 2022-06-15 | 11 | 2.30 | 2.27.0 | R8 | 3.18.0 | 3.10.200 | 2.7.3 |
| 2022 | 4.25 | 2022-09 | 2022-09-14 | 11 | 2.31 | 2.28.0 | R8 | 3.18.100 | 3.11.0 | 2.7.5 |
| 2022 | 4.26 | 2022-12 | 2022-12-07 | 11 | 2.32 | 2.29.0 | R8 | 3.18.200 | 3.11.100 | 3.0.1 |
| 2023 | 4.27 | 2023-03 | 2023-03-15 | 11 | 2.33 | 2.33.0 | R8 | 3.18.300 | 3.11.100 | 3.0.3 |
| 2023 | 4.28 | 2023-06 | 2023-06-14 | **17** ▲ | 2.34 | 2.34.0 | R8 | 3.18.400 | 3.11.100 | 3.0.4 |
| 2023 | 4.29 | 2023-09 | 2023-09-13 | 17 | 2.35 | 2.35.0 | R8 | 3.18.500 | 3.11.100 | 4.0.2 |
| 2023 | 4.30 | 2023-12 | 2023-12-06 | 17 | 2.36 | 2.35.x~ | R8 | 3.18.600 | 3.11.200 | 4.0.4 |
| 2024 | 4.31 | 2024-03 | 2024-03-13 | 17 | 2.37 | 2.36.0 | R8 | 3.19.0 | 3.12.0 | 4.0.6 |
| 2024 | 4.32 | 2024-06 | 2024-06-12 | 17 | 2.37 | 2.36.x~ | R8 | 3.20.0 | 3.12.100 | 4.0.8 |
| 2024 | 4.33 | 2024-09 | 2024-09-11 | 17 | 2.39 | 2.37.0 | R8 | 3.21.0 | 3.12.100 | 4.0.8 |
| 2024 | 4.34 | 2024-12 | 2024-12-04 | 17 | 2.40 | 2.38.0 | R8 | 3.22.0 | 3.12.100 | 4.0.10 |
| 2025 | 4.35 | 2025-03 | 2025-03-12 | **21** ▲ | 2.41 | 2.38.x~ | R8 | 3.23.0 | 3.12.200 | 4.0.12 |
| 2025 | 4.36 | 2025-06 | 2025-06-11 | 21 | 2.42 | 2.39.0 | R8 | 3.23.100 | 3.12.200 | 4.0.13 |
| **2025** | **4.37** | **2025-09** ◆ | **2025-09-10** | **21** | **2.43** | **2.40.0** | **R8** | **3.23.200** | **3.12.300** | **5.0.0** |
| 2025 | 4.38 | 2025-12 | 2025-12-10 | 21 | 2.44~ | 2.41.0 | R8 | 3.24.0 | 3.12.300 | 5.0.1 |
| 2026 | 4.39 | 2026-03 | 2026-03-11 | 21 | 2.45~ | 2.42.0 | R8 | 3.24.100 | 3.12.300 | 5.0.2 |

◆ = this project's aligned baseline. ▲ = the Java minimum was raised at this
release. **R7 / R8** in bold = the OSGi Core spec stepped here.

## Reading the table

### Java minimum (`7 → 8 → 11 → 17 → 21`)

The value is the **Eclipse SDK** readme minimum ("requires at least a Java
SE X"). The step-ups land at **Neon 4.6** (Java 8), **2020-09 / 4.17** (11),
**2023-06 / 4.28** (17), and **2025-03 / 4.35** (21); each holds constant until
the next.

**SDK vs. IDE caveat.** The downloadable **EPP "Eclipse IDE for…" packages**
often require one step higher than the bare SDK: EPP wanted Java 17 from
**2022-09** while the SDK still allowed 11, and the **4.32 (2024-06)** readme
states the SDK needs 17 but the EPP packages need 21 to run correctly. The
column tracks the SDK, since that is what a headless / Tycho build resolves
against.

### OSGi Core release

Equinox is the OSGi reference implementation, so the spec release tracks the
platform: **R6** through Oxygen, **R7** first shipped in **Photon 4.8**
(2018-06, `org.eclipse.osgi 3.13.0`), and **R8** aligned with **2021-03 / 4.19**
(`3.16.200`) — OSGi Core R8 was finalized Dec 2020 and Equinox's implementation
landed that spring.

### `org.eclipse.osgi.services` is deprecated, not removed

It still ships — `3.12.300` since 2025-09 — but its contents were moved into the
standalone `org.osgi.service.*` bundles (the `osgi.cmpn` split), and it is now
marked **deprecated / "for removal."** The gutting shows in the jar: **~126 KB**
at 3.7.100 (2018-09) versus **~30 KB** at 3.12.300, now essentially a re-export
shell. Its version only bumps when touched, so it plateaus across quarters.

### EMF's two numbers

The **EMF release** (SDK) number and the `org.eclipse.emf.ecore` bundle version
differ — the **2.43 release ships ecore 2.40.0**. Since the **2024-12** renumber
the release number matches `org.eclipse.emf.common` (common jumped 2.31 → 2.40
to catch up). EMF does not cut a release every quarter, so consecutive SimRels
sometimes carry the same EMF/ecore build. See
[EMF-Maven-Mirror.md](./EMF-Maven-Mirror.md) for how this project pulls newer
EMF builds onto a Central-shaped local repo.

### Tycho, current at GA

Tycho releases on its own cadence, not the SimRel one, so the column is the
**latest `org.eclipse.tycho` published on or before each Eclipse GA date**
(Maven Central publish dates) — the newest Tycho a build targeting that release
could have used. **2025-09 / 4.37** lands on **Tycho 5.0.0**.

This project's releng reactor pins **Tycho 4.0.8** (the last `4.0.x` line),
which builds the 2025-09 target platform cleanly; the column shows what was
newest at GA, not what is pinned.

## Confidence

The `org.eclipse.osgi` and `osgi.services` columns are the highest-confidence
part of the table: every value maps 1:1 to a Maven Central publish dated on that
SimRel's release day. A value with a trailing `~` is **inferred**, not confirmed
on a release page or a Maven publish for that exact SimRel:

- **Mars 4.5** predates the `org.eclipse.platform` Maven group and sits on the
  OSGi R5→R6 boundary — its bundle versions are unconfirmed.
- **ecore micro versions** on carried-forward quarters are inferred from the
  prior published build; the 2025-09 anchor (ecore 2.40.0) matches this
  environment.
- **2025-12 / 2026-03 EMF** release numbers are inferred from Maven (`common`
  2.44.0 / 2.45.0); their Equinox values are confirmed.

## Where these numbers live in the build

| Concern | Pinned in |
|---|---|
| EMF train (common / ecore / xmi / codegen) | [`emodel-parent`](../pom.xml) properties + `dependencyManagement` |
| EMF codegen runtime (generator plugin) | the same 2.43.0 train, pinned in [ModelForge](https://github.com/sdybiec/ModelForge)'s own `pom.xml` (the generator moved out of this reactor) |
| p2 platform for the Tycho / releng build | `eclipse.p2.repo` → 2025-09 in [`releng/pom.xml`](../releng/pom.xml) |
| Tycho version | `tycho.version` = 4.0.8 in [`releng/pom.xml`](../releng/pom.xml) |
| Pinned EMF p2 bundles (2.43) | [`emf-p2-mirror/bundles-2.43.0.tsv`](../emf-p2-mirror/bundles-2.43.0.tsv) |

## Sources

- Eclipse Project **readmes** — exact "requires at least a Java SE X" wording
  (`eclipse.dev/eclipse/development/readme_eclipse_4.NN.html`).
- **projects.eclipse.org/releases/** SimRel component lists — EMF release
  version per release.
- Maven Central **org.eclipse.platform** — exact `org.eclipse.osgi` /
  `org.eclipse.osgi.services` bundle versions + publish dates.
- Maven Central **org.eclipse.emf** — `ecore` / `common` bundle versions and
  dates; **org.eclipse.tycho** — Tycho publish dates.
- **OSGi** Core R5–R8 release dates (osgi.org, Wikipedia); Equinox R7 (Photon) &
  R8 (2021-03) implementation notes.
- **eclipse-equinox** discussion + platform "removals" doc — `osgi.services`
  deprecation.
