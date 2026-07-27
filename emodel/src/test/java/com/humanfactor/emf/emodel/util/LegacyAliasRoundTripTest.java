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
 * Strategy B row of the Phase 4 §9.3 audit matrix ({@code docs/EModel-Evolution-Authority-Design.md}):
 * when {@code adopt --reversion} re-versions a brown-field nsURI, instances still carry the <b>old</b>
 * pre-reversion nsURI, and the generated facade's {@code LEGACY_NS_URIS} bridges it to the version it
 * now resolves to. That bridge must work when the lineage is <em>read back</em> from a snapshot, not
 * just when it is scanned.
 *
 * <p>The legacy alias map is NOT in the {@code .evolution} — it is a facade constant handed to {@code
 * EModelUpgrades.converter()}, which resolves each alias against the evolution's models (by version)
 * and folds it into the runtime {@code nsURI -> version} map. So the Strategy B round-trip reduces to:
 * after read-back, does {@code modelForVersion(evolution, aliasVersion)} still find the re-versioned
 * model, so the old nsURI resolves to it? This constructs a re-versioned evolution
 * ({@code http://acme.com/foo/1.0.0}), round-trips it through the snapshot, rebuilds the map exactly as
 * {@code converter()} does (models + legacy aliases), and confirms an instance carrying the old
 * {@code http://acme.com/foo} nsURI is still detected as {@code 1.0.0}.
 */
class LegacyAliasRoundTripTest {

	private static final String OLD_NS_URI = "http://acme.com/foo";           // pre-reversion, on old instances
	private static final String REVERSIONED_NS_URI = "http://acme.com/foo/1.0.0"; // conventional, after reversion
	private static final VersionIdentifier V1 = version("1.0.0");

	@Test
	void legacyAliasBridgesTheOldNsUriAfterTheSnapshotRoundTrip(@TempDir Path dir) throws Exception {
		EModelEvolution authored = reversionedEvolution();

		String uri = URI.createFileURI(dir.resolve("foo.evolution").toString()).toString();
		EModelEvolutionUtil.saveEModelEvolution(authored, uri);
		EModelEvolution readBack = ResourceEvolutionSource.load(uri, getClass().getClassLoader());

		// The re-versioned model survives read-back so the alias has something to resolve to.
		assertEquals(REVERSIONED_NS_URI, readBack.getModels().get(0).getRootEPackage().getNsURI());
		assertEquals(V1, readBack.getModels().get(0).getVersionId());

		// The facade constant — unchanged by the source, since it lives in the facade, not the .evolution.
		Map<String, String> legacyNsUriToVersion = Collections.singletonMap(OLD_NS_URI, "1.0.0");

		Map<String, VersionIdentifier> byNsUri = converterByNsUri(readBack, legacyNsUriToVersion);
		assertEquals(V1, byNsUri.get(REVERSIONED_NS_URI), "the new nsURI resolves to 1.0.0");
		assertEquals(V1, byNsUri.get(OLD_NS_URI), "the OLD nsURI is bridged to 1.0.0 through the read-back map");

		// End result: an instance still carrying the old nsURI is detected as 1.0.0, scan-free.
		VersionExtractorContentHandler handler = new EvolutionVersionExtractorContentHandler(null,
				new String[] { "foo" }, RootXMLContentHandlerImpl.XMI_KIND, byNsUri, null);
		Map<String, Object> description = describe(handler, "<foo:Foo xmlns:foo=\"" + OLD_NS_URI + "\"/>");
		assertEquals(V1, description.get(VersionExtractorContentHandler.MODEL_VERSION),
				"an old-nsURI instance is detected as the re-versioned baseline through the legacy bridge");
		assertEquals(ContentHandler.Validity.VALID, description.get(ContentHandler.VALIDITY_PROPERTY));
	}

	/** An evolution whose sole model carries the conventional re-versioned nsURI (Strategy B, post-reversion). */
	private static EModelEvolution reversionedEvolution() {
		EModelEvolution evolution = EModelFactory.eINSTANCE.createEModelEvolution();
		EPackageEvolution packageEvolution = EModelFactory.eINSTANCE.createEPackageEvolution();
		evolution.getPackageEvolutions().add(packageEvolution);

		GeneratedEPackageDescriptor descriptor = EModelFactory.eINSTANCE.createGeneratedEPackageDescriptor();
		descriptor.setVersionId(V1);
		descriptor.setNsURI(REVERSIONED_NS_URI);
		packageEvolution.getGeneratedEPackageDescriptors().add(descriptor);

		EModel model = EModelFactory.eINSTANCE.createEModel();
		model.setVersionId(V1);
		model.getDependentEPackages().add(descriptor);
		evolution.getModels().add(model);
		return evolution;
	}

	/** The runtime nsURI->version map, built exactly as {@code EModelUpgrades.converter()} builds it. */
	private static Map<String, VersionIdentifier> converterByNsUri(EModelEvolution evolution,
			Map<String, String> legacyNsUriToVersion) {
		Map<String, VersionIdentifier> byNsUri = new LinkedHashMap<String, VersionIdentifier>();
		for (EModel model : evolution.getModels()) {
			byNsUri.put(model.getRootEPackage().getNsURI(), model.getVersionId());
		}
		for (Map.Entry<String, String> alias : legacyNsUriToVersion.entrySet()) {
			EModel model = modelForVersion(evolution, alias.getValue());
			if (model != null) {
				byNsUri.put(alias.getKey(), model.getVersionId());
			}
		}
		return byNsUri;
	}

	/** Mirrors {@code EModelUpgrades.modelForVersion}: the model whose versionId prints as {@code versionString}. */
	private static EModel modelForVersion(EModelEvolution evolution, String versionString) {
		for (EModel model : evolution.getModels()) {
			if (model.getVersionId().toString().equals(versionString)) {
				return model;
			}
		}
		return null;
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
