/**
 * <b>Operations</b> — the transforms, checks and reports that <em>do</em> something to a model or lineage,
 * as opposed to the pure generators in {@code scaffold}.
 * <p>
 * Schema evolution: {@link com.humanfactor.emf.tools.engine.FreezeAndBumpEngine} (one-step live-model
 * evolution), {@link com.humanfactor.emf.tools.engine.LegacySplitExtractEngine} (extract a single project into
 * a living/legacy/migration reactor), {@link com.humanfactor.emf.tools.engine.EvolutionWiringEngine} (wire the
 * {@code plugin.xml} migrator/terminal registrations), and {@link com.humanfactor.emf.tools.engine.SchemaDiffEngine}
 * (version diff with rename detection). Checks/reports: {@link com.humanfactor.emf.tools.engine.ProjectCheckEngine}
 * (the doctor invariants surfaced as markers), {@link com.humanfactor.emf.tools.engine.MigrationCoverageEngine},
 * {@link com.humanfactor.emf.tools.engine.SchemaShapeLintEngine},
 * {@link com.humanfactor.emf.tools.engine.EvolutionResourceCheckEngine},
 * {@link com.humanfactor.emf.tools.engine.LineageIntegrityEngine} and the {@code Lineage*Engine} reporters;
 * plus {@link com.humanfactor.emf.tools.engine.SampleInstanceEngine} for schema-derived test instances. The
 * {@code emodel-maven-plugin} mojos and the Eclipse UI are thin adapters over these.
 */
package com.humanfactor.emf.tools.engine;
