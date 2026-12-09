# Documentation captures (SWTBot)

Drives the Cambium tooling in a real Eclipse workbench, the Eclipse SDK with EMF's SDK and the Cambium features
installed, and writes the screenshots and clips the documentation shows, to [`docs/ide/`](../../docs/ide). It is
not a test of the tooling's behaviour (the plug-in's own checks are elsewhere): it is how the pictures stay true to
the current UI. [*A tour of the Eclipse tooling*](../../docs/EModel-Eclipse-Tour.md) shows them. Each class follows
one workflow, and `AllShots` runs them in this order, each building on the project the one before left:

| Class | Workflow |
|---|---|
| `GoldenPathShots` | Start Here → New EModel Project → the project badge and the Problems view → the Lineage view |
| `EvolveShots` | Freeze and Bump (and its offer to generate the runtime adapter) → a change to the living model → New Migrator with its schema delta → Generate Migration Tests → the Lineage view |
| `RunShots` | the Batch Upgrade dialog, the Cambium preferences and project properties |
| `AdoptShots` | Start Here's Adopt route on an existing `.ecore`: Strategy B and A, the next steps, the adopted project |

`RunShots` does not capture an upgrade run yet: on a new single Maven project, the launched Batch Upgrade finds
none of the model's versions (its `plugin.xml` is not on the runtime classpath), a tooling bug to fix first.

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
- `-Dtest=GoldenPathShots` runs one workflow; a later one makes the project it needs if it is missing.

The **Doc captures** workflow (`.github/workflows/doc-captures.yml`) runs the same on demand and opens a pull
request with the new captures, so a change to the UI is followed by its pictures.

## Writing a capture

- `Capture.shell(name, shell)` writes a still of a dialog or wizard; `Capture.screen(name)` the workbench window.
  Without a window manager (Xvfb) there are no title bars, so a caption names the dialog.
- `Capture.start(name)` and `Capture.stop()` record a clip around the steps between them. Keep a clip to one
  action, 5–20 seconds.
- Find widgets by the labels a user sees (`bot.button("Finish")`, `bot.textWithLabel("Project name")`): the labels
  are in the UI bundle's `messages.properties`, and a capture that can't find one fails, naming it, which is how
  a renamed label shows up.
- `Ui.waitForJobs()` after anything that builds or generates, so the capture shows the result, not the progress.
  `Ui.finish` and `Ui.closed` end a clip when its wizard closes, before the background work.
- `Ui.answer(bot, title, button, name)` captures and answers a message dialog an action opens on the way.
- `Ui.printProblems()` writes the workspace's problem markers to the build log, to explain a capture that shows
  errors.
