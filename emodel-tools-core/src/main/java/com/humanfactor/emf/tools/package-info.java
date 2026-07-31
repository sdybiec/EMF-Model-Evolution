/**
 * The <b>authoring engines</b> — plain-Java, dependency-free (no Maven, no Eclipse) logic that backs
 * every scaffolding/analysis goal, so the Maven mojos, a future Eclipse wizard, and tests can all
 * drive the same code with no duplication.
 * <p>
 * The pattern is a {@code *Spec} (inputs) + {@code *Scaffold}/{@code *Engine} (renders files or
 * computes a result). Grouped by what they do:
 * <ul>
 * <li><b>Scaffold new artifacts</b> — {@link com.humanfactor.emf.tools.scaffold.ProjectScaffold},
 * {@link com.humanfactor.emf.tools.scaffold.VersionScaffold} (add-version),
 * {@link com.humanfactor.emf.tools.scaffold.MigratorScaffold} (new-migrator, incl. type-safe copiers and
 * generate-or-merge reconcile), {@link com.humanfactor.emf.tools.scaffold.MigrationTestScaffold},
 * {@link com.humanfactor.emf.tools.scaffold.RuntimeAdapterScaffold} (the {@code <Model>Upgrade} facade),
 * {@link com.humanfactor.emf.tools.scaffold.AdoptionScaffold} (brown-field adopt),
 * {@link com.humanfactor.emf.tools.engine.SampleInstanceEngine} (schema-derived test instances — a minimal
 * fixture, or a size-parameterized deep one for performance/memory tests).</li>
 * <li><b>Analyze / evolve schema</b> — {@link com.humanfactor.emf.tools.engine.SchemaDiffEngine} /
 * {@link com.humanfactor.emf.tools.detect.SchemaDelta} (version diff with rename/move detection),
 * {@link com.humanfactor.emf.tools.engine.FreezeAndBumpEngine} (one-step live-model evolution),
 * {@link com.humanfactor.emf.tools.engine.MigrationCoverageEngine}, the {@link com.humanfactor.emf.tools.detect.RenameDetector}
 * SPI and its implementations.</li>
 * <li><b>Report / guard the lineage</b> — {@link com.humanfactor.emf.tools.engine.LineageDocEngine},
 * {@link com.humanfactor.emf.tools.engine.LineageStatusEngine}, {@link com.humanfactor.emf.tools.engine.LineageIntegrityEngine},
 * {@link com.humanfactor.emf.tools.engine.ProjectCheckEngine}, {@link com.humanfactor.emf.tools.engine.CopierTargetGuardEngine},
 * {@link com.humanfactor.emf.tools.engine.SchemaShapeLintEngine} (performance-risky schema shapes),
 * {@link com.humanfactor.emf.tools.engine.EvolutionResourceCheckEngine} (stale {@code .evolution} snapshot).</li>
 * <li><b>Introspect / discover</b> — {@link com.humanfactor.emf.tools.project.ModelIntrospector},
 * {@link com.humanfactor.emf.tools.project.ModelDiscovery}, {@link com.humanfactor.emf.tools.identity.Version}.</li>
 * </ul>
 * The {@code emodel-maven-plugin} mojos are thin adapters over these engines; the EMF Compare rename
 * detector lives in the separate {@code emodel-tools-compare} module to keep this one dependency-free.
 */
package com.humanfactor.emf.tools;
