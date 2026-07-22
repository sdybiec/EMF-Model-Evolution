package com.humanfactor.emf.emodel;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.emodel.util.EModelEvolutionUtil;

/**
 * The re-emit preserves a developer's hand-authored {@link ResourceDescriptor} settings (which the scan
 * cannot derive) rather than overwriting them, keyed by version nsURI, and always leaves a {@code .bak}.
 */
class EModelEvolutionReemitTest {

	private final EModelFactory factory = EModelFactory.eINSTANCE;

	/** An evolution with one version (its nsURI is carried as the resource descriptor's content type). */
	private EModelEvolution evolutionWith(String nsUri, ResourceDescriptor descriptor) {
		EModelEvolution evolution = factory.createEModelEvolution();
		EModel model = factory.createEModel();
		descriptor.setContentType(nsUri); // the scan sets content type = nsURI; used as the merge key
		model.setResourceDescriptor(descriptor);
		evolution.getModels().add(model);
		evolution.getResourceDescriptors().add(descriptor);
		return evolution;
	}

	private ResourceDescriptor handAuthored() {
		DynamicResourceDescriptor descriptor = factory.createDynamicResourceDescriptor();
		OptionKey key = factory.createOptionKey();
		key.setLiteral("ENCODING");
		key.setDataType(OptionDataType.STRING);
		key.setSaveOption(true);
		SerializationOption option = factory.createSerializationOption();
		option.setKey(key);
		option.setValue("UTF-8");
		descriptor.getSerializationOptions().add(option);
		descriptor.setExtension("widget");
		return descriptor;
	}

	@Test
	void mergeTransfersOptionsExtensionAndReHomesTheOptionKey() {
		EModelEvolution existing = evolutionWith("http://acme/Widget/1.0.0", handAuthored());
		existing.getOptionKeys().add(existing.getModels().get(0).getResourceDescriptor()
				.getSerializationOptions().get(0).getKey());

		// The scanned re-build: same version, but a bare descriptor (no options/extension — the scan
		// never produces them).
		EModelEvolution built = evolutionWith("http://acme/Widget/1.0.0", factory.createDynamicResourceDescriptor());

		EModelEvolutionUtil.mergeResourceDescriptors(built, existing);

		ResourceDescriptor merged = built.getModels().get(0).getResourceDescriptor();
		assertEquals(1, merged.getSerializationOptions().size(), "the hand-authored option is carried over");
		SerializationOption option = merged.getSerializationOptions().get(0);
		assertEquals("ENCODING", option.getKey().getLiteral());
		assertEquals("UTF-8", option.getValue());
		assertEquals("widget", merged.getExtension(), "the hand-authored extension is carried over");

		// The option's key is a copy re-homed into the built evolution — not a dangling reference into the
		// discarded prior resource.
		assertTrue(built.getOptionKeys().contains(option.getKey()), "the option key is re-homed into built");
		assertNotSame(existing.getOptionKeys().get(0), option.getKey(), "it is a copy, not the prior instance");
	}

	@Test
	void mergeLeavesANewVersionAtScanDefaultsAndKeysByNsUri() {
		EModelEvolution existing = evolutionWith("http://acme/Widget/1.0.0", handAuthored());
		existing.getOptionKeys().add(existing.getModels().get(0).getResourceDescriptor()
				.getSerializationOptions().get(0).getKey());

		// The scan added a second version; only the matching 1.0.0 gets the prior options.
		EModelEvolution built = evolutionWith("http://acme/Widget/1.0.0", factory.createDynamicResourceDescriptor());
		EModel v2 = factory.createEModel();
		DynamicResourceDescriptor v2rd = factory.createDynamicResourceDescriptor();
		v2rd.setContentType("http://acme/Widget/2.0.0");
		v2.setResourceDescriptor(v2rd);
		built.getModels().add(v2);
		built.getResourceDescriptors().add(v2rd);

		EModelEvolutionUtil.mergeResourceDescriptors(built, existing);

		assertEquals(1, built.getModels().get(0).getResourceDescriptor().getSerializationOptions().size(),
				"1.0.0 keeps its hand-authored option");
		assertTrue(v2.getResourceDescriptor().getSerializationOptions().isEmpty(),
				"the new 2.0.0 version stays at scan defaults");
	}

	@Test
	void reemitBacksUpTheExistingFileAndPreservesHandEdits(@TempDir Path dir) throws Exception {
		File file = dir.resolve("widget.evolution").toFile();
		String uri = file.getAbsolutePath();

		EModelEvolution existing = evolutionWith("http://acme/Widget/1.0.0", handAuthored());
		existing.getOptionKeys().add(existing.getModels().get(0).getResourceDescriptor()
				.getSerializationOptions().get(0).getKey());
		EModelEvolutionUtil.saveEModelEvolution(existing, uri);
		byte[] originalBytes = Files.readAllBytes(file.toPath());

		// A fresh scan (bare descriptor) re-emitted over the existing file.
		EModelEvolution built = evolutionWith("http://acme/Widget/1.0.0", factory.createDynamicResourceDescriptor());
		EModelEvolutionUtil.reemitPortableEModelEvolution(built, uri);

		// The safety net: a byte-for-byte backup of what was there before.
		File bak = new File(uri + ".bak");
		assertTrue(bak.isFile(), "a .bak safety net is written");
		assertArrayEquals(originalBytes, Files.readAllBytes(bak.toPath()), "the .bak is the pre-write file, verbatim");

		// The re-emitted file kept the hand-authored option + extension.
		EModelEvolution reloaded = EModelEvolutionUtil.loadEModelEvolution(uri);
		ResourceDescriptor descriptor = reloaded.getModels().get(0).getResourceDescriptor();
		assertEquals(1, descriptor.getSerializationOptions().size(), "the hand-authored option survives the re-emit");
		assertEquals("UTF-8", descriptor.getSerializationOptions().get(0).getValue());
		assertEquals("widget", descriptor.getExtension());
	}
}
