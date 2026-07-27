package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;

import com.humanfactor.emf.emodel.ContentHandlerDescriptor;
import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.Migrator;
import com.humanfactor.emf.emodel.OptionKey;
import com.humanfactor.emf.emodel.PatternContentHandlerDescriptor;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.util.ResourceEvolutionSource;
import com.humanfactor.emf.emodel.manager.test.util.TestModelUtil;
import com.humanfactor.emf.util.projectmap.standalone.EModelRegistrySetup;

import junit.framework.TestCase;

/**
 * The <b>§7 round-trip equivalence gate</b> for Phase 4 of the authority design
 * ({@code docs/EModel-Evolution-Authority-Design.md} §9): the {@code EModelEvolution} the classpath
 * <em>scan</em> produces and the one {@link ResourceEvolutionSource} <em>reads back</em> from the
 * serialized {@code .evolution} snapshot must be equivalent, so that making the snapshot the default
 * runtime read path changes nothing observable. This is the objective the whole phase is gated on.
 *
 * <p>Equivalence is compared on <b>semantic identity</b>, not on the serialized bytes: the read path
 * deliberately rewrites each descriptor's ecore/genmodel URI to a directly-loadable form
 * ({@code archive:file:…!/…} or an exploded dir), so the file URIs legitimately differ. What must
 * match is the lineage the runtime actually acts on — versions, package identities and descriptor
 * types, the migrator graph (by class name and target), content handlers, and option keys.
 *
 * <p>Corpus coverage (of the §9 matrix): the Library corpus is multi-package (it references
 * {@code Person}), has nested packages, and mixes generated and dynamic descriptors. Remaining matrix
 * cases — living/legacy split, version-free Strategy A baseline, Strategy B legacy aliases — need their
 * own fixtures and are tracked in §9; add a sibling method here per fixture as they land.
 */
public class EvolutionSourceEquivalenceTest extends TestCase {

	private EModelEvolution scanned;
	private EModelEvolution read;

	@Override
	protected void setUp() throws Exception {
		// Bootstrap the corpus exactly as the upgrade/benchmark tests do: one classpath scan builds the
		// evolution and writes a portable library.evolution; then read that snapshot back, scan-free.
		EModelRegistrySetup.initialize(new ResourceSetImpl());
		scanned = TestModelUtil.createLibraryEModelEvolution();

		File snapshot = new File("library.evolution");
		assertTrue("corpus setUp should have written library.evolution", snapshot.isFile());
		read = ResourceEvolutionSource.load(URI.createFileURI(snapshot.getAbsolutePath()).toString(),
				getClass().getClassLoader());
	}

	/**
	 * The load-bearing invariant: each model's version and root-package nsURI must match, because the
	 * runtime rebuilds the nsURI&rarr;version content-handler map from exactly these at converter() time
	 * (so a divergence here silently breaks version detection, including the Strategy A baseline).
	 */
	public void testModelsAndVersionsMatch() {
		assertEquals("models (versionId|rootNsURI)", modelKeys(scanned), modelKeys(read));
	}

	/** Package identities and descriptor types (GENERATED vs DYNAMIC) must survive the round trip. */
	public void testDescriptorIdentitiesAndTypesMatch() {
		assertEquals("descriptors (type|nsURI|version)", descriptorKeys(scanned), descriptorKeys(read));
	}

	/**
	 * The migrator <b>graph</b> — each edge by source&rarr;target version — must match. Note this compares
	 * the graph, NOT {@code migratorClassName}: scan mode wires migrators through {@code
	 * IMigrator.Registry} by class discovery and leaves {@code Migrator.migratorClassName} null on the
	 * in-memory model; that field is populated only at <em>serialization</em> time so read mode can wire
	 * by {@code Class.forName}. The two sources are therefore behaviorally equivalent (same graph, same
	 * wiring outcome) but not object-identical — a key §9 finding: the Phase 4 gate is behavioral
	 * equivalence, not naive object equality. {@link #testReadModeRecordsEveryMigratorClass} covers that
	 * the snapshot side does carry the class names the graph edges here are wired from.
	 */
	public void testMigratorGraphMatches() {
		assertEquals("migrator graph (srcVer->tgtVer)", migratorEdges(scanned), migratorEdges(read));
	}

	/** A current (stage-2) snapshot records every migrator class, so the reader needs no migrator scan. */
	public void testReadModeRecordsEveryMigratorClass() {
		assertFalse("stage-2 snapshot wires every migrator by name", ResourceEvolutionSource.needsMigratorScan(read));
	}

	/** Content handlers (nsURI patterns) must round-trip — they gate runtime version detection. */
	public void testContentHandlersMatch() {
		assertEquals("content handler patterns", handlerKeys(scanned), handlerKeys(read));
	}

	/** ResourceFactory load/save option keys must round-trip byte-for-byte in identity/flags/type. */
	public void testOptionKeysMatch() {
		assertEquals("option keys (name|literal|type|L|S)", optionKeys(scanned), optionKeys(read));
	}

	// The decisive end-to-end case — an actual instance upgraded through both sources yields the same
	// object graph — needs the full corpus bootstrap (global generated-package registration for the
	// nested Person copiers) and lives in ModelVersionUpgradeTest as
	// testResourceModeUpgradesToTheSameGraphAsScan, next to the shared runUpgradePipeline harness.

	/**
	 * Living/legacy split (§9.3 matrix): the Library corpus ships across <b>two</b> project bundles —
	 * the living tip project ({@code …test.model.library}) and the legacy frozen-versions project
	 * ({@code …test.model}) — so read mode must re-resolve each descriptor's URI across both, stripping
	 * {@code platform:/plugin/<project>/} per descriptor (`ResourceEvolutionSource.resolvePackageUris`).
	 * This pins that the read-back evolution spans both projects and that a descriptor from <b>each</b>
	 * resolves its {@code EPackage} scan-free — coverage the end-to-end upgrade misses, since the
	 * {@code 0.5.0→2.4.0} chain lives entirely in the legacy project and never touches the living tip.
	 */
	public void testSplitCorpusResolvesDescriptorsFromBothProjects() {
		Map<String, VersionedEPackageDescriptor> oneDynamicPerProject = new LinkedHashMap<String, VersionedEPackageDescriptor>();
		for (EPackageEvolution pkg : read.getPackageEvolutions()) {
			for (DynamicEPackageDescriptor descriptor : pkg.getDynamicEPackageDescriptors()) {
				if (descriptor.getProjectName() != null && !oneDynamicPerProject.containsKey(descriptor.getProjectName())) {
					oneDynamicPerProject.put(descriptor.getProjectName(), descriptor);
				}
			}
		}
		assertTrue("the Library corpus is a living/legacy split — dynamic descriptors span >= 2 projects: "
				+ oneDynamicPerProject.keySet(), oneDynamicPerProject.size() >= 2);
		for (Map.Entry<String, VersionedEPackageDescriptor> entry : oneDynamicPerProject.entrySet()) {
			assertNotNull("a dynamic descriptor from project '" + entry.getKey()
					+ "' resolves its EPackage scan-free (read mode re-resolved its URI across the split)",
					entry.getValue().getEPackage());
		}
	}

	// --- canonical, order-stable projections of each evolution facet -------------------------------

	private static List<String> modelKeys(EModelEvolution evolution) {
		List<String> keys = new ArrayList<String>();
		for (EModel model : evolution.getModels()) {
			String nsUri = model.getRootEPackage() != null ? model.getRootEPackage().getNsURI() : "<none>";
			keys.add(model.getVersionId() + "|" + nsUri);
		}
		return sorted(keys);
	}

	private static List<String> descriptorKeys(EModelEvolution evolution) {
		List<String> keys = new ArrayList<String>();
		for (EPackageEvolution pkg : evolution.getPackageEvolutions()) {
			for (DynamicEPackageDescriptor d : pkg.getDynamicEPackageDescriptors()) {
				keys.add("DYNAMIC|" + d.getNsURI() + "|" + d.getVersionId());
			}
			for (GeneratedEPackageDescriptor d : pkg.getGeneratedEPackageDescriptors()) {
				keys.add("GENERATED|" + d.getNsURI() + "|" + d.getVersionId());
			}
		}
		return sorted(keys);
	}

	private static List<String> migratorEdges(EModelEvolution evolution) {
		List<String> keys = new ArrayList<String>();
		for (EModel model : evolution.getModels()) {
			Migrator migrator = model.getMigrator();
			if (migrator == null) {
				continue;
			}
			String target = migrator.getNextEModel() != null ? String.valueOf(migrator.getNextEModel().getVersionId())
					: "<none>";
			keys.add(model.getVersionId() + "->" + target);
		}
		return sorted(keys);
	}

	private static List<String> handlerKeys(EModelEvolution evolution) {
		List<String> keys = new ArrayList<String>();
		for (ContentHandlerDescriptor handler : evolution.getContentHandlers()) {
			if (handler instanceof PatternContentHandlerDescriptor) {
				PatternContentHandlerDescriptor pattern = (PatternContentHandlerDescriptor) handler;
				keys.add(handler.getId() + "|" + (pattern.getNsURIPattern() != null ? pattern.getNsURIPattern().pattern()
						: "<null>") + "|" + handler.getXmlResourceType());
			} else {
				keys.add(handler.getId() + "|" + handler.getClass().getSimpleName());
			}
		}
		return sorted(keys);
	}

	private static List<String> optionKeys(EModelEvolution evolution) {
		List<String> keys = new ArrayList<String>();
		for (OptionKey key : evolution.getOptionKeys()) {
			keys.add(key.getName() + "|" + key.getLiteral() + "|" + key.getDataType() + "|" + key.isLoadOption() + "|"
					+ key.isSaveOption());
		}
		return sorted(keys);
	}

	private static List<String> sorted(List<String> keys) {
		Collections.sort(keys);
		return keys;
	}
}
