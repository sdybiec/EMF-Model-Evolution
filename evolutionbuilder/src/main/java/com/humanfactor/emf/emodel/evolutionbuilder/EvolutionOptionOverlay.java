package com.humanfactor.emf.emodel.evolutionbuilder;

import java.util.Collections;
import java.util.List;

/**
 * Supplies the {@code ResourceFactory} load/save options merged into an {@link
 * com.humanfactor.emf.emodel.EModelEvolution} by {@link AbstractEvolutionBuilder#buildOptionKeys()} /
 * {@link AbstractEvolutionBuilder#createOptions}. These options are the "authored" layer of the evolution
 * — facts an EMF project's metadata cannot express, so they cannot be scanned/derived (see {@code
 * docs/EModel-Evolution-Authority-Design.md}).
 *
 * <p>An overlay carries two facets:
 * <ul>
 * <li>the <b>option keys</b> ({@link #loadOptionKeys()} / {@link #saveOptionKeys()}) — the option
 *     <em>vocabulary</em>, registered evolution-wide as {@code OptionKey}s;</li>
 * <li>the <b>applied options</b> ({@link #loadOptions()} / {@link #saveOptions()}) — the {@code OptionKey}s
 *     set to a <em>value</em>, projected onto each version's {@code ResourceDescriptor} as {@code
 *     SerializationOption}s, which is what EMF actually applies at load/save.</li>
 * </ul>
 * The applied-option lists default to empty (an overlay that declares only keys applies no values — the
 * pre-existing behaviour), so supplying values is an additive, opt-in extension. The builder auto-registers
 * the key any applied option references, so a value need not also be repeated in the key list.
 *
 * <p>The default ({@link DefaultEvolutionOptionOverlay}) carries the framework's baseline key vocabulary. A
 * subclass builder overrides {@link AbstractEvolutionBuilder#getOptionOverlay()} to supply a model-specific
 * overlay; the builder applies each definition through its own {@code createLoadOptionKey}/{@code
 * createSaveOptionKey} helpers, so an option appearing in both lists is de-duplicated into a single {@code
 * OptionKey} carrying both flags. A builder that instead overrides {@code createOptions} directly keeps full
 * control (e.g. per-version option logic); the overlay values are the data-driven default for the common case.
 */
public interface EvolutionOptionOverlay {

	/** The option <em>keys</em> (vocabulary) recognised as <em>load</em> options, in application order. */
	List<OptionKeyDefinition> loadOptionKeys();

	/** The option <em>keys</em> (vocabulary) recognised as <em>save</em> options, in application order. */
	List<OptionKeyDefinition> saveOptionKeys();

	/**
	 * The <em>load</em> options set to a value — projected onto every version's {@code ResourceDescriptor}
	 * as {@code SerializationOption}s. Empty by default (declare only, apply nothing). The key each value
	 * references is auto-registered, so it need not also appear in {@link #loadOptionKeys()}.
	 */
	default List<SerializationOptionDefinition> loadOptions() {
		return Collections.emptyList();
	}

	/**
	 * The <em>save</em> options set to a value — projected onto every version's {@code ResourceDescriptor}
	 * as {@code SerializationOption}s. Empty by default. The key each value references is auto-registered,
	 * so it need not also appear in {@link #saveOptionKeys()}.
	 */
	default List<SerializationOptionDefinition> saveOptions() {
		return Collections.emptyList();
	}
}
