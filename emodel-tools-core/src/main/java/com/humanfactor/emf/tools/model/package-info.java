/**
 * <b>Canonical model</b> — the {@link com.humanfactor.emf.tools.model.Lineage} that every artifact is a
 * projection of, plus its {@code plugin.xml} rendering (the framework's own native registration format).
 * <p>
 * {@link com.humanfactor.emf.tools.model.Lineage} is the source of truth (versions, kinds, migrator steps,
 * nsURIs); {@link com.humanfactor.emf.tools.model.LineageIdentity} carries its naming; and
 * {@link com.humanfactor.emf.tools.model.LineageImporter} reconstructs a lineage back out of an existing
 * project's {@code plugin.xml}. The {@link com.humanfactor.emf.tools.model.PluginXmlModel} /
 * {@link com.humanfactor.emf.tools.model.PluginXmlRenderer} pair render the lineage to {@code plugin.xml}
 * wholesale (render-don't-patch), {@link com.humanfactor.emf.tools.model.PluginXmlDiff} reports the drift, and
 * {@link com.humanfactor.emf.tools.model.LineagePlan} is the plan/apply reconcile for it.
 * {@link com.humanfactor.emf.tools.model.LineageDoctor} checks the lineage for internal consistency.
 */
package com.humanfactor.emf.tools.model;
