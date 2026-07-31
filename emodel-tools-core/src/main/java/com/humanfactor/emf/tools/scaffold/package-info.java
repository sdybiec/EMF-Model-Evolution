/**
 * <b>Generators</b> — turn a {@code spec} into a fresh set of files: a whole project, a new version, a
 * migrator, a runtime adapter, or the example models.
 * <p>
 * {@link com.humanfactor.emf.tools.scaffold.ProjectScaffold} is the entry point that lays out a whole reactor
 * (green-field, example, or living/legacy/migration split), dispatching to
 * {@link com.humanfactor.emf.tools.scaffold.TychoScaffold} / {@link com.humanfactor.emf.tools.scaffold.PdeScaffold}
 * for Tycho/native-PDE packaging and to {@link com.humanfactor.emf.tools.scaffold.AdoptionScaffold} for
 * brown-field adopt. {@link com.humanfactor.emf.tools.scaffold.VersionScaffold},
 * {@link com.humanfactor.emf.tools.scaffold.MigratorScaffold},
 * {@link com.humanfactor.emf.tools.scaffold.MigrationTestScaffold} and
 * {@link com.humanfactor.emf.tools.scaffold.RuntimeAdapterScaffold} render the per-operation artifacts, and
 * {@link com.humanfactor.emf.tools.scaffold.DotProjectBuilder} / {@link com.humanfactor.emf.tools.scaffold.PomBuilder}
 * are the shared IDE-file / pom builders. Pure string rendering — no Maven or Eclipse dependency.
 */
package com.humanfactor.emf.tools.scaffold;
