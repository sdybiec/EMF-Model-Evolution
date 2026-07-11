/**
 * The <b>runtime upgrade engine</b> — turns a persisted older-version instance into current-version
 * objects on load, by walking the migrator chain of an {@code EModelEvolution}.
 * <p>
 * The request lifecycle: a resource set whose URI converter is an
 * {@link com.humanfactor.emf.upgrade.UpgradingURIConverter} loads an old instance; the converter
 * detects the instance's version (by nsURI, via the evolution's content handlers) and hands the
 * stream to {@link com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader}, which loops one
 * migrator at a time — {@code sourceEModel.getMigrator().getNextEModel()} → invoke the registered
 * {@code IMigrator} → feed the result into the next step — until it reaches the target version, then
 * validates per the configured {@code ValidationPolicy}. An N-version jump is N chained single-step
 * copies.
 * <p>
 * {@link com.humanfactor.emf.emodel.upgrade.UpgradingResourceSet} (over
 * {@link com.humanfactor.emf.emodel.upgrade.BaseResourceSet}) is the batteries-included resource set
 * that wires all of this in one {@code init()} call; the {@code copier} subpackage holds the
 * per-step structural transform. The generated {@code <Model>Upgrade} facade and {@code batch-upgrade}
 * are thin fronts over this package.
 */
package com.humanfactor.emf.emodel.upgrade;
