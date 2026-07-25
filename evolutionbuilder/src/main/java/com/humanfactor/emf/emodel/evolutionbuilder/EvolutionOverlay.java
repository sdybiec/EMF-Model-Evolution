package com.humanfactor.emf.emodel.evolutionbuilder;

import java.util.List;

/**
 * The full <b>authored</b> overlay for one model's evolution: the {@code ResourceFactory} load/save
 * options (inherited from {@link EvolutionOptionOverlay}) plus the pattern content handlers a model
 * declares — the specs an EMF project's metadata cannot express, held as data a model owner edits
 * rather than as hardcoded framework code (see {@code docs/EModel-Evolution-Authority-Design.md}).
 *
 * <p>{@code emodel:adopt} generates a per-model implementation (seeded with the framework defaults)
 * and wires it into the generated {@code <Model>EvolutionBuilder}: its {@code getOptionOverlay()}
 * returns this overlay, and its {@code getContentHandlerDefinitions()} appends {@link
 * #contentHandlers()} to the primary handler derived from the model's nsURI pattern.
 */
public interface EvolutionOverlay extends EvolutionOptionOverlay {

	/**
	 * <em>Additional</em> pattern content handlers this model declares, beyond the primary one the
	 * builder derives from its {@code getNSURIRegExPattern()}. Empty by default.
	 */
	List<ContentHandlerDefinition> contentHandlers();
}
