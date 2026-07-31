/**
 * <b>Inputs</b> — the plain-data specs and config enums that describe <em>what</em> to generate, which the
 * {@code scaffold} and {@code engine} layers turn into files or results.
 * <p>
 * {@link com.humanfactor.emf.tools.spec.EModelProjectSpec} (model identity, packaging, split shape) is the
 * root spec a whole project is scaffolded from; {@link com.humanfactor.emf.tools.spec.VersionSpec},
 * {@link com.humanfactor.emf.tools.spec.MigratorSpec}, {@link com.humanfactor.emf.tools.spec.FreezeAndBumpSpec}
 * and {@link com.humanfactor.emf.tools.spec.EvolutionWiringSpec} carry the inputs for the corresponding
 * operations. {@link com.humanfactor.emf.tools.spec.CopierStyle} and
 * {@link com.humanfactor.emf.tools.spec.MigrationScenario} are the config enums those specs and the schema
 * diff select among. Builders with public setters, no behaviour — safe to construct from a mojo, a wizard, or a test.
 */
package com.humanfactor.emf.tools.spec;
