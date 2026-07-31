package com.humanfactor.emf.emodel.manager.test;

import java.util.ArrayList;
import java.util.List;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.LoadOptionKeyType;
import com.humanfactor.emf.emodel.OptionDataType;
import com.humanfactor.emf.emodel.OptionKey;
import com.humanfactor.emf.emodel.SerializationOption;
import com.humanfactor.emf.emodel.evolutionbuilder.DefaultEvolutionOptionOverlay;
import com.humanfactor.emf.emodel.evolutionbuilder.EModelEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.evolutionbuilder.EvolutionOptionOverlay;
import com.humanfactor.emf.emodel.evolutionbuilder.OptionKeyDefinition;
import com.humanfactor.emf.emodel.evolutionbuilder.SerializationOptionDefinition;

import junit.framework.TestCase;

/**
 * The developer-supplied serialization option round-trip (v2 design §7 / evolution overlay). A value declared
 * in an {@link EvolutionOptionOverlay#loadOptions() overlay option list} must be projected by
 * {@code AbstractEvolutionBuilder.createOptions} onto <b>every</b> version's {@code ResourceDescriptor} as a
 * {@code SerializationOption} — and its {@code OptionKey} auto-registered on the evolution even though the
 * value's key is not repeated in the key list — so it becomes an EMF load/save option and persists into the
 * written {@code .evolution} (the descriptor is part of the serialized model).
 *
 * <p>The builder overrides only {@code getOptionOverlay()} to author a distinctive option
 * ({@code OPTION_LAX_FEATURE_PROCESSING=true}, not one of the three the base scan builder hardcodes), leaving
 * {@code createOptions} to the framework projection — exactly how a generated {@code <Model>EvolutionOverlay}
 * supplies values.
 */
public class OverlayAuthoredOptionTest extends TestCase {

	/** A scan builder that authors one distinctive load option via the overlay, using the framework projection. */
	private static final class OverlayOptionLibraryBuilder extends ScanningLibraryEvolutionBuilder {
		@Override
		protected EvolutionOptionOverlay getOptionOverlay() {
			return new EvolutionOptionOverlay() {
				@Override
				public List<OptionKeyDefinition> loadOptionKeys() {
					return DefaultEvolutionOptionOverlay.INSTANCE.loadOptionKeys();
				}

				@Override
				public List<OptionKeyDefinition> saveOptionKeys() {
					return DefaultEvolutionOptionOverlay.INSTANCE.saveOptionKeys();
				}

				@Override
				public List<SerializationOptionDefinition> loadOptions() {
					List<SerializationOptionDefinition> options = new ArrayList<SerializationOptionDefinition>();
					options.add(SerializationOptionDefinition.of(
							LoadOptionKeyType.OPTION_LAX_FEATURE_PROCESSING, OptionDataType.BOOLEAN, "true"));
					return options;
				}
			};
		}

		// createOptions is NOT overridden: the base scan builder's createOptions calls super.createOptions (the
		// framework's overlay projection, which now projects this overlay's loadOptions) and then adds its own
		// hardcoded three — so the distinctive OPTION_LAX_FEATURE_PROCESSING can only come from the projection.
	}

	public void testOverlayAuthoredOptionLandsOnEveryEModelAndRegistersItsKey() throws Exception {
		OverlayOptionLibraryBuilder builder = new OverlayOptionLibraryBuilder();
		EModelEvolution evolution = new EModelEvolutionBuilderFactory(builder).createEModelEvolution();

		String optionName = LoadOptionKeyType.OPTION_LAX_FEATURE_PROCESSING.getName();

		// The key the value references is registered on the evolution as a load option, even though it was
		// supplied only as a value (not repeated in loadOptionKeys — though here it is also in the default vocab).
		OptionKey registered = null;
		for (OptionKey key : evolution.getOptionKeys()) {
			if (optionName.equals(key.getName())) {
				registered = key;
				break;
			}
		}
		assertNotNull("the overlay option's key is registered on the evolution", registered);
		assertTrue("registered as a load option", registered.isLoadOption());

		// Every version's ResourceDescriptor carries the option with the authored value.
		assertFalse("the evolution built some versions", evolution.getModels().isEmpty());
		for (EModel model : evolution.getModels()) {
			assertNotNull("EModel " + model.getVersionId() + " has a resource descriptor",
					model.getResourceDescriptor());
			assertEquals("the authored option is applied to " + model.getVersionId(),
					"true", valueOf(model.getResourceDescriptor().getSerializationOptions(), optionName));
		}
	}

	private static String valueOf(List<SerializationOption> options, String keyName) {
		for (SerializationOption option : options) {
			if (option.getKey() != null && keyName.equals(option.getKey().getName())) {
				return option.getValue();
			}
		}
		return null;
	}
}
