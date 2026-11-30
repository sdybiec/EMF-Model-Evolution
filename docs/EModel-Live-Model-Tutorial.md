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
instances as. Because the frozen EPackage was renamed `widget100`, its generated classes
land in `com.acme.model.widget100` (the base package is unchanged; the package *name*
carries the version). The one command that codegens **every** version's genmodel — the
living one and all the frozen snapshots — is:

```bash
mvn com.humanfactor.modelforge:modelforge-maven-plugin:1.0.5:generate-all \
  -Demf.modelDirectory=src/main/resources/model -Demf.outputDirectory=src/main/java
```

It finds each `.genmodel` and generates it in its own isolated classloader, so `widget100`,
`widget200`, … and the living `widget` all land in their own packages under `src/main/java`
in one run. See [Headless Code Generation](Headless-Code-Generation.md) and the
[ModelForge code generator](EMF-Codegen-Maven-Plugin.md) for the single-genmodel `generate` goal and
how to resolve it.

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

The next version is the same one command again — and running it a second time is what
makes the snapshot pattern legible, so let's do it.

---

## 6. A second step: 2.0.0 → 3.0.0

Say `3.0.0` renames `label → name` and adds `owner : EString`. Bump the living model
again — same command, now against today's living `2.0.0`:

```bash
mvn com.humanfactor.emf:emodel-maven-plugin:freeze-and-bump \
  -Demf.modelName=Widget -Demf.newVersion=3.0.0 \
  -Demf.basePackage=com.acme.model \
  -Demf.livingEcore=src/main/resources/model/widget.ecore \
  -Demf.livingGenmodel=src/main/resources/model/widget.genmodel \
  -Demf.scenario=attribute-transform
```

```text
freeze-and-bump Widget: froze 2.0.0, bumped living model to 3.0.0
  froze schema 2.0.0 into: .../model/acme.com/Widget/2.0.0/widget.ecore
  froze schema 2.0.0 into: .../model/acme.com/Widget/2.0.0/widget.genmodel
  bumped nsURI -> 3.0.0 in .../model/widget.ecore
  scaffolded migrator: .../upgrade/WidgetUpgradeNameMatchingCopierV2_0_0.java
  scaffolded migrator: .../migrator/WidgetMigratorV2_0_0.java
```

Now the shape is unmistakable: **one living model, one frozen snapshot per past version.**

```
src/main/resources/model/
├── widget.ecore            nsURI = http://acme.com/Widget/3.0.0   ← living (current)
├── widget.genmodel
├── acme.com/Widget/1.0.0/                                          ← frozen 1.0.0
│   ├── widget.ecore        (root package widget100)
│   └── widget.genmodel
└── acme.com/Widget/2.0.0/                                          ← frozen 2.0.0
    ├── widget.ecore        (root package widget200)
    └── widget.genmodel
```

Every snapshot's Ecore renamed its root package to `widget<digits>`, so once you codegen
each one (step 3(b)), its generated classes land in a **version-stamped** Java package,
while the living model's classes stay in the version-free one:

```
src/main/java/com/acme/model/
├── widget/                 generated: the living 3.0.0 model     (version-free package)
│   ├── Widget.java  WidgetFactory.java  WidgetPackage.java
│   └── impl/…  util/…
├── widget100/              generated: the frozen 1.0.0 snapshot  (codegen'd at the first bump)
│   ├── Widget.java  WidgetFactory.java  WidgetPackage.java
│   └── impl/…  util/…
├── widget200/              generated: the frozen 2.0.0 snapshot  (codegen'd at this bump)
│   ├── Widget.java  WidgetFactory.java  WidgetPackage.java
│   └── impl/…  util/…
├── upgrade/
│   ├── BaseWidgetVersionCopier.java
│   ├── WidgetUpgradeNameMatchingCopierV1_0_0.java   1.0.0 → 2.0.0
│   └── WidgetUpgradeNameMatchingCopierV2_0_0.java   2.0.0 → 3.0.0   ← new
└── migrator/
    ├── WidgetMigratorV1_0_0.java
    └── WidgetMigratorV2_0_0.java                    ← new (registers source nsURI .../2.0.0)
```

That's the whole point of the version-stamped names: `widget100`, `widget200`, and the
living `widget` are three *distinct* generated packages that coexist on one classpath, so
a migrator can hold a `1.0.0` object and a `2.0.0` object — different Java types — in the
same method.

### When to use a type-safe migrator

The new copier casts to those concrete classes — its source is the frozen `widget200`,
its target the living `widget`:

```java
import com.acme.model.widget200.Widget;   // frozen 2.0.0 source

public class WidgetUpgradeNameMatchingCopierV2_0_0 extends BaseWidgetVersionCopier {
    @Override
    protected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject, EObject targetEObject) {
        Widget source = (Widget) sourceEObject;                                 // widget200 (2.0.0)
        com.acme.model.widget.Widget target = (com.acme.model.widget.Widget) targetEObject;  // living (3.0.0)
        if (sourceEAttribute.getName().equals("label")) {
            target.setName(source.getLabel());        // renamed label -> name, compiler-checked
        } else {
            super.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);  // dimension, archived carry over
        }
    }
    …
}
```

`freeze-and-bump` always makes the scaffolded copier **type-safe against the living
package**, because the step it generates is the *terminal* one — the step that produces the
model you're actively developing against. That's exactly where type-safe pays off:
compiler-checked getters and setters for the classes your application already uses.

But a type-safe copier is **pinned to a package name**, and the living package name moves
on every bump. Look at the step you scaffolded *last* time,
`WidgetUpgradeNameMatchingCopierV1_0_0` (the `1.0.0 → 2.0.0` step): after the first bump its
target cast was `com.acme.model.widget.Widget` — the living package, then at `2.0.0`. This
second bump advanced that living package to `3.0.0`, but the `1.0.0 → 2.0.0` step must still
produce a **2.0.0** object, whose generated classes now live in the frozen `widget200`. Left
alone, that copier would cast a `widget200.Widget` to `widget.Widget` (3.0.0) at runtime — a
`ClassCastException`.

**`freeze-and-bump` reconciles this for you, as part of the bump.** Right after it freezes
`2.0.0` into `widget200`, it re-points the previous terminal copier's target off the living
package and onto that snapshot — you saw it in the output:

```text
  re-pointed the previous terminal copier to the frozen 2.0.0 snapshot: …/WidgetUpgradeNameMatchingCopierV1_0_0.java
```

So after the bump, the two copiers are each correctly pinned — with no edit from you:

```java
// V1_0_0  (1.0.0 -> 2.0.0)   — re-pointed automatically
Widget source = (Widget) sourceEObject;                                        // widget100 (1.0.0)
com.acme.model.widget200.Widget target = (com.acme.model.widget200.Widget) targetEObject;  // frozen 2.0.0

// V2_0_0  (2.0.0 -> 3.0.0)   — the new terminal, still targets the living package
Widget source = (Widget) sourceEObject;                                        // widget200 (2.0.0)
com.acme.model.widget.Widget target = (com.acme.model.widget.Widget) targetEObject;        // living (3.0.0)
```

It's a safe, mechanical rename (the frozen classes keep the same simple names), it touches
only the one copier whose migrator targets the just-frozen version, and it's a no-op if that
copier is already reflective or already re-pointed. The invariant it maintains: **exactly one
copier — the terminal — targets the living package; every earlier one targets its frozen
snapshot.**

So the rule of thumb is now mostly automated:

- **The terminal step → type-safe**, against the living package. `freeze-and-bump` scaffolds
  it this way and re-points it to its snapshot on the next bump; you only fill in transforms.
- **Prefer reflective for steps you'll hand-maintain across a long lineage.** A reflective
  (name-matching) copier — `ReflectiveEMFUtils.eGet`/`eSet`, no generated imports — takes its
  target from the target EModel's descriptor, so it isn't pinned to a package name at all and
  works even if that version was never codegen'd. This is why the EModel corpus keeps its
  intermediate steps reflective. If you prefer that convention wholesale, scaffold reflective
  copiers from the start with `-Demf.copierStyle=reflective` (no re-point is ever needed, since a
  reflective copier isn't pinned to a package name) — trading the compiler-checked accessors on the
  step you're actively developing.

And to be sure nothing slips through — a hand-authored copier, or one left stale because you
passed `-Demf.repointPrevious=false` — run the guard in CI:

```bash
mvn com.humanfactor.emf:emodel-maven-plugin:check-copier-targets \
  -Demf.basePackage=com.acme.model \
  -Demf.livingEcore=src/main/resources/model/widget.ecore
```

It fails the build if any non-terminal copier is still type-safe against the living package,
turning that latent runtime `ClassCastException` into a red build. On the chain above it's green;
disable the auto re-point and it flags the `1.0.0 → 2.0.0` copier by name.

> **Iterating within a version (`reconcile-migrator`).** While you refine the `3.0.0`
> schema after scaffolding, re-run [`reconcile-migrator`](EModel-Tutorial.md#10-the-loop-from-here-on)
> against the frozen source and living target (the explicit-path style from §4). It
> refreshes the managed blocks and adds any newly-needed hook stubs without touching the
> transform you wrote by hand.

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
