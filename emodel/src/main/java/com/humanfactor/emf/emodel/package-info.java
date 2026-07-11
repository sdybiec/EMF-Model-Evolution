/**
 * The <b>EModel metamodel</b> — the vocabulary the whole framework is expressed in. These types are
 * the EMF-generated model API for {@code model/emodel.ecore} (regenerate with
 * {@code mvn -pl emodel -Pgenerate-model generate-sources}; do not hand-edit the {@code *Impl}
 * classes as the authoritative change) plus a few hand-written companions ({@code EModelPlugin},
 * {@code util/*}).
 * <p>
 * The core object graph a lineage is built from:
 * <ul>
 * <li>{@link com.humanfactor.emf.emodel.EModelEvolution} — the root: the whole version lineage of a
 * model, holding every {@code EModel}, its package evolutions, resource descriptors, content
 * handlers and serialization option keys.</li>
 * <li>{@link com.humanfactor.emf.emodel.EModel} — one version node: its {@code versionId}, the
 * {@code VersionedEPackageDescriptor}s it depends on, its {@code ResourceDescriptor} (how instances
 * of this version are read/written), and its {@code Migrator} (the edge to the next version).</li>
 * <li>{@link com.humanfactor.emf.emodel.Migrator} — the step from one version to the next; its
 * {@code migratorClassName} records the implementation so a serialized lineage can wire it without a
 * scan.</li>
 * <li>{@link com.humanfactor.emf.emodel.EPackageEvolution} /
 * {@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor} (GENERATED vs DYNAMIC) — how each
 * version's Ecore package is located and loaded: compiled Java classes, or a bare {@code .ecore}.</li>
 * <li>{@link com.humanfactor.emf.emodel.ResourceDescriptor} — the content type + factory + options
 * for a version's serialization format.</li>
 * </ul>
 * A lineage is normally assembled by an {@code IEvolutionBuilder} (the {@code evolutionbuilder}
 * module), consumed at runtime by {@link com.humanfactor.emf.emodel.upgrade}, and can be serialized
 * to/read from a {@code .evolution} resource via {@link com.humanfactor.emf.emodel.util}.
 */
package com.humanfactor.emf.emodel;
