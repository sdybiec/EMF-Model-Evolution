# EModel Tutorial: evolving a live model (`freeze-and-bump`)

This is a companion to the [main tutorial](EModel-Tutorial.md). That one walks the
**snapshot-ahead** shape: every version is its own frozen versioned folder, and
`add-version` grows the tree by adding another one. This one walks the other shape — the
**live-model** shape most shipping applications actually use — where the newest schema is
a single *living model* — always the current version — your code compiles against, and
every older version is preserved as a frozen snapshot behind it. The one command that
moves a live model forward is `freeze-and-bump`.

A word on the name. The living model is *not* unversioned — its `nsURI` carries a version
like any EMF package, and `freeze-and-bump` advances exactly that. What makes it "living"
is that its **path and package name are version-free**: it stays at one fixed location
(`model/widget.ecore`, package `widget`) as versions roll, with only its `nsURI` moving.
The frozen snapshots are the opposite — **version-stamped** in both path
(`acme.com/Widget/1.0.0/`) and package name (`widget100`).

Read the main tutorial first; this document assumes it (and EMF generally), and it reuses
the same goals — `diff-versions`, `check-coverage`, `reconcile-migrator` — without
re-explaining them. What's new here is the *shape* and the single goal that manages it.

The running example is a **`Widget`** model:

| version | schema |
|---------|--------|
| `1.0.0` | `Widget { label : EString, size : EInt }` |
| `2.0.0` | `Widget { label : EString, dimension : EString, archived : EBoolean }` |

The `1.0.0 → 2.0.0` step carries the same three change shapes as the main tutorial (a
rename-with-retype `size:EInt → dimension:EString`, a pure addition `archived:EBoolean`,
and a carried-over `label`) — deliberately, so the *migration* is familiar and the
spotlight stays on the live-model lifecycle. The console excerpts below are real output
from running the flow end-to-end.

---

## When to choose this shape

Both shapes place "the current model" differently:

- **Snapshot-ahead** (main tutorial) — the living model stays put and each new version is
  added as another frozen versioned package. The Library **test corpus** works this way
  (`test.model.library` stays at 2.3.0 while 2.4.0 is a new frozen `library240`).
  Convenient for a fixed corpus.
- **Live-model / freeze-and-bump** (this tutorial) — the newest schema is the
  *living* `.ecore` (and generated Java) your application compiles against — always the
  current version, kept at a fixed, version-free path; each older version is a frozen,
  version-stamped snapshot a migrator can still read.
  This is the natural shape for a shipping app, where "current" should always be the
  newest and your code shouldn't have to name a version to use the model.

If your application has a single `widget.ecore` it edits in place and generates code
from, you're in the live-model shape. Read on.

---

## 0. The starting point

A live-model project has one **living** model — the `.ecore` and its `.genmodel` — at a
fixed, version-free path under a flat model directory, plus the generated Java the app compiles
against and the standard EModel scaffolding (a base copier and an evolution builder, as
the [archetype](EModel-Tutorial.md#1-create-the-project-archetypegenerate) produces):

```
widget-model/src/main/
├── java/com/acme/model/
│   ├── widget/…                          generated Java for the living Widget package
│   ├── upgrade/BaseWidgetVersionCopier.java
│   └── builder/WidgetEvolutionBuilder.java
└── resources/model/
    ├── widget.ecore        nsURI = http://acme.com/Widget/1.0.0   ← the living model
    └── widget.genmodel
```

`widget.ecore` at this point:

```xml
<ecore:EPackage … name="widget" nsURI="http://acme.com/Widget/1.0.0" nsPrefix="widget">
  <eClassifiers xsi:type="ecore:EClass" name="Widget">
    <eStructuralFeatures xsi:type="ecore:EAttribute" name="label"
        eType="ecore:EDataType …#//EString"/>
    <eStructuralFeatures xsi:type="ecore:EAttribute" name="size"
        eType="ecore:EDataType …#//EInt"/>
  </eClassifiers>
</ecore:EPackage>
```

Now `2.0.0` is due. In the live-model shape you do **not** hand-copy the Ecore into a
`1.0.0/` folder and then edit — that's the sequence that's easy to get wrong (more on
that below). You run one goal.

---

## 1. The one command (`freeze-and-bump`)

```bash
mvn com.humanfactor.emf:emodel-maven-plugin:freeze-and-bump \
  -Demf.modelName=Widget -Demf.newVersion=2.0.0 \
  -Demf.basePackage=com.acme.model \
  -Demf.livingEcore=src/main/resources/model/widget.ecore \
  -Demf.livingGenmodel=src/main/resources/model/widget.genmodel \
  -Demf.scenario=attribute-transform
```

```text
freeze-and-bump Widget: froze 1.0.0, bumped living model to 2.0.0
  froze schema 1.0.0 into: .../model/acme.com/Widget/1.0.0/widget.ecore
  froze schema 1.0.0 into: .../model/acme.com/Widget/1.0.0/widget.genmodel
  bumped nsURI -> 2.0.0 in .../model/widget.ecore
  scaffolded migrator: .../com/acme/model/upgrade/WidgetUpgradeNameMatchingCopierV1_0_0.java
  scaffolded migrator: .../com/acme/model/migrator/WidgetMigratorV1_0_0.java
Next: (1) edit the living .ecore to the new 2.0.0 schema and regenerate it;
      (2) run codegen on the frozen 1.0.0 genmodel to produce the snapshot's Java;
      (3) implement the copier's migration hooks.
```

One command, three order-sensitive steps done for you. Here's the project **before** and
**after**, side by side — read it as a diff, because the important change is *in place*:

**Before:**

```
src/main/
├── java/com/acme/model/
│   ├── widget/…
│   ├── upgrade/BaseWidgetVersionCopier.java
│   └── builder/WidgetEvolutionBuilder.java
└── resources/model/
    ├── widget.ecore        nsURI = http://acme.com/Widget/1.0.0
    └── widget.genmodel
```

**After:**

```
src/main/
├── java/com/acme/model/
│   ├── widget/…
│   ├── upgrade/BaseWidgetVersionCopier.java
│   ├── upgrade/WidgetUpgradeNameMatchingCopierV1_0_0.java   ← 3. scaffold: the step's copier
│   ├── migrator/WidgetMigratorV1_0_0.java                   ← 3. scaffold: registers 1.0.0 → 2.0.0
│   └── builder/WidgetEvolutionBuilder.java
└── resources/model/
    ├── widget.ecore        nsURI = http://acme.com/Widget/2.0.0   ← 2. BUMP: same file, nsURI advanced ▲
    ├── widget.genmodel
    └── acme.com/Widget/1.0.0/                                ← 1. FREEZE: the old schema, preserved
        ├── widget.ecore    nsURI = http://acme.com/Widget/1.0.0  (root package renamed widget → widget100)
        └── widget.genmodel
```

The three numbered steps:

1. **Freeze** — the living Ecore is read into memory *first*, then written as a snapshot
   under `acme.com/Widget/1.0.0/`. Its `nsURI` stays the *outgoing* version (`1.0.0`), but
   its root EPackage is renamed `widget → widget100` so the frozen package can coexist
   with the living `widget` package on one classpath. The living `.genmodel` is frozen
   beside it, with its relative references (`foreignModel`, `ecorePackage`) intact — so it
   still points at the frozen `widget.ecore` next to it.
2. **Bump** — the living Ecore's root `nsURI` is rewritten in place to `2.0.0`. It's a
   targeted edit: the file stays where it is, keeps its version-free `widget` package name,
   and the only change is the `nsURI` line.
3. **Scaffold** — a copier/migrator pair for the `1.0.0 → 2.0.0` step, exactly like
   `new-migrator` (and honouring `-Demf.scenario` the same way).

---

## 2. What just happened, and why it's safe

The payoff is two `widget.ecore` files that now coexist, each pinned to its version:

| file | nsURI | root package |
|------|-------|--------------|
| `model/widget.ecore` (living) | `2.0.0` | `widget` |
| `model/acme.com/Widget/1.0.0/widget.ecore` (frozen) | `1.0.0` | `widget100` |

That table *is* the live-model shape: **newest = the living file; every older version = a
frozen snapshot** a migrator can still read. Because version identity is the `nsURI`, the
freeze keeping `1.0.0` and the bump advancing the living file to `2.0.0` means the two
schemas never collide.

**This is why it's a goal and not three manual steps.** Two of the three are easy to get
wrong by hand:

```
✓  freeze (captures 1.0.0)  →  bump nsURI to 2.0.0  →  edit schema      snapshot = 1.0.0 ✓
✗  edit schema to 2.0.0     →  freeze                                   snapshot = 2.0.0 ✗
✗  freeze  →  edit schema  (forgot to bump)                            two schemas, one nsURI ✗
```

- **Freeze before you edit.** The snapshot is taken from the pre-edit content, so it can
  never capture a half-finished new schema. Freeze *after* editing and your "1.0.0"
  snapshot silently holds the 2.0.0 shape — and old instances become unreadable.
- **Bump the living nsURI.** Skip it and two schemas claim one `nsURI`; since identity
  *is* the `nsURI`, they collide at runtime.

`freeze-and-bump` does all three in the correct order from a single read of the living
Ecore, so neither mistake is possible.

---

## 3. The creative work

The goal stops where judgement begins. The `Next:` line in its output lists the three
things only you can do:

### (a) Edit the living Ecore to the real 2.0.0 schema, and regenerate

The bump only moved the `nsURI`; the *schema* is still the old one. Edit
`model/widget.ecore` into the actual new shape — rename `size` to `dimension` (and change
its type to `EString`), add `archived`:

```xml
<ecore:EPackage … name="widget" nsURI="http://acme.com/Widget/2.0.0" nsPrefix="widget">
  <eClassifiers xsi:type="ecore:EClass" name="Widget">
    <eStructuralFeatures … name="label"     eType="…#//EString"/>
    <eStructuralFeatures … name="dimension" eType="…#//EString"/>
    <eStructuralFeatures … name="archived"  eType="…#//EBoolean"/>
  </eClassifiers>
</ecore:EPackage>
```

Then regenerate the living package's Java from its genmodel so `com.acme.model.widget`
reflects the new schema.

### (b) Codegen the frozen snapshot

The frozen `widget100` package needs its Java too — that's what the copier reads old
instances as. Run codegen on `acme.com/Widget/1.0.0/widget.genmodel`; because the frozen
EPackage was renamed `widget100`, its generated classes land in `com.acme.model.widget100`
(the base package is unchanged; the package *name* carries the version). See
[Headless Code Generation](Headless-Code-Generation.md) and the
[codegen plugin](EMF-Codegen-Maven-Plugin.md) for the goal.

### (c) Implement the copier hook

Here's the live-model advantage. Because both sides are *generated*, `freeze-and-bump`
scaffolds a **type-safe** copier — it casts the source and target to the concrete classes
instead of reflective `eGet`/`eSet`. As generated:

```java
import com.acme.model.widget100.Widget;   // the frozen 1.0.0 source type

public class WidgetUpgradeNameMatchingCopierV1_0_0 extends BaseWidgetVersionCopier {
    …
    @Override
    protected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject, EObject targetEObject) {
        Widget source = (Widget) sourceEObject;
        com.acme.model.widget.Widget target = (com.acme.model.widget.Widget) targetEObject;
        // TODO transform the changed attribute for the v1.0.0 -> v2.0.0 delta.
        super.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);
    }
    …
}
```

Note the two types: `widget100.Widget` (frozen source) and `widget.Widget` (living
target). Fill in the one transform — `size:EInt` becomes `dimension:EString` — with typed
getters and setters, no reflection:

```java
@Override
protected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject, EObject targetEObject) {
    Widget source = (Widget) sourceEObject;
    com.acme.model.widget.Widget target = (com.acme.model.widget.Widget) targetEObject;
    if (sourceEAttribute.getName().equals("size")) {
        target.setDimension(source.getSize() >= 10 ? "LARGE" : "SMALL");
    } else {
        super.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);   // label carries over
    }
}
```

`archived` needs no code — it's a new field and new instances get its default (`false`).

---

## 4. Verify the step (`check-coverage`)

Point `check-coverage` at the frozen source, the living target, and your copier. The live
layout isn't the corpus convention (the target is the living file at its fixed,
version-free path), so pass the paths explicitly rather than by `modelName`/`version`:

```bash
mvn com.humanfactor.emf:emodel-maven-plugin:check-coverage \
  -Demf.sourceEcore=src/main/resources/model/acme.com/Widget/1.0.0/widget.ecore \
  -Demf.targetEcore=src/main/resources/model/widget.ecore \
  -Demf.copierSource=src/main/java/com/acme/model/upgrade/WidgetUpgradeNameMatchingCopierV1_0_0.java
```

```text
Migration coverage: 1 addressed, 1 unaddressed
  Unaddressed changes (the copier does not appear to handle these):
    + feature: Widget.archived  (EBoolean [0..1])  [scenario: post-copy-fixup]
```

Read this correctly. `check-coverage` is a **textual heuristic**: it pairs the removed
`size` with the added `dimension` as a rename and sees your copier mention both, so that's
*addressed*. It then flags `archived` as *unaddressed* simply because your copier never
names it — which is true, and intentional. A pure addition with a sensible default is
genuine no-op migration; the heuristic can't know that, so it surfaces it for you to
confirm. `unaddressed` means "look at this," not "you have a bug."

If you want a green build gate anyway (`-Demf.failOnGap=true` turns unaddressed into a
build failure), make the intent explicit in the copier — a one-line `finalize` that
acknowledges `archived`, or an explicit `target.setArchived(false)` — and it becomes
*addressed*. The point of the gate is that *every* change was consciously considered; a
deliberate no-op counts, once it's written down.

---

## 5. Wiring and running

From here the live-model shape rejoins the main tutorial. The scaffolded
`WidgetMigratorV1_0_0` registers itself by its **source** `nsURI` (`.../Widget/1.0.0`),
so a scan-derived `WidgetEvolutionBuilder` discovers it the same way the main tutorial's
builder discovers its migrators — you edited no wiring. Old `1.0.0` instances then upgrade
to the living `2.0.0` schema through the same `batch-upgrade` path and
`BatchUpgradeConfigurer` described in
[the main tutorial's §9](EModel-Tutorial.md#9-run-an-upgrade-batch-upgrade).

The next version is the same one command again: when `3.0.0` is due, `freeze-and-bump`
freezes today's living `2.0.0` into `acme.com/Widget/2.0.0/` (as `widget200`), bumps the
living file to `3.0.0`, and scaffolds the `2.0.0 → 3.0.0` migrator. The living file keeps
moving; the snapshots accumulate behind it.

> **Iterating within a version (`reconcile-migrator`).** As you refine the `2.0.0` schema
> after scaffolding, re-run [`reconcile-migrator`](EModel-Tutorial.md#10-the-loop-from-here-on)
> against the frozen source and living target (same explicit-path style as
> `check-coverage` above). It refreshes the managed blocks and adds any newly-needed hook
> stubs without touching the transform you wrote in step 3(c).

---

## Level-up: multi-package live models

A model that spans several packages — a primary `widget.ecore` that references a
dependent `part.ecore`, sharing one genmodel — freezes with
`-Demf.additionalEcores=part.ecore` (comma-separated for more):

```bash
mvn com.humanfactor.emf:emodel-maven-plugin:freeze-and-bump \
  -Demf.modelName=Widget -Demf.newVersion=2.0.0 -Demf.basePackage=com.acme.model \
  -Demf.livingEcore=src/main/resources/model/widget.ecore \
  -Demf.livingGenmodel=src/main/resources/model/widget.genmodel \
  -Demf.additionalEcores=src/main/resources/model/part.ecore
```

Each dependent is frozen at *its own* current version into its own
`acme.com/<Package>/<version>/` snapshot and is **not** bumped — only the primary version
moves. Every cross-Ecore reference is retargeted into the frozen dirs: the primary's
references into the dependent and the shared genmodel's `genPackage` references both
become `../../<Package>/<version>/…` (all snapshots sit at the same depth, so the relative
hop is always `../../`). The frozen genmodel then codegens all the snapshot packages as
one. A dependent that itself changes gets its own `freeze-and-bump` run. See the
[On-Ramp's §5](EModel-Developer-On-Ramp.md) for the full multi-package walkthrough.

---

## Where to go next

- **[Main tutorial](EModel-Tutorial.md)** — the snapshot-ahead shape and the goals this
  document reuses (`diff-versions`, `check-coverage`, `reconcile-migrator`,
  `batch-upgrade`), plus the runtime wiring in full.
- **[Developer On-Ramp](EModel-Developer-On-Ramp.md)** — the goal-by-goal reference,
  including `freeze-and-bump`'s §5 and the migration-scenario catalog.
- **[Headless Code Generation](Headless-Code-Generation.md)** — running codegen on the
  living and frozen genmodels (steps 3(a) and 3(b)).
