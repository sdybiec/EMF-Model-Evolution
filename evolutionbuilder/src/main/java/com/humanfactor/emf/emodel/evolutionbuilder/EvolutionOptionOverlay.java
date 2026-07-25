package com.humanfactor.emf.emodel.evolutionbuilder;

import java.util.List;

/**
 * Supplies the {@code ResourceFactory} load/save options merged into an {@link
 * com.humanfactor.emf.emodel.EModelEvolution} by {@link AbstractEvolutionBuilder#buildOptionKeys()}.
 * These options are the "authored" layer of the evolution — facts an EMF project's metadata cannot
 * express, so they cannot be scanned/derived (see {@code docs/EModel-Evolution-Authority-Design.md}).
 *
 * <p>The default ({@link DefaultEvolutionOptionOverlay}) carries the framework's baseline set. A
 * subclass builder overrides {@link AbstractEvolutionBuilder#getOptionOverlay()} to supply a
 * model-specific overlay; the builder still applies each definition through its own {@code
 * createLoadOptionKey}/{@code createSaveOptionKey} helpers, so an option appearing in both lists is
 * de-duplicated into a single {@code OptionKey} carrying both flags — exactly as before.
 */
public interface EvolutionOptionOverlay {

	/** The options applied as <em>load</em> options, in application order. */
	List<OptionKeyDefinition> loadOptionKeys();

	/** The options applied as <em>save</em> options, in application order. */
	List<OptionKeyDefinition> saveOptionKeys();
}
