# Documentation captures (SWTBot)

Drives the Cambium tooling in a real Eclipse workbench, the Eclipse SDK with EMF's SDK and the Cambium features
installed, and writes the screenshots and clips the documentation shows, to [`docs/ide/`](../../docs/ide). It is
not a test of the tooling's behaviour (the plug-in's own checks are elsewhere): it is how the pictures stay true to
the current UI. Each class follows one workflow:

| Class | Workflow |
|---|---|
| `GoldenPathShots` | Start Here → New EModel Project with the runnable example → the project badge, markers and a quick-fix → the Lineage view |
| `EvolveShots` | Freeze and Bump → New Migrator with its schema delta → Generate Migration Tests → the Lineage view |
| `AdoptShots` | Add EModel Evolution on an existing `.ecore`: Strategy A or B, and what it scaffolds |
| `RunShots` | Generate Runtime Adapter, Write Evolution Resource, the Batch Upgrade dialog, the preferences and project properties |

Stills are PNG; clips are short WebM files (VP9), recorded from the X display with ffmpeg.

## Run it

It needs a display and ffmpeg. The UI bundle compiles against JDT 3.48, which needs a Java 25 JDK:

```bash
export JAVA_HOME=/path/to/jdk-25
mvn -Peclipse-ui install -DskipTests                       # the bundles, the UI one included
xvfb-run -a -s "-screen 0 1600x1000x24" \
    mvn -f releng/pom.xml -Pdocshots verify                # the captures, into docs/ide/
```

- `-Ddocshots.clips=false` writes the stills only, without ffmpeg.
- `-Ddocshots.out=/some/dir` writes them elsewhere.
- `-Dtest=GoldenPathShots` runs one workflow.

The **Doc captures** workflow (`.github/workflows/doc-captures.yml`) runs the same on demand and opens a pull
request with the new captures, so a change to the UI is followed by its pictures.

## Writing a capture

- `Capture.shell(name, shell)` writes a still of a dialog or wizard, frame included; `Capture.screen(name)` the
  whole workbench.
- `Capture.start(name)` and `Capture.stop()` record a clip around the steps between them. Keep a clip to one
  action, 5–20 seconds.
- Find widgets by the labels a user sees (`bot.button("Finish")`, `bot.textWithLabel("Project name")`): the labels
  are in the UI bundle's `messages.properties`, and a capture that can't find one fails, naming it, which is how
  a renamed label shows up.
- `Ui.waitForJobs()` after anything that builds or generates, so the capture shows the result, not the progress.
