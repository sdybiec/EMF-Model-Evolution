/**
 * The <b>version and upgrade API</b> — the provider-neutral contracts and values the rest of the
 * framework is written against, independent of the EModel metamodel.
 * <ul>
 * <li>{@link com.humanfactor.emf.upgrade.VersionIdentifier} — a comparable semantic version; the
 * ordering that defines a lineage.</li>
 * <li>{@link com.humanfactor.emf.upgrade.IModelUpgrader} — the upgrade-a-stream contract (implemented
 * by {@code EModelEvolutionModelUpgrader}) and {@link com.humanfactor.emf.upgrade.UpgradingURIConverter},
 * the {@code URIConverter} that makes {@code getResource(oldUri, true)} upgrade transparently.</li>
 * <li>{@link com.humanfactor.emf.upgrade.ValidationPolicy} and
 * {@link com.humanfactor.emf.upgrade.MigrationValidator} — the post-migration validation stage.</li>
 * <li>{@link com.humanfactor.emf.upgrade.BatchUpgrader},
 * {@link com.humanfactor.emf.upgrade.BatchUpgradeCli},
 * {@link com.humanfactor.emf.upgrade.BatchUpgradeConfigurer},
 * {@link com.humanfactor.emf.upgrade.BatchUpgradeReport} — the bulk "upgrade every instance in a
 * directory" seam that the {@code batch-upgrade} mojo and a future Eclipse action front.</li>
 * <li>The exception hierarchy: {@link com.humanfactor.emf.upgrade.ModelEvolutionException},
 * {@link com.humanfactor.emf.upgrade.VersionException},
 * {@link com.humanfactor.emf.upgrade.ResourceLoadException},
 * {@link com.humanfactor.emf.upgrade.ModelValidationException}.</li>
 * </ul>
 */
package com.humanfactor.emf.upgrade;
