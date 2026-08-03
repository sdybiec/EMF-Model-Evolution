# EModel Tutorial: evolve a model from scratch

This is a hands-on, start-to-finish walkthrough. You build a small model, give it a
second version, and wire up the migration that carries old instances forward — using
the real Maven goals, in the order you'd use them on a real project. Every command
here was run against a freshly generated project; the console excerpts are its actual
output (trimmed for width).

It assumes you know EMF — `EPackage`/`EClass`/`EObject`, that an Ecore's `nsURI` is
the version's identity, and the difference between a generated and a dynamic package.
It does **not** re-explain the framework's design; for the *why* behind each piece see
the [Framework Specification](EModel-Framework-Specification.md), and for a
goal-by-goal reference see the [Developer On-Ramp](EModel-Developer-On-Ramp.md). This
document is the guided tour those two describe from the top down.

The running example is a **`Task`** model:

| version | schema |
|---------|--------|
| `1.0.0` | `Task { name : EString, priority : EInt }` |
| `1.1.0` | `Task { name : EString, urgency : EString, done : EBoolean }` |

The `1.0.0 → 1.1.0` step is deliberately not trivial. It contains all three shapes of
change you meet in practice:

- **a rename with a type change** — `priority : EInt` becomes `urgency : EString`;
- **a pure addition** — `done : EBoolean`, which old instances simply don't have;
- (implicitly) **a field that carries over untouched** — `name`.

By the end you'll have a project that compiles, a migrator whose coverage the tooling
certifies, and a clear picture of the loop you repeat for every future version.

---

## 0. Prerequisites

- JDK 21 and Maven 3.9+.
- The EModel framework artifacts in your local repository. If you built this repo with
  `mvn -o install`, they're already there (`emodel`, `emodel-maven-plugin`,
  `emodel-archetype`, the evolution-builder modules, …).

Throughout, the plugin is invoked by its full coordinates,
`com.humanfactor.emf:emodel-maven-plugin:<goal>`. If you add `com.humanfactor.emf` to
`<pluginGroups>` in your `~/.m2/settings.xml`, you can shorten every command to
`mvn emodel:<goal>` — the plugin's goal prefix is `emodel`.

---

## 1. Create the project (`archetype:generate`)

Generate a starter from the archetype. The properties name the model (`Task`), its
first version (`1.0.0`), and the URI/file conventions it will follow:

```bash
mvn org.apache.maven.plugins:maven-archetype-plugin:3.2.1:generate \
  -DarchetypeGroupId=com.humanfactor.emf \
  -DarchetypeArtifactId=emodel-archetype \
  -DarchetypeVersion=1.0.0-SNAPSHOT \
  -DgroupId=com.acme.tasks -DartifactId=task-model -Dversion=0.1.0-SNAPSHOT \
  -Dpackage=com.acme.tasks \
  -DmodelName=Task -DinitialVersion=1.0.0 \
  -DnsUriBase=http://www.acme.com -Dhost=www.acme.com \
  -DmodelFileBaseName=task -DemodelVersion=1.0.0-SNAPSHOT \
  -DinteractiveMode=false
```

You get a project laid out like this:

```
task-model/
├── pom.xml
├── README.md
└── src/main/
    ├── java/com/acme/tasks/
    │   ├── builder/TaskEvolutionBuilder.java      ← declares the lineage (scan-derived)
    │   └── upgrade/BaseTaskVersionCopier.java      ← base class every step-copier extends
    └── resources/model/www.acme.com/Task/1.0.0/
        └── task.ecore                              ← version 1.0.0, a one-class skeleton
```

Three files matter:

- **`task.ecore`** — the initial version, a skeleton `Task` class with a single
  `name : EString`. You'll shape it next.
- **`BaseTaskVersionCopier`** — the base class each per-step copier extends. It matches
  source and target features by name and reads the version out of the `nsURI`. You
  rarely touch it.
- **`TaskEvolutionBuilder`** — assembles the `EModelEvolution`: the list of versions and
  the migrators connecting them. Its `buildEModels()` is **fully scan-derived** —
  it discovers every version from the model resources and every migrator from the
  migrator package, so adding a version needs *no edit here*:

  ```java
  @Override
  public void buildEModels() throws VersionedEPackageException {
      buildEModelsFromScan(MODEL_NAME, "com.acme.tasks.migrator");
  }
  ```

  That one line is what makes the rest of this tutorial mostly "run a goal, fill in a
  hook" — the builder keeps up on its own.

---

## 2. Shape version 1.0.0

The archetype's skeleton only has `name`. Add the `priority : EInt` field so `1.0.0` is
the real first schema. Edit
`src/main/resources/model/www.acme.com/Task/1.0.0/task.ecore`:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<ecore:EPackage xmi:version="2.0" xmlns:xmi="http://www.omg.org/XMI"
    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
    xmlns:ecore="http://www.eclipse.org/emf/2002/Ecore"
    name="task" nsURI="http://www.acme.com/Task/1.0.0" nsPrefix="task">
  <eClassifiers xsi:type="ecore:EClass" name="Task">
    <eStructuralFeatures xsi:type="ecore:EAttribute" name="name"
        eType="ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString"/>
    <eStructuralFeatures xsi:type="ecore:EAttribute" name="priority"
        eType="ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EInt"/>
  </eClassifiers>
</ecore:EPackage>
```

At this point `1.0.0` is a **dynamic** package — it's an `.ecore` with no generated Java
behind it, which is exactly how a first version starts. You never told the framework
"this is dynamic"; it auto-detects (generated if compiled classes exist for the nsURI,
dynamic otherwise), so you don't maintain that distinction by hand.

> **Level-up — generate code for a version.** When you want a version to be a
> *generated* package (type-safe `Task` interfaces instead of reflective `EObject`
> access), run codegen on its Ecore. Nothing else in this tutorial changes — the migrator
> and builder work the same against dynamic or generated versions.
>
> **Level-up — the live-model shape.** This tutorial uses the *snapshot-ahead* shape:
> every version is its own frozen versioned folder. Shipping apps often prefer the
> *live-model* shape instead — a single living Ecore your code compiles against (kept at
> a fixed, version-free path), advanced one version at a time by the `freeze-and-bump` goal. That's a whole worked
> example of its own: see the [Live-Model Tutorial](EModel-Live-Model-Tutorial.md).

---

## 3. Add version 1.1.0 (`add-version`)

Now grow the lineage. `add-version` scaffolds the next version's Ecore, with the
`nsURI` already bumped to the new version:

```bash
mvn com.humanfactor.emf:emodel-maven-plugin:add-version \
  -Demf.modelName=Task -Demf.version=1.1.0 \
  -Demf.nsUriBase=http://www.acme.com -Demf.modelFileBaseName=task
```

It writes `.../Task/1.1.0/task.ecore` — again a one-class skeleton (`name` only). It's a
starting point, not a copy of `1.0.0`; you shape it into the new schema. Edit it to be:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<ecore:EPackage xmi:version="2.0" xmlns:xmi="http://www.omg.org/XMI"
    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
    xmlns:ecore="http://www.eclipse.org/emf/2002/Ecore"
    name="task110" nsURI="http://www.acme.com/Task/1.1.0" nsPrefix="task110">
  <eClassifiers xsi:type="ecore:EClass" name="Task">
    <eStructuralFeatures xsi:type="ecore:EAttribute" name="name"
        eType="ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString"/>
    <eStructuralFeatures xsi:type="ecore:EAttribute" name="urgency"
        eType="ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString"/>
    <eStructuralFeatures xsi:type="ecore:EAttribute" name="done"
        eType="ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EBoolean"/>
  </eClassifiers>
</ecore:EPackage>
```

You now have two versions on disk — the model tree has grown a second version folder,
and nothing else changed:

```
task-model/
├── pom.xml
├── README.md
└── src/main/
    ├── java/com/acme/tasks/
    │   ├── builder/TaskEvolutionBuilder.java
    │   └── upgrade/BaseTaskVersionCopier.java
    └── resources/model/www.acme.com/Task/
        ├── 1.0.0/task.ecore
        └── 1.1.0/task.ecore                        ← new: added, then shaped into the 1.1.0 schema
```

Nothing connects the two versions yet — an old `Task` instance can't become a new one
until there's a migrator for the step.

---

## 4. See what changed (`diff-versions`)

Before writing any migration code, ask the tooling what actually changed between the two
Ecores. `diff-versions` computes the schema delta and *suggests* how to migrate it:

```bash
mvn com.humanfactor.emf:emodel-maven-plugin:diff-versions \
  -Demf.modelName=Task -Demf.sourceVersion=1.0.0 -Demf.targetVersion=1.1.0 \
  -Demf.nsUriBase=http://www.acme.com -Demf.modelFileBaseName=task
```

```text
Schema delta: http://www.acme.com/Task/1.0.0  ->  http://www.acme.com/Task/1.1.0
  Task
      - feature: priority  EInt [0..1]
      + feature: urgency  EString [0..1]
      + feature: done  EBoolean [0..1]

Suggested migration scenario(s): post-copy-fixup

Renames (heuristic matcher): none detected.
```

Read this carefully — it's telling you exactly what you're dealing with:

- `priority` is **removed** and `urgency`/`done` are **added**. By name-and-type alone,
  the tool can't *prove* `priority` became `urgency` (they differ in both name and type),
  so the default **heuristic** matcher reports "none detected." That's honest, not a
  failure — *you* know it's a rename, and you'll declare it in the next step.
- A feature you don't recognize as a rename (`done`) is a genuine addition. New
  instances get the default (`false`); there's no migration work for it.

> **Level-up — a smarter rename detector.** For renames the heuristic can't see, wire in
> the EMF Compare–backed matcher, which pairs features by structural *proximity* rather
> than exact signature:
>
> ```bash
> mvn com.humanfactor.emf:emodel-maven-plugin:diff-versions ... -Demf.matcher=all
> ```
>
> `-Demf.matcher=all` runs both detectors and merges their findings (heuristic catches
> exact-signature renames; Compare catches renamed-and-retyped ones). It lives behind
> the `emf-compare` Maven profile — see the On-Ramp's detector section.

---

## 5. Scaffold the migrator (`new-migrator`)

Now generate the copier and migrator for the step. You already know from the diff that
`priority → urgency` is a rename (an `attribute-transform`, because the type changes
too), so tell the goal that up front — `-Demf.scenario` pre-stubs the right hook and
`-Demf.featureRenames` bakes in the rename declaration:

```bash
mvn com.humanfactor.emf:emodel-maven-plugin:new-migrator \
  -Demf.modelName=Task -Demf.sourceVersion=1.0.0 -Demf.targetVersion=1.1.0 \
  -Demf.basePackage=com.acme.tasks \
  -Demf.nsUriBase=http://www.acme.com -Demf.modelFileBaseName=task \
  -Demf.scenario=attribute-transform \
  -Demf.featureRenames=Task/priority:urgency
```

```text
Scaffolding Task migrator for v1.0.0 -> v1.1.0 into .../src/main/java
  created .../com/acme/tasks/upgrade/TaskUpgradeNameMatchingCopierV1_0_0.java
  created .../com/acme/tasks/migrator/TaskMigratorV1_0_0.java
```

Two new files under `src/main/java`, in a new `migrator/` package and alongside the base
copier in `upgrade/`:

```
task-model/
├── pom.xml
├── README.md
└── src/main/
    ├── java/com/acme/tasks/
    │   ├── builder/TaskEvolutionBuilder.java
    │   ├── migrator/
    │   │   └── TaskMigratorV1_0_0.java                   ← new: declares the 1.0.0 → 1.1.0 step
    │   └── upgrade/
    │       ├── BaseTaskVersionCopier.java
    │       └── TaskUpgradeNameMatchingCopierV1_0_0.java  ← new: the step's copier (your logic goes here)
    └── resources/model/www.acme.com/Task/
        ├── 1.0.0/task.ecore
        └── 1.1.0/task.ecore
```

The **migrator** is boilerplate you won't edit — it declares the step by its
source and target `nsURI`s and hands back a copier:

```java
public class TaskMigratorV1_0_0 extends CopierMigrator {
    public TaskMigratorV1_0_0() {
        super("http://www.acme.com/Task/1.0.0", "http://www.acme.com/Task/1.1.0");
    }
    @Override
    public VersionCopier createCopier(EModel targetEModel) {
        return new TaskUpgradeNameMatchingCopierV1_0_0(targetEModel);
    }
}
```

The **copier** is where your migration logic goes. As generated, it already carries the
rename declaration and a stubbed transform hook:

```java
public class TaskUpgradeNameMatchingCopierV1_0_0 extends BaseTaskVersionCopier {

    public TaskUpgradeNameMatchingCopierV1_0_0(EModel targetEModel) {
        super(targetEModel);
        // >>> declared renames (managed by reconcile-migrator)
        declareFeatureRename("Task", "priority", "urgency");
        // <<< declared renames
    }

    @Override
    protected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject, EObject targetEObject) {
        // TODO transform the changed attribute for the v1.0.0 -> v1.1.0 delta.
        super.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);
    }

    public void finalize(EObject sourceEObject, EObject copiedEObject) {
        // Required override; this step's work is done in the hook above.
    }
}
```

Note the split of responsibility:

- **The declared rename** (`declareFeatureRename`) tells the by-name copier "the target's
  `urgency` corresponds to the source's `priority`." That's all a *pure* rename needs —
  no hand-written code.
- **The `copyAttribute` hook** is only needed because the *type* also changes
  (`EInt → EString`); the framework won't invent an int-to-text conversion for you.

---

## 6. Fill in the transform

Implement the one thing the tool can't guess — how an `EInt` priority becomes an
`EString` urgency. Everything else (`name` carried over, `done` defaulted) needs no code:

```java
@Override
protected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject, EObject targetEObject) {
    if (sourceEObject.eClass().getName().equals("Task")
            && sourceEAttribute.getName().equals("priority")) {
        int priority = ((Integer) sourceEObject.eGet(sourceEAttribute)).intValue();
        String urgency = priority >= 5 ? "HIGH" : "LOW";
        try {
            ReflectiveEMFUtils.eSet(targetEObject, "urgency", urgency);
        } catch (ReflectiveException e) {
            throw new IllegalStateException("Failed to set urgency", e);
        }
    } else {
        super.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);
    }
}
```

(Add the imports `com.humanfactor.emf.emodel.epackage.util.ReflectiveEMFUtils` and
`…ReflectiveException`.) The pattern is the corpus's own — guard on the class and
feature you're transforming, `eSet` the new value, and delegate everything else to
`super`. Because the source version is dynamic, you read/write reflectively; against a
*generated* source you could cast to the typed `Task` interface instead (the "type-safe
copiers" level-up in the On-Ramp).

Compile to confirm the whole thing hangs together — the generated copier extends
`BaseTaskVersionCopier`, the migrator references the copier, and the builder will
discover both:

```bash
mvn -o compile      # BUILD SUCCESS
```

---

## 7. Certify the step (`check-coverage`)

Compiling proves the code is *valid*; it doesn't prove the migrator actually *addresses*
every change in the delta. `check-coverage` closes that gap — it re-computes the delta
and checks each change is accounted for in the copier:

```bash
mvn com.humanfactor.emf:emodel-maven-plugin:check-coverage \
  -Demf.modelName=Task -Demf.sourceVersion=1.0.0 -Demf.targetVersion=1.1.0 \
  -Demf.nsUriBase=http://www.acme.com -Demf.modelFileBaseName=task \
  -Demf.basePackage=com.acme.tasks
```

```text
Copier: .../com/acme/tasks/upgrade/TaskUpgradeNameMatchingCopierV1_0_0.java
Migration coverage: 2 addressed, 0 unaddressed
  OK - every change that needs hand-written migration is mentioned in the copier.
```

Two changes needed attention — the `priority → urgency` rename (handled by the
declaration + transform) and, paired against it, nothing left unaddressed. Add
`-Demf.failOnGap=true` and this becomes a build gate: forget to handle a change and the
build goes red.

---

## 8. Wiring is automatic

Here's the payoff of the scan-derived builder from §1. You added a version and a
migrator; you did **not** edit `TaskEvolutionBuilder`. At runtime:

- `buildEModelsFromScan("Task", "com.acme.tasks.migrator")` discovers **both** versions
  from the model resources (auto-detecting `1.0.0` as dynamic and, once you codegen it,
  `1.1.0` as generated), and
- discovers `TaskMigratorV1_0_0` just by its presence in the migrator package, linking
  the `1.0.0 → 1.1.0` step into the chain by its own source/target `nsURI`s.

So the lineage grows itself. The framework's multi-package reference,
`ScanningLibraryEvolutionBuilder` in the EModel test corpus, uses the exact same
mechanism; it keeps an explicit `buildEModels()` only because it wires *cross-package*
dependencies, which a single-package project like ours doesn't have.

> **Level-up — OSGi `plugin.xml`.** If your model ships as an Eclipse plugin, add
> `-Demf.pluginXml=path/to/plugin.xml` to `new-migrator` (or `reconcile-migrator`) and
> the goal also registers the migrator and advances the terminal-version URI in
> `plugin.xml` for you — the same idempotent edit, done textually.

---

## 9. Run an upgrade (`batch-upgrade`)

With the step in place, old instances can move forward. `batch-upgrade` streams a
directory of `1.0.0` instance files through the evolution and writes `1.1.0` files:

```bash
mvn com.humanfactor.emf:emodel-maven-plugin:batch-upgrade \
  -Demf.configurer=com.acme.tasks.TaskBatchUpgradeConfigurer \
  -Demf.input=./instances-old -Demf.output=./instances-new
```

The one app-specific piece is the **`BatchUpgradeConfigurer`** you name — a small class
with a public no-arg constructor that hands the goal a converter already wired to your
evolution:

```java
public class TaskBatchUpgradeConfigurer implements BatchUpgradeConfigurer {
    @Override
    public UpgradingURIConverter createConverter(ValidationPolicy policy) throws Exception {
        // Do the same bootstrap your app's interactive upgrade does:
        //   - build the EModelEvolution (new EModelEvolutionBuilderFactory(new TaskEvolutionBuilder()))
        //   - register packages + resource factories on a ResourceSet
        //   - construct an EModelEvolutionModelUpgrader (honour `policy`) and an UpgradingURIConverter
        //   - add the version content-handlers
        // then return the converter.
    }
    @Override public String getTargetContentType() { return "http://www.acme.com/Task/1.1.0"; }
    @Override public String getFileExtension()      { return "task"; }
}
```

The goal doesn't reconstruct this wiring because it's genuinely yours — it knows your
packages, resource factories, and how the version is stamped in each file. It loads your
configurer by name from the project's runtime classpath and drives the same
`BatchUpgradeCli` the command line uses. The corpus's standalone bootstrap
(`EModelRegistrySetup` + a builder) is the working reference to model yours on. Flags:
`-Demf.strict=true` fails a file whose migrated result is invalid instead of writing it;
`-Demf.ext` overrides the file extension; `-Demf.failOnError=true` fails the build on the
first bad file.

---

## 10. The loop, from here on

Every future version is the same short cycle — and only steps 2 and 4 need your
judgement:

1. `add-version` → scaffold the next Ecore.
2. **Shape the Ecore** into the new schema.
3. `diff-versions` → see the delta and the suggested scenario(s).
4. `new-migrator` → scaffold the copier+migrator (pass `-Demf.scenario` /
   `-Demf.featureRenames` from what the diff told you). **Fill in the hook(s).**
5. `check-coverage` → certify the step (make it a gate with `-Demf.failOnGap=true`).
6. Nothing to wire — the scan-derived builder picks up the new version and migrator.

### Re-running as the schema keeps moving (`reconcile-migrator`)

You rarely get a version's schema right on the first try. When you change the Ecore
*after* scaffolding the migrator, don't hand-reconcile — run `reconcile-migrator`. It's
delta-aware and, crucially, **non-destructive**: it refreshes the declared-rename block
and adds any newly-needed hook stubs, but never clobbers a hook body you've written.

```bash
mvn com.humanfactor.emf:emodel-maven-plugin:reconcile-migrator \
  -Demf.modelName=Task -Demf.sourceVersion=1.0.0 -Demf.targetVersion=1.1.0 \
  -Demf.basePackage=com.acme.tasks \
  -Demf.nsUriBase=http://www.acme.com -Demf.modelFileBaseName=task
```

```text
Delta implies scenario(s): post-copy-fixup
Merged into TaskUpgradeNameMatchingCopierV1_0_0.java: renames refreshed, no hooks added
Next: fill in the stubbed hook(s), then run check-coverage.
```

Run it on the copier you built in §6 and your `priority >= 5 ? "HIGH" : "LOW"` transform
is left exactly as you wrote it — only the managed rename block between the
`// >>> declared renames` / `// <<< declared renames` markers is the tool's to touch.
That's what makes iterating on a version safe: keep editing the Ecore, keep re-running
`reconcile-migrator`, and your hand-written migration logic survives every pass.

---

## Where to go next

- **[Live-Model Tutorial](EModel-Live-Model-Tutorial.md)** — the same lifecycle in the
  *other* shape: one living model (fixed path, version in its `nsURI`) advanced by
  `freeze-and-bump`, the way most shipping apps evolve. A full worked example, companion
  to this one.
- **[Developer On-Ramp](EModel-Developer-On-Ramp.md)** — the goal-by-goal reference,
  including the migration-scenario catalog, the rename-detector matchers, type-safe
  copiers against generated models, `lineage-doc`, and `freeze-and-bump`.
- **[Framework Specification](EModel-Framework-Specification.md)** — the runtime model:
  `EModelEvolution`, the migrator registry, and the upgrade pipeline that
  `batch-upgrade` drives.
- **[Example Walkthrough](EModel-Example-Walkthrough-Tutorial.md)** — the two shippable
  `Library` example projects (`examples/library-dynamic-example` and
  `examples/library-generated-example`): the same `0.5.0 → 2.4.0` lineage evolved two ways —
  reflective/`.ecore`-only vs. type-safe/generated — read side by side.
- **The EModel test corpus** (`test/…`) — a real multi-version, multi-package evolution
  (the `Library` model, `0.5.0 → 2.4.0`) with a scan-derived builder and nine migrators;
  the closest thing to a fully worked, production-shaped example.
