package com.humanfactor.emf.emodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Unit coverage for {@link com.humanfactor.emf.emodel.impl.EModelImpl#getLoadOptions()}:
 * it returns this version's resource-descriptor serialization options whose key is a
 * load option, keyed by the key literal and typed via {@code valueObject}.
 */
class EModelLoadOptionsTest {

	private final EModelFactory factory = EModelFactory.eINSTANCE;

	private SerializationOption option(String literal, OptionDataType dataType, String value,
			boolean load, boolean save) {
		OptionKey key = factory.createOptionKey();
		key.setLiteral(literal);
		key.setDataType(dataType);
		key.setLoadOption(load);
		key.setSaveOption(save);
		SerializationOption option = factory.createSerializationOption();
		option.setKey(key);
		option.setValue(value);
		return option;
	}

	private EModel eModelWith(SerializationOption... options) {
		EModel eModel = factory.createEModel();
		DynamicResourceDescriptor resourceDescriptor = factory.createDynamicResourceDescriptor();
		eModel.setResourceDescriptor(resourceDescriptor);
		for (SerializationOption option : options) {
			resourceDescriptor.getSerializationOptions().add(option);
		}
		return eModel;
	}

	@Test
	void returnsOnlyLoadFlaggedOptions() {
		EModel eModel = eModelWith(
				option("LOAD_ONLY", OptionDataType.STRING, "a", true, false),
				option("SAVE_ONLY", OptionDataType.STRING, "b", false, true),
				option("BOTH", OptionDataType.STRING, "c", true, true));

		Map<Object, Object> loadOptions = eModel.getLoadOptions();

		assertEquals(2, loadOptions.size());
		assertEquals("a", loadOptions.get("LOAD_ONLY"));
		assertEquals("c", loadOptions.get("BOTH"));
		assertFalse(loadOptions.containsKey("SAVE_ONLY"), "save-only options must be excluded");
	}

	@Test
	void typesValueViaValueObject() {
		EModel eModel = eModelWith(option("FLAG", OptionDataType.BOOLEAN, "true", true, false));
		assertEquals(Boolean.TRUE, eModel.getLoadOptions().get("FLAG"),
				"a boolean-typed option should be a Boolean, per valueObject");
	}

	@Test
	void emptyWhenNoResourceDescriptor() {
		assertTrue(factory.createEModel().getLoadOptions().isEmpty(),
				"an EModel with no resource descriptor should yield no load options");
	}
}
