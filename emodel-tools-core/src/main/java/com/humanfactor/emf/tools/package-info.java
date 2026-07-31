/**
 * The <b>authoring engines</b> — plain-Java, dependency-free (no Maven, no Eclipse) logic that backs every
 * scaffolding/analysis goal, so the Maven mojos, the Eclipse UI, and tests can all drive the same code with
 * no duplication.
 * <p>
 * The classes are grouped into role-based subpackages; this root holds only the cross-cutting types they all
 * use — {@link com.humanfactor.emf.tools.ScaffoldException} and the
 * {@link com.humanfactor.emf.tools.WorkspaceSnapshot} / {@link com.humanfactor.emf.tools.WorkspaceDelta} pair.
 * The subpackages, in dependency order:
 * <ul>
 * <li>{@link com.humanfactor.emf.tools.identity} — runtime identity value types (nsURI coordinate, version, names).</li>
 * <li>{@link com.humanfactor.emf.tools.spec} — the input specs and config enums that say <em>what</em> to do.</li>
 * <li>{@link com.humanfactor.emf.tools.project} — reads an existing on-disk project (layout, corpus, settings).</li>
 * <li>{@link com.humanfactor.emf.tools.detect} — the rename-detection SPI and the schema delta it feeds.</li>
 * <li>{@link com.humanfactor.emf.tools.model} — the canonical {@code Lineage} and its {@code plugin.xml} projection.</li>
 * <li>{@link com.humanfactor.emf.tools.render} — the other managed artifacts (manifest, build.properties, genmodel) + reconcile.</li>
 * <li>{@link com.humanfactor.emf.tools.scaffold} — the green-field/adoption generators and builders.</li>
 * <li>{@link com.humanfactor.emf.tools.engine} — the operations, checks and reports that act on a model or lineage.</li>
 * </ul>
 * The {@code emodel-maven-plugin} mojos and the Eclipse UI are thin adapters over these; the EMF Compare rename
 * detector lives in the separate {@code emodel-tools-compare} module to keep this one dependency-free.
 */
package com.humanfactor.emf.tools;
