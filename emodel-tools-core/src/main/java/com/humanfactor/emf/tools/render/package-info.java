/**
 * <b>Artifact projections + reconcile</b> — renders the framework-managed bundle files (other than
 * {@code plugin.xml}) from the canonical model, and reconciles them additively against what is on disk.
 * <p>
 * Each managed file has a {@code Model}/{@code Renderer}/{@code Plan} trio:
 * {@link com.humanfactor.emf.tools.render.ManifestModel} / {@link com.humanfactor.emf.tools.render.ManifestRenderer}
 * / {@link com.humanfactor.emf.tools.render.ManifestPlan} for {@code META-INF/MANIFEST.MF}, and the matching
 * {@code BuildProperties*} for {@code build.properties}; {@link com.humanfactor.emf.tools.render.GenmodelRenderer}
 * re-stamps a genmodel from {@link com.humanfactor.emf.tools.render.GenmodelModel}. Unlike the wholesale
 * {@code plugin.xml} render, these reconcile <em>additively</em> (they preserve hand-authored content).
 * {@link com.humanfactor.emf.tools.render.BundleLayout} (file locations) and
 * {@link com.humanfactor.emf.tools.render.BundleDependencies} (require/export content) feed the renderers, and
 * {@link com.humanfactor.emf.tools.render.ProjectReconcile} composes all the plans into one plan/apply pass.
 */
package com.humanfactor.emf.tools.render;
