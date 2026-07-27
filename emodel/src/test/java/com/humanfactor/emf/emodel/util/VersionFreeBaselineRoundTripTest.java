package com.humanfactor.emf.emodel.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.ContentHandler;
import org.eclipse.emf.ecore.xmi.impl.RootXMLContentHandlerImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.upgrade.contenthandler.EvolutionVersionExtractorContentHandler;
import com.humanfactor.emf.emodel.upgrade.contenthandler.VersionExtractorContentHandler;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Strategy A row of the Phase 4 §9.3 audit matrix ({@code docs/EModel-Evolution-Authority-Design.md}):
 * a <b>version-free</b> baseline tip must resolve correctly when the lineage is <em>read back</em> from
 * a serialized {@code .evolution} snapshot, not just when it is scanned.
 *
 * <p>The Library corpus is fully versioned, so it cannot exercise this; instead this constructs the
 * minimal thing that matters — an evolution whose one model declares a version-free nsURI
 * ({@code http://acme.com/foo}) at a baseline version ({@code 1.0.0}) — round-trips it through the
 * snapshot, and confirms the version-free tip survives: the runtime {@code nsURI -> version} map that
 * {@code EModelUpgrades.converter()} rebuilds from {@code evolution.getModels()} still maps the
 * version-free nsURI to the baseline, and the {@link EvolutionVersionExtractorContentHandler} built
 * from it still detects a version-free instance as {@code 1.0.0}. (The version detection itself is
 * covered by {@code VersionExtractorContentHandlerTest}; this pins that it survives the read path.)
 */
class VersionFreeBaselineRoundTripTest {

	private static final String VERSION_FREE_NS_URI = "http://acme.com/foo";
	private static final VersionIdentifier BASELINE = version("1.0.0");

	@Test
	void versionFreeTipSurvivesTheSnapshotRoundTripAndStillResolvesToItsBaseline(@TempDir Path dir) throws Exception {
		EModelEvolution authored = versionFreeEvolution();

		// Round-trip through the .evolution snapshot exactly as write-evolution / read-mode do.
		String uri = URI.createFileURI(dir.resolve("foo.evolution").toString()).toString();
		EModelEvolutionUtil.saveEModelEvolution(authored, uri);
		EModelEvolution readBack = ResourceEvolutionSource.load(uri, getClass().getClassLoader());

		// The version-free tip model survives: version-free nsURI + baseline versionId, unchanged.
		assertEquals(1, readBack.getModels().size(), "one model round-trips");
		EModel model = readBack.getModels().get(0);
		assertEquals(VERSION_FREE_NS_URI, model.getRootEPackage().getNsURI(), "nsURI stays version-free");
		assertEquals(BASELINE, model.getVersionId(), "declared at the baseline version");

		// converter() rebuilds the nsURI->version map from the models; the version-free nsURI still maps
		// to the baseline after read-back — so a version-free instance is detected as 1.0.0, not unknown.
		Map<String, VersionIdentifier> byNsUri = byNsUriFromModels(readBack);
		assertEquals(BASELINE, byNsUri.get(VERSION_FREE_NS_URI), "version-free nsURI resolves to the baseline");

		VersionExtractorContentHandler handler = new EvolutionVersionExtractorContentHandler(null,
				new String[] { "foo" }, RootXMLContentHandlerImpl.XMI_KIND, byNsUri, null);
		Map<String, Object> description = describe(handler,
				"<foo:Foo xmlns:foo=\"" + VERSION_FREE_NS_URI + "\"/>");
		assertEquals(BASELINE, description.get(VersionExtractorContentHandler.MODEL_VERSION),
				"a version-free instance is detected as the baseline through the read-back map");
		assertEquals(ContentHandler.Validity.VALID, description.get(ContentHandler.VALIDITY_PROPERTY));
	}

	/** An evolution whose sole model declares a version-free nsURI at the baseline (Strategy A). */
	private static EModelEvolution versionFreeEvolution() {
		EModelEvolution evolution = EModelFactory.eINSTANCE.createEModelEvolution();
		EPackageEvolution packageEvolution = EModelFactory.eINSTANCE.createEPackageEvolution();
		evolution.getPackageEvolutions().add(packageEvolution);

		GeneratedEPackageDescriptor descriptor = EModelFactory.eINSTANCE.createGeneratedEPackageDescriptor();
		descriptor.setVersionId(BASELINE);
		descriptor.setNsURI(VERSION_FREE_NS_URI); // version-free, decoupled from the version it declares
		packageEvolution.getGeneratedEPackageDescriptors().add(descriptor);

		EModel model = EModelFactory.eINSTANCE.createEModel();
		model.setVersionId(BASELINE);
		model.getDependentEPackages().add(descriptor); // getRootEPackage() == dependentEPackages[0]
		evolution.getModels().add(model);
		return evolution;
	}

	/** The runtime nsURI->version map, built exactly as {@code EModelUpgrades.converter()} builds it. */
	private static Map<String, VersionIdentifier> byNsUriFromModels(EModelEvolution evolution) {
		Map<String, VersionIdentifier> byNsUri = new LinkedHashMap<String, VersionIdentifier>();
		for (EModel model : evolution.getModels()) {
			byNsUri.put(model.getRootEPackage().getNsURI(), model.getVersionId());
		}
		return byNsUri;
	}

	private static Map<String, Object> describe(VersionExtractorContentHandler handler, String xml) throws Exception {
		return handler.contentDescription(URI.createURI("foo.instance"),
				new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)), Collections.<Object, Object>emptyMap(),
				new HashMap<Object, Object>());
	}

	private static VersionIdentifier version(String v) {
		try {
			return new VersionIdentifier(v);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}
}
