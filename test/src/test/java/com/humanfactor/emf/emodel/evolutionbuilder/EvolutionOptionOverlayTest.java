package com.humanfactor.emf.emodel.evolutionbuilder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.OptionDataType;
import com.humanfactor.emf.emodel.OptionKey;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;

/**
 * Locks the extraction of the load/save {@code OptionKey}s from hardcoded {@code
 * AbstractEvolutionBuilder} methods into a merged {@link EvolutionOptionOverlay}
 * (see {@code docs/EModel-Evolution-Authority-Design.md}, phase 1). The merged set produced by the
 * default overlay must equal, byte-for-byte in identity/flags/type, what the former hardcoded code
 * produced — and a custom overlay must be honored while the load/save de-duplication is preserved.
 */
public class EvolutionOptionOverlayTest {

	/** A minimal concrete builder that only exercises {@code buildOptionKeys()}. */
	private static class ProbeBuilder extends AbstractEvolutionBuilder {
		private final EvolutionOptionOverlay overlay;

		ProbeBuilder(EvolutionOptionOverlay overlay) {
			this.overlay = overlay;
		}

		EModelEvolution buildOptions() {
			createNewEModelEvolution();
			buildOptionKeys();
			return getEModelEvolution();
		}

		@Override
		protected EvolutionOptionOverlay getOptionOverlay() {
			return overlay == null ? super.getOptionOverlay() : overlay;
		}

		// Unused abstract hooks for this probe.
		@Override
		public String getNSURIRegExPattern() {
			return "";
		}

		@Override
		protected String[] getPackageIds() {
			return new String[0];
		}

		@Override
		public void buildPackageEvolutions() throws EPackageEvolutionFactoryException {
		}

		@Override
		public void buildEModels() throws VersionedEPackageException {
		}

		@Override
		protected String getFileExtension(VersionedEPackageDescriptor descriptor) {
			return "xmi";
		}
	}

	// The load options the framework has always declared (all BOOLEAN), by OptionKey name.
	private static final Set<String> EXPECTED_LOAD = new HashSet<String>(Arrays.asList(
			"OPTION_DOM_USE_NAMESPACES_IN_SCOPE", "OPTION_LAX_FEATURE_PROCESSING",
			"OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS", "OPTION_RECORD_UNKNOWN_FEATURE",
			"OPTION_USE_ENCODED_ATTRIBUTE_STYLE", "OPTION_USE_LEXICAL_HANDLER", "OPTION_DEFER_ATTACHMENT",
			"OPTION_DEFER_IDREF_RESOLUTION", "OPTION_USE_DEPRECATED_METHODS", "OPTION_DISABLE_NOTIFY"));

	// The save options the framework has always declared, by OptionKey name.
	private static final Set<String> EXPECTED_SAVE = new HashSet<String>(Arrays.asList(
			"OPTION_ENCODING", "OPTION_XML_VERSION", "OPTION_PROCESS_DANGLING_HREF", "OPTION_KEEP_DEFAULT_CONTENT",
			"OPTION_SAVE_TYPE_INFORMATION", "OPTION_USE_ENCODED_ATTRIBUTE_STYLE", "OPTION_DECLARE_XML",
			"OPTION_FORMATTED", "OPTION_SAVE_DOCTYPE", "OPTION_SCHEMA_LOCATION", "OPTION_SCHEMA_LOCATION_IMPLEMENTATION",
			"OPTION_SKIP_ESCAPE", "OPTION_SKIP_ESCAPE_URI", "OPTION_CONFIGURATION_CACHE", "OPTION_USE_FILE_BUFFER",
			"OPTION_LINE_WIDTH", "OPTION_FLUSH_THRESHOLD"));

	@Test
	public void defaultOverlayReproducesTheHistoricalOptionKeySet() {
		Map<String, OptionKey> byName = distinctByName(new ProbeBuilder(null).buildOptions().getOptionKeys());

		// 10 load + 17 save, with OPTION_USE_ENCODED_ATTRIBUTE_STYLE shared (declared as both, merged into
		// a single key) -> 26 distinct keys.
		assertEquals("distinct option-key count", 26, byName.size());

		Set<String> loadNames = new HashSet<String>();
		Set<String> saveNames = new HashSet<String>();
		for (OptionKey key : byName.values()) {
			assertNotNull("literal is set for " + key.getName(), key.getLiteral());
			if (key.isLoadOption()) {
				loadNames.add(key.getName());
			}
			if (key.isSaveOption()) {
				saveNames.add(key.getName());
			}
		}
		assertEquals("the load options", EXPECTED_LOAD, loadNames);
		assertEquals("the save options", EXPECTED_SAVE, saveNames);

		// The one option declared both load and save is merged into a single key carrying both flags.
		OptionKey encoded = byName.get("OPTION_USE_ENCODED_ATTRIBUTE_STYLE");
		assertTrue("shared option is a load option", encoded.isLoadOption());
		assertTrue("shared option is a save option", encoded.isSaveOption());

		// Every load option is BOOLEAN; the non-BOOLEAN save options are exactly the string/int ones.
		for (String load : EXPECTED_LOAD) {
			assertEquals(load + " is BOOLEAN", OptionDataType.BOOLEAN, byName.get(load).getDataType());
		}
		assertEquals(OptionDataType.STRING, byName.get("OPTION_ENCODING").getDataType());
		assertEquals(OptionDataType.STRING, byName.get("OPTION_XML_VERSION").getDataType());
		assertEquals(OptionDataType.STRING, byName.get("OPTION_PROCESS_DANGLING_HREF").getDataType());
		assertEquals(OptionDataType.INTEGER, byName.get("OPTION_LINE_WIDTH").getDataType());
		assertEquals(OptionDataType.INTEGER, byName.get("OPTION_FLUSH_THRESHOLD").getDataType());
	}

	@Test
	public void aCustomOverlayIsHonoredAndLoadSaveDedupIsPreserved() {
		// One option name declared as both load and save must collapse to a single OptionKey.
		final OptionKeyDefinition shared = new OptionKeyDefinition("OPTION_X", "X", OptionDataType.BOOLEAN);
		EvolutionOptionOverlay custom = new EvolutionOptionOverlay() {
			public List<OptionKeyDefinition> loadOptionKeys() {
				return Collections.singletonList(shared);
			}

			public List<OptionKeyDefinition> saveOptionKeys() {
				return Collections.singletonList(shared);
			}
		};

		Map<String, OptionKey> byName = distinctByName(new ProbeBuilder(custom).buildOptions().getOptionKeys());
		assertEquals("deduped to one distinct key", 1, byName.size());
		OptionKey only = byName.get("OPTION_X");
		assertNotNull(only);
		assertTrue("honored as a load option", only.isLoadOption());
		assertTrue("honored as a save option", only.isSaveOption());
	}

	/** Index the option keys by name (an option declared load and save is a single merged key). */
	private static Map<String, OptionKey> distinctByName(List<OptionKey> keys) {
		Map<String, OptionKey> byName = new LinkedHashMap<String, OptionKey>();
		for (OptionKey key : keys) {
			assertTrue("no duplicate OptionKey for " + key.getName(), byName.put(key.getName(), key) == null);
		}
		return byName;
	}
}
