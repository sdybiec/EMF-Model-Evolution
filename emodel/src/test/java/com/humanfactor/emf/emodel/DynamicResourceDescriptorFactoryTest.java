package com.humanfactor.emf.emodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.xmi.XMIResource;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.junit.jupiter.api.Test;

/**
 * Unit coverage for {@link com.humanfactor.emf.emodel.impl.DynamicResourceDescriptorImpl}'s
 * {@code getFactoryDescriptor()} override: it builds an XMI or XML resource factory
 * from the descriptor's {@code type}, and applies the descriptor's serialization
 * options to each resource it creates ({@code setSaveAndLoadOptions}).
 */
class DynamicResourceDescriptorFactoryTest {

	private final EModelFactory factory = EModelFactory.eINSTANCE;

	private Resource createResourceFor(DynamicResourceDescriptor descriptor) {
		Resource.Factory built = descriptor.getFactoryDescriptor().createFactory();
		assertNotNull(built, "factory should be built");
		return built.createResource(URI.createURI("mem:/probe.res"));
	}

	@Test
	void xmiTypeBuildsXmiResourceFactory() {
		DynamicResourceDescriptor descriptor = factory.createDynamicResourceDescriptor();
		descriptor.setType(ResourceType.XMI);
		assertTrue(createResourceFor(descriptor) instanceof XMIResource,
				"XMI type should build an XMIResource factory");
	}

	@Test
	void xmlTypeBuildsXmlResourceFactory() {
		DynamicResourceDescriptor descriptor = factory.createDynamicResourceDescriptor();
		descriptor.setType(ResourceType.XML);
		Resource resource = createResourceFor(descriptor);
		assertTrue(resource instanceof XMLResource, "XML type should build an XMLResource");
		assertFalse(resource instanceof XMIResource, "XML type should not build an XMIResource");
	}

	@Test
	void serializationOptionsAreAppliedToCreatedResource() {
		DynamicResourceDescriptor descriptor = factory.createDynamicResourceDescriptor();
		descriptor.setType(ResourceType.XML);

		OptionKey key = factory.createOptionKey();
		key.setLiteral(XMLResource.OPTION_ENCODING); // "ENCODING"
		key.setDataType(OptionDataType.STRING);
		key.setLoadOption(true);
		key.setSaveOption(true);

		SerializationOption option = factory.createSerializationOption();
		option.setKey(key);
		option.setValue("UTF-8");
		descriptor.getSerializationOptions().add(option);

		XMLResource resource = (XMLResource) createResourceFor(descriptor);
		assertEquals("UTF-8", resource.getDefaultLoadOptions().get(XMLResource.OPTION_ENCODING),
				"load-flagged option should be applied to the resource's default load options");
		assertEquals("UTF-8", resource.getDefaultSaveOptions().get(XMLResource.OPTION_ENCODING),
				"save-flagged option should be applied to the resource's default save options");
	}
}
