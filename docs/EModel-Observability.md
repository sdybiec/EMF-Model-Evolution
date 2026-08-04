# Observability

What a migration run emits so you can watch it, audit it, and feed a dashboard — the run
correlation id, the machine-readable metrics export, the audit trail, and the logging contract.

## Run correlation id

Every batch run is stamped with a **run id** of the form `run-<UTC-instant>-<8 hex>`, e.g.
`run-20260804T153012Z-1a2b3c4d`. The timestamp prefix sorts chronologically and reads at a glance; the
random suffix keeps two runs that start in the same second (or in parallel) distinct. The id appears:

- in the `Batch upgrade [<run id>]: …` and `Run: <run id>` log lines,
- as the first line of the run manifest (`# run\t<run id>`),
- as the `runId` field of the JSON audit record,
- on the in-process `BatchUpgradeReport.getRunId()`.

So a line in a log, a manifest on disk, and an audit record can all be correlated back to one run.

## Machine-readable metrics export

`MetricsExporter` renders the framework's two observability objects as JSON or CSV — no third-party
dependency, correct escaping — so a run can feed a spreadsheet, a dashboard, or a metrics pipeline
instead of only a human-readable log line.

### Per-instance metrics (`MigrationMetrics`)

`SingleUpgradeCli --metrics <file>` writes the per-instance timing: source/target version, object
count, total time, and one entry per single-version step. The format is chosen by the file
extension — `.csv` for CSV, anything else for JSON.

```json
{"sourceVersion":"0.5.0","targetVersion":"2.4.0","sourceObjectCount":1200,
 "totalElapsedMillis":17.3,"stepCount":2,
 "steps":[{"fromVersion":"0.5.0","toVersion":"0.6.0","elapsedMillis":5.0},
          {"fromVersion":"0.6.0","toVersion":"1.0.0","elapsedMillis":12.3}]}
```

```csv
fromVersion,toVersion,elapsedMillis
0.5.0,0.6.0,5.0
0.6.0,1.0.0,12.3
```

In code: `MetricsExporter.toJson(metrics)` / `MetricsExporter.toCsv(metrics)`.

### Per-run audit record (`BatchUpgradeReport`)

Every batch run writes `run-audit.json` into its output directory (override with `--audit <file>`,
suppress with `--no-audit`). It is the machine-readable audit trail: the run id, its start/finish
instants and wall-clock, aggregate counts, and one entry per file with its outcome — a successful file
with its elapsed ms, a failed file with its `BatchFailure` category and message, a skipped file marked
`SKIPPED`.

```json
{"runId":"run-20260804T153012Z-1a2b3c4d","startedAt":"2026-08-04T15:30:12Z",
 "finishedAt":"2026-08-04T15:30:29Z","wallClockMillis":17003,
 "total":3,"succeeded":2,"failed":1,"skipped":0,
 "files":[{"file":"a.library","status":"UPGRADED","elapsedMillis":40},
          {"file":"b.library","status":"UPGRADED","elapsedMillis":38},
          {"file":"c.library","status":"FAILED","category":"VALIDATION","message":"…"}]}
```

In code: `report.toJson()` / `report.toCsv()`. This complements the human-readable
`upgrade-manifest.tsv` (line-per-file TSV) that the run also writes.

## Logging contract

The framework logs through **SLF4J** and ships **no logging binding** of its own — the host application
chooses one (Logback, Log4j, `slf4j-simple`, …) and owns the levels. The intended contract:

- **ERROR** — a genuinely unrecovered failure the operator must act on.
- **WARN** — a degraded-but-recovered condition (a fallback was taken; the run continued).
- **INFO** — run-level milestones (a batch started/finished, a per-file outcome summary).
- **DEBUG** — per-file / per-step detail (individual timings, skips, resolutions).

Handled, recoverable conditions on the migration path log at **WARN**, not ERROR — e.g. a scanned
dynamic descriptor whose ecore cannot be eagerly resolved in the current context (it falls back to the
stored reference), or an unrecognized resource type (it defaults to XMI).

### Known scan noise (dependency)

During a broad **standalone registry scan**, the classpath-scan helper in the external
`com.humanfactor.emf.util.projectmap.standalone` dependency logs
`Unable to find package descriptor for nsURI …` at ERROR for EMF's own packages (`…ecore.xmi`,
`…codegen.genmodel`, `EcoreAnnotation`, …). These are **expected and handled** — the scan is probing
every plugin on the classpath and simply moves past packages that are not part of your evolution; the
upgrade still succeeds. The clean fix belongs in that dependency; until then, quiet it in your logging
config, for example with Logback:

```xml
<logger name="com.humanfactor.emf.util.projectmap.standalone.PluginContentParserHandler" level="OFF"/>
```

or build your evolutions once at startup and reuse them (the facade pattern the examples use), so the
scan — and its noise — runs a single time rather than per operation.
