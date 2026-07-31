/**
 * <b>Project inspection</b> — reads an existing on-disk EModel project: where its source and corpus live,
 * which versions it declares, and the settings the framework recorded about it.
 * <p>
 * {@link com.humanfactor.emf.tools.project.ProjectLayout} and
 * {@link com.humanfactor.emf.tools.project.SplitLayout} resolve the file locations (a plain project vs. a
 * living/legacy/migration split); {@link com.humanfactor.emf.tools.project.EModelSettings} is the typed view
 * of the {@code .settings} the framework writes; {@link com.humanfactor.emf.tools.project.ModelDiscovery} and
 * {@link com.humanfactor.emf.tools.project.GenmodelDiscovery} enumerate the Ecore/genmodel corpus; and
 * {@link com.humanfactor.emf.tools.project.ModelIntrospector} distils it into the facts
 * ({@code ModelFacts}) an adopt/scaffold needs. Read-only — no files are written here.
 */
package com.humanfactor.emf.tools.project;
