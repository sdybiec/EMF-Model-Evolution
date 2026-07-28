package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

import org.slf4j.LoggerFactory;
import org.slf4j.Logger;
import org.eclipse.emf.common.util.BasicMonitor.Printing;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EClassifier;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.resource.ContentHandler;
import org.eclipse.emf.ecore.resource.ContentHandler.Validity;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.Resource.Factory;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.XMIResource;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.eclipse.emf.ecore.xmi.impl.RootXMLContentHandlerImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceImpl;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.LoadOptionKeyType;
import com.humanfactor.emf.emodel.Migrator;
import com.humanfactor.emf.emodel.OptionDataType;
import com.humanfactor.emf.emodel.OptionKey;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.SaveOptionKeyType;
import com.humanfactor.emf.emodel.SerializationOption;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.ModelUtils;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.manager.test.model.library050.LibraryPackage;
import com.humanfactor.emf.emodel.manager.test.model.library050.util.LibraryResourceFactoryImpl;
import com.humanfactor.emf.emodel.manager.test.GeneratedLibraryFactory;
import com.humanfactor.emf.emodel.manager.test.util.TestModelUtil;
import com.humanfactor.emf.upgrade.BatchUpgradeReport;
import com.humanfactor.emf.upgrade.BatchUpgrader;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.util.ResourceEvolutionSource;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.upgrade.HeapUsage;
import com.humanfactor.emf.upgrade.MigrationMetrics;
import com.humanfactor.emf.upgrade.ResourceSetLeakWatch;
import com.humanfactor.emf.emodel.upgrade.contenthandler.MultipleAttributeVersionExtractorContentHandler;
import com.humanfactor.emf.emodel.upgrade.contenthandler.NamespaceVersionExtractorContentHandler;
import com.humanfactor.emf.emodel.upgrade.contenthandler.SingleAttributeVersionExtractorContentHandler;
import com.humanfactor.emf.emodel.upgrade.contenthandler.VersionExtractorContentHandler;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigratorOrig;
import com.humanfactor.emf.emodel.upgrade.UpgradingResourceSet;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;
import com.humanfactor.emf.emodel.util.EModelResourceFactoryImpl;
import com.humanfactor.emf.util.projectmap.standalone.EModelRegistrySetup;
import com.humanfactor.emf.upgrade.IModelUpgrader;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

import junit.framework.Test;
import junit.framework.TestCase;
import junit.framework.TestSuite;

public class ModelVersionUpgradeTest extends TestCase {

	private static Logger logger = LoggerFactory.getLogger(ModelVersionUpgradeTest.class);

	public static VersionIdentifier VERSION_0_5_0;
	public static VersionIdentifier VERSION_0_6_0;
	public static VersionIdentifier VERSION_1_0_0;
	public static VersionIdentifier VERSION_1_1_0;
	public static VersionIdentifier VERSION_2_0_0;
	public static VersionIdentifier VERSION_2_1_0;
	public static VersionIdentifier VERSION_2_1_5;
	public static VersionIdentifier VERSION_2_2_0;
	public static VersionIdentifier VERSION_2_4_0;

	ResourceSet resourceSet;
	String instanceFileName = "gutenberg.library";
	String diffFileName = "library.emfdiff";
	EModelEvolution eModelEvolution;
	VersionIdentifier[] generatedLibraryVersions;
	VersionIdentifier[] generatedPersonVersions;
	VersionIdentifier[] allVersions;

	public static Test suite() {
		TestSuite ts = new TestSuite("ModelVersionUpgradeTest");
		// The end-to-end acceptance: load and copy a versioned instance, and upgrade a
		// gutenberg.library across every step of the 0.5.0 -> 2.3.0 lineage through the
		// full UpgradingURIConverter + EModelEvolutionModelUpgrader pipeline.
		ts.addTest(new ModelVersionUpgradeTest("testStaticCopier"));
		ts.addTest(new ModelVersionUpgradeTest("testDynamicCopier"));
		ts.addTest(new ModelVersionUpgradeTest("testAllSingleStepModelUpgrades"));
		ts.addTest(new ModelVersionUpgradeTest("testComposedLineageMigratesEarliestGoldenToTerminal"));
		ts.addTest(new ModelVersionUpgradeTest("testGeneratedInstancesRoundTripThrough2_4_0"));
		ts.addTest(new ModelVersionUpgradeTest("testBatchUpgradeIsolatesFailures"));
		ts.addTest(new ModelVersionUpgradeTest("testResourceModeEvolutionUpgradesLikeScan"));
		ts.addTest(new ModelVersionUpgradeTest("testResourceModeUpgradesToTheSameGraphAsScan"));
		ts.addTest(new ModelVersionUpgradeTest("testMigrationPerformanceProfile"));
		ts.addTest(new ModelVersionUpgradeTest("testMigrationMemoryProfile"));
		// The all-in-one UpgradingResourceSet, one per evolution source: caller-supplied, resolved from
		// the registry by nsURI, and (no-arg) the sole registered lineage.
		ts.addTest(new ModelVersionUpgradeTest("testUpgradingResourceSetUpgradesToMostRecent"));
		ts.addTest(new ModelVersionUpgradeTest("testUpgradingResourceSetResolvesEvolutionFromRegistry"));
		ts.addTest(new ModelVersionUpgradeTest("testUpgradingResourceSetDefaultsToSoleRegisteredEvolution"));
		return ts;
	}

	public ModelVersionUpgradeTest(String name) {
		super(name);
		try {
			VERSION_0_5_0 = new VersionIdentifier(0, 5, 0);
			VERSION_0_6_0 = new VersionIdentifier(0, 6, 0);
			VERSION_1_0_0 = new VersionIdentifier(1, 0, 0);
			VERSION_1_1_0 = new VersionIdentifier(1, 1, 0);
			VERSION_2_0_0 = new VersionIdentifier(2, 0, 0);
			VERSION_2_1_0 = new VersionIdentifier(2, 1, 0);
			VERSION_2_1_5 = new VersionIdentifier(2, 1, 5);
			VERSION_2_2_0 = new VersionIdentifier(2, 2, 0);
			VERSION_2_4_0 = new VersionIdentifier(2, 4, 0);
			generatedLibraryVersions = new VersionIdentifier[] { VERSION_1_1_0, VERSION_2_0_0, VERSION_2_1_0 };
			allVersions = new VersionIdentifier[] { VERSION_0_5_0, VERSION_0_6_0, VERSION_1_0_0, VERSION_1_1_0,
					VERSION_2_0_0, VERSION_2_1_0, VERSION_2_1_5, VERSION_2_2_0 };
			generatedPersonVersions = new VersionIdentifier[] { VERSION_1_0_0 };
		} catch (VersionException e) {
			e.printStackTrace();
		}
	}

	public void testStaticCopier() throws VersionException, EPackageEvolutionFactoryException, IOException {
		VersionIdentifier sourceVID = new VersionIdentifier(0, 5, 0);
		String ns = "http://www.humanfactor.com/Library/0.5.0";
		// Referencing LibraryPackage.eINSTANCE runs the generated init(), which permanently sets
		// LibraryPackageImpl.isInited=true. From then on init() is a one-shot that just returns
		// EPackage.Registry.INSTANCE.getEPackage(eNS_URI). So the registry MUST keep resolving this
		// nsURI to the generated package; capture any prior binding and restore it afterwards rather
		// than remove()-ing. Removing left a later test's copier (which resolves the 0.5.0 generated
		// target) with init()==null -> "Unable to invoke init()". JUnit 3 method order is
		// reflection-derived and varies by JVM/platform, so the old remove() failed intermittently
		// (green on this CI, red on a machine that happens to order testStaticCopier first).
		Object previous = EPackage.Registry.INSTANCE.get(ns);
		EPackage.Registry.INSTANCE.put(ns, LibraryPackage.eINSTANCE);
		try {
			ResourceSet resourceSet = new ResourceSetImpl();
			Resource.Factory.Registry.INSTANCE.getExtensionToFactoryMap().put("library",
					new LibraryResourceFactoryImpl());
			URI sourceModelInstanceURI = TestModelUtil.getTestModelInstanceURI("www.humanfactor.com", "Library",
					sourceVID);
			Resource libraryResource = resourceSet.createResource(sourceModelInstanceURI);
			libraryResource.load(null);

			EObject library = libraryResource.getContents().get(0);

			EcoreUtil.Copier copier = new EcoreUtil.Copier();
			EObject newLibrary = copier.copy(library);
			copier.copyReferences();
			assertNotNull("copy produced a root", newLibrary);
		} finally {
			// Restore prior state. When there was no prior binding, leave the now-inited generated
			// package registered so later init() calls keep resolving it (see note above).
			if (previous != null) {
				EPackage.Registry.INSTANCE.put(ns, previous);
			}
		}
	}

	public void testDynamicCopier() throws VersionException, EPackageEvolutionFactoryException, IOException,
			VersionedEPackageException {
		VersionIdentifier sourceVID = new VersionIdentifier(0, 5, 0);
		EPackage ePackage = eModelEvolution
				.findEPackageDescriptor("Library", sourceVID, EPackageDescriptorType.DYNAMIC).getEPackage();
		logger.debug("Found EPackage named '" + ePackage.getName() + "'");
		URI sourceModelInstanceURI = TestModelUtil.getTestModelInstanceURI("www.humanfactor.com", "Library", sourceVID);
		logger.debug("Loading library instance file " + sourceModelInstanceURI.toFileString());

		ResourceSet resourceSet = new ResourceSetImpl();
		resourceSet.getPackageRegistry().put("http://www.humanfactor.com/Library/0.5.0", ePackage);
		EObject library = ModelUtils.load(sourceModelInstanceURI, resourceSet);
		// EObject library = loadModelInstance(sourceModelInstanceURI,
		// ePackage);

		EcoreUtil.Copier copier = new EcoreUtil.Copier();
		EObject newLibrary = copier.copy(library);
		copier.copyReferences();
	}

	enum VersionExtractorType {
		NAMESPACE("Library with version in namespace", new VersionIdentifier[] { VERSION_1_0_0, VERSION_0_5_0,
				VERSION_0_6_0, VERSION_1_1_0, VERSION_2_0_0 }),

		SINGLE_ATTRIBUTE("Library with version in single attribute", new VersionIdentifier[] { VERSION_0_5_0 }),

		MULTIPLE_ATTRIBUTE("Library with version in multiple attributes", new VersionIdentifier[] { VERSION_0_6_0 });

		private String contentType;
		private List<VersionIdentifier> supportedVersions;

		VersionExtractorType(String contentType, VersionIdentifier[] supportedVersions) {
			this.contentType = contentType;
			Arrays.asList(supportedVersions);
			this.supportedVersions = new ArrayList<VersionIdentifier>(Arrays.asList(supportedVersions));
		}

		public String getContentType() {
			return contentType;
		}

		public boolean supports(VersionIdentifier versionId) {
			return supportedVersions.contains(versionId);
		}

		public List<VersionIdentifier> getSupportedVersions() {
			return supportedVersions;
		}

	}

	public VersionExtractorContentHandler createVersionExtractor(VersionExtractorType type) {

		VersionExtractorContentHandler contentHandler;
		switch (type) {
		case NAMESPACE: {
			Pattern regExPattern = Pattern.compile("http://www.humanfactor.com/Library/\\d+\\.\\d+\\.\\d+$");
			contentHandler = new NamespaceVersionExtractorContentHandler(null, new String[] { "library" },
					RootXMLContentHandlerImpl.XMI_KIND, regExPattern, null, "\\d+\\.\\d+\\.\\d+");
			break;
		}
		case SINGLE_ATTRIBUTE: {
			contentHandler = new SingleAttributeVersionExtractorContentHandler(null, new String[] { "library" },
					RootXMLContentHandlerImpl.XMI_KIND, "http:///www.humanfactor.com/Library", null, "version");
			break;
		}
		case MULTIPLE_ATTRIBUTE: {
			contentHandler = new MultipleAttributeVersionExtractorContentHandler(null, new String[] { "library" },
					RootXMLContentHandlerImpl.XMI_KIND, "http:///www.humanfactor.com/Library", null, "version",
					"release", "modification");
			break;
		}
		default:
			contentHandler = null;
			assertTrue("Unknown VersionExtractor type", false);
		}
		return contentHandler;
	}

	public void testVersionExtractor(VersionExtractorType type) {
		try {
			// VersionIdentifier sourceVID = new VersionIdentifier(1, 0, 0);
			// VersionIdentifier targetVID = new VersionIdentifier(1, 1, 0);

			// Register all the ways the version information can be extracted
			// from
			// the model instances files

			IModelUpgrader upgrader = new EModelEvolutionModelUpgrader(eModelEvolution);
			UpgradingURIConverter upgradingConverter = new UpgradingURIConverter(upgrader);
			ContentHandler contentHandler = createVersionExtractor(type);

			// ContentHandler.Registry.INSTANCE.put(ContentHandler.Registry.HIGH_PRIORITY,
			// contentHandler);

			upgradingConverter.getContentHandlers().add(contentHandler);

			List<EModel> models = getAllUpgradableEModels();
			for (EModel versionedModel : models) {
				VersionIdentifier versionIdentifier = versionedModel.getVersionId();
				URI modelInstanceURI = TestModelUtil.getTestModelInstanceURI("www.humanfactor.com", "Library",
						versionIdentifier);
				logger.debug("Reading model " + modelInstanceURI.toFileString());
				logger.debug("Trying " + type + " version extractor");
				// URIConverter converter = resourceSet.getURIConverter();
				Map<String, ?> contentFeatures = upgradingConverter.contentDescription(modelInstanceURI, null);
				logger.debug("Content type: " + contentFeatures.get(RootXMLContentHandlerImpl.CONTENT_TYPE_PROPERTY));
				logger.debug("Valid: " + contentFeatures.get(RootXMLContentHandlerImpl.VALIDITY_PROPERTY));
				Validity validity = (Validity) contentFeatures.get(RootXMLContentHandlerImpl.VALIDITY_PROPERTY);
				VersionIdentifier versionId = (VersionIdentifier) contentFeatures
						.get(VersionExtractorContentHandler.MODEL_VERSION);
				logger.debug("VRM: " + versionId);
				String rootElementNamespace = (String) contentFeatures
						.get(VersionExtractorContentHandler.ROOT_ELEMENT_NAMESPACE);
				logger.debug("Root element namespace " + rootElementNamespace);
				if (type.supports(versionIdentifier)) {
					assertNotNull("Library model version " + versionIdentifier
							+ " supports version extraction for extractor type " + type + ", but got null", versionId);
					assertEquals(versionIdentifier, versionId);
					assertEquals(ContentHandler.Validity.VALID, validity);
				} else {
					assertNull("Library model version " + versionIdentifier
							+ " does not support version extraction for extractor type " + type + ", but got non-null",
							versionId);
					assertTrue((ContentHandler.Validity.INVALID == validity)
							|| ContentHandler.Validity.INDETERMINATE == validity);
				}

			}
		} catch (IOException e) {
			e.printStackTrace();
		} catch (VersionException e) {
			e.printStackTrace();
		} catch (EPackageEvolutionFactoryException e) {
			e.printStackTrace();
		}
	}

	public void testSingleAttributeVersionExtractor() {
		try {
			// VersionIdentifier sourceVID = new VersionIdentifier(1, 0, 0);
			// VersionIdentifier targetVID = new VersionIdentifier(1, 1, 0);

			// Register all the ways the version information can be extracted
			// from
			// the model instances files
			VersionExtractorContentHandler contentHandler = createVersionExtractor(VersionExtractorType.NAMESPACE);
			// ContentHandler.Registry.INSTANCE.put(ContentHandler.Registry.HIGH_PRIORITY,
			// contentHandler);

			IModelUpgrader upgrader = new EModelEvolutionModelUpgrader(eModelEvolution);
			upgrader.setResourceSet(resourceSet);
			UpgradingURIConverter upgradingConverter = new UpgradingURIConverter(upgrader);
			upgradingConverter.getContentHandlers().add(contentHandler);

			List<EModel> eModels = eModelEvolution.getModels();
			for (EModel eModel : eModels) {
				VersionIdentifier versionIdentifier = eModel.getVersionId();
				URI modelInstanceURI = TestModelUtil.getTestModelInstanceURI("www.humanfactor.com", "Library",
						versionIdentifier);
				// URIConverter converter = resourceSet.getURIConverter();
				Map<String, ?> contentFeatures = upgradingConverter.contentDescription(modelInstanceURI, null);
				logger.debug("Content type: " + contentFeatures.get(RootXMLContentHandlerImpl.CONTENT_TYPE_PROPERTY));
				logger.debug("Valid: " + contentFeatures.get(RootXMLContentHandlerImpl.VALIDITY_PROPERTY));
				VersionIdentifier versionId = (VersionIdentifier) contentFeatures
						.get(VersionExtractorContentHandler.MODEL_VERSION);
				logger.debug("VRM: " + versionId);
				String rootElementNamespace = (String) contentFeatures
						.get(VersionExtractorContentHandler.ROOT_ELEMENT_NAMESPACE);
				logger.debug("Root element namespace " + rootElementNamespace);
				assertNotNull(versionId);
				assertEquals(versionIdentifier, versionId);
			}
		} catch (IOException e) {
			e.printStackTrace();
		} catch (VersionException e) {
			e.printStackTrace();
		} catch (EPackageEvolutionFactoryException e) {
			e.printStackTrace();
		}
	}

	Comparator<EModel> eModelComparator = new Comparator<EModel>() {
		public int compare(EModel eModel1, EModel eModel2) {
			int compare;
			VersionIdentifier versionId1 = eModel1.getVersionId();
			VersionIdentifier versionId2 = eModel2.getVersionId();
			if (versionId1 != null && versionId2 != null) {
				compare = versionId1.compareTo(versionId2);
			} else {
				compare = 0;
			}
			return compare;
		}
	};

	/**
	 * The migrator that upgrades {@code eModel} to its successor, or null if it is the
	 * terminal version. The scanning evolution builder registers migrators in the global
	 * {@link IMigrator.Registry} keyed by the source package nsURI (which is the model's
	 * resource content type) — <em>not</em> via {@link EModel#getMigrator()} — so the
	 * chain is discovered through the registry, exactly as the upgrade pipeline does.
	 */
	private IMigrator findMigrator(EModel eModel) {
		ResourceDescriptor resourceDescriptor = eModel.getResourceDescriptor();
		if (resourceDescriptor == null) {
			return null;
		}
		return IMigrator.Registry.INSTANCE.getMigrator(resourceDescriptor.getContentType());
	}

	public List<EModel> getAllUpgradableEModels() {
		List<EModel> upgradableEModels = new ArrayList<EModel>();
		for (EModel eModel : eModelEvolution.getModels()) {
			IMigrator migrator = findMigrator(eModel);
			if (migrator != null && migrator.getNextEModel() != null) {
				upgradableEModels.add(eModel);
			}
		}

		// Sort by version number
		Collections.sort(upgradableEModels, eModelComparator);
		return upgradableEModels;
	}

	/**
	 * Steps whose upgraded output the standalone pipeline does not yet reproduce against
	 * the curated corpus. All eight steps currently verify, so this is empty; keep the
	 * mechanism so a newly-added version that isn't yet reproducible standalone can be
	 * listed as {@code "<source>-><target>"} (it will run to exercise the pipeline but
	 * not be asserted). See docs/Library-Evolution-Test-Cases.md §3.
	 */
	private static final Set<String> PENDING_STANDALONE_STEPS = new HashSet<String>(Arrays.asList());

	public void testAllSingleStepModelUpgrades() throws VersionException, EPackageEvolutionFactoryException {
		List<EModel> models = getAllUpgradableEModels();
		assertFalse("No upgradable EModels found — the migrator registry is empty, so the chain would "
				+ "not be exercised at all.", models.isEmpty());
		int verified = 0;
		int expectedToVerify = 0;
		for (EModel versionedModel : models) {
			VersionIdentifier sourceVID = versionedModel.getVersionId();
			VersionIdentifier targetVID = findMigrator(versionedModel).getNextEModel().getVersionId();
			String stepKey = sourceVID + "->" + targetVID;
			logger.debug("Upgrading from version " + sourceVID + " to " + targetVID);
			if (PENDING_STANDALONE_STEPS.contains(stepKey)) {
				// Exercise the pipeline but do not assert — documented standalone gap.
				try {
					testSingleStepModelUpgrade(sourceVID, targetVID, false);
				} catch (Throwable t) {
					logger.warn("Pending standalone step " + stepKey + " did not complete: " + t);
				}
			} else {
				expectedToVerify++;
				testSingleStepModelUpgrade(sourceVID, targetVID, true);
				verified++;
			}
		}
		assertEquals("Every non-pending step should be content-verified.", expectedToVerify, verified);
		assertTrue("Expected the whole chain to be exercised; only " + verified + " steps verified.", verified >= 8);
	}

	/**
	 * The <b>composed</b> full-lineage assertion (developer-journey plan S2 / Phase 2): migrate <i>every</i>
	 * version's golden {@code gutenberg.library} all the way to the terminal 2.4.0 in a single pipeline pass,
	 * and content-verify the result equals the committed 2.4.0 golden.
	 *
	 * <p>This is stronger than {@link #testAllSingleStepModelUpgrades()} (which only verifies each isolated
	 * <i>single</i> hop from its own golden) and than {@link #testUpgradingResourceSetUpgradesToMostRecent()}
	 * (which composes the whole chain but only checks the terminal nsURI, not the graph). Here the entire
	 * chain composes on one instance and the terminal graph is verified feature-by-feature against the corpus
	 * — so a defect that only surfaces when steps <i>compose</i> (an intermediate result that is
	 * EqualityHelper-equal to its golden yet subtly different in a way the next copier is sensitive to, or an
	 * accumulated-state bug across hops) fails here, where the per-step test would pass.
	 *
	 * <p>Composes from the <b>earliest</b> version (0.5.0), so the single pass exercises the whole lineage —
	 * including the attribute-based version detection the pre-nsURI versions need and every generated-era step
	 * of the tail. Verifying from all nine starting points is ~9&times; the cost for strictly weaker coverage
	 * (each is a suffix of this chain), so one full-length composition is the canonical proof.
	 */
	public void testComposedLineageMigratesEarliestGoldenToTerminal()
			throws VersionException, EPackageEvolutionFactoryException, IOException, ModelEvolutionException {
		String terminalNsURI = eModelEvolution.findEModel(VERSION_2_4_0).getResourceDescriptor().getContentType();
		EPackage terminalEPackage = resourceSet.getPackageRegistry().getEPackage(terminalNsURI);
		assertNotNull("terminal 2.4.0 package registered", terminalEPackage);
		EObject expectedTerminal = loadReferenceInstance(VERSION_2_4_0, terminalEPackage);

		List<EModel> upgradable = getAllUpgradableEModels(); // every version with a forward migrator (0.5.0 .. 2.3.0)
		assertTrue("the whole lineage is present (>= 9 upgradable versions)", upgradable.size() >= 9);
		VersionIdentifier earliest = upgradable.get(0).getVersionId(); // sorted ascending -> 0.5.0
		URI sourceURI = TestModelUtil.getTestModelInstanceURI("www.humanfactor.com", "Library", earliest);
		// One pass, 0.5.0 -> terminal: the pipeline detects the source version and chains through every
		// intermediate migrator to 2.4.0.
		EObject upgraded = runUpgradePipeline(sourceURI, VERSION_2_4_0);
		assertModelsEqual(earliest, VERSION_2_4_0, expectedTerminal, upgraded);
	}

	public void testSingleStepModelUpgrade(VersionIdentifier sourceVID, VersionIdentifier targetVID)
			throws VersionException, EPackageEvolutionFactoryException {
		testSingleStepModelUpgrade(sourceVID, targetVID, true);
	}

	public void testSingleStepModelUpgrade(VersionIdentifier sourceVID, VersionIdentifier targetVID, boolean verify)
			throws VersionException, EPackageEvolutionFactoryException {
		// VersionIdentifier sourceVID = LibraryModelUpgrader.VERSION_1_0_0;
		// VersionIdentifier targetVID = LibraryModelUpgrader.VERSION_1_1_0;
		// VersionIdentifier targetVID =
		// ModelPackageRegistry.INSTANCE.getMostRecentVersion();

		URI sourceModelInstanceURI = TestModelUtil.getTestModelInstanceURI("www.humanfactor.com", "Library", sourceVID);

		// Register all the ways the version information can be extracted from
		// the model instances files
		// VersionExtractorContentHandler contentHandler =
		// createVersionExtractor(VersionExtractorType.NAMESPACE);
		// ContentHandler.Registry.INSTANCE.put(ContentHandler.Registry.HIGH_PRIORITY,
		// contentHandler);
		logger.debug("Loading: " + sourceModelInstanceURI);
		try {
			EObject upgraded = runUpgradePipeline(sourceModelInstanceURI, targetVID);

			// Write the upgraded output to the build directory as a debugging artifact,
			// leaving the source-tree corpus untouched.
			writeUpgradedArtifact(targetVID, upgraded);

			// Content-verify: the upgraded output must match the known-good target instance
			// committed in the corpus, structurally (feature-by-feature, with shared
			// package/EClass identity), not merely load without error. Skipped for the
			// documented PENDING_STANDALONE_STEPS, which still run to exercise the pipeline.
			if (verify) {
				String nsURI = eModelEvolution.findEModel(targetVID).getResourceDescriptor().getContentType();
				EPackage targetVersionEPackage = resourceSet.getPackageRegistry().getEPackage(nsURI);
				EObject expected = loadReferenceInstance(targetVID, targetVersionEPackage);
				assertModelsEqual(sourceVID, targetVID, expected, upgraded);
			}

		} catch (IOException e) {
			throw new AssertionError("I/O error upgrading " + sourceVID + " -> " + targetVID, e);
		} catch (ModelEvolutionException e) {
			throw new AssertionError("Model-evolution error upgrading " + sourceVID + " -> " + targetVID, e);
		}
	}

	/** Builds the upgrade pipeline converter (upgrader + version content-handlers) over the evolution. */
	private UpgradingURIConverter buildUpgradingConverter() {
		return buildUpgradingConverter(eModelEvolution);
	}

	private UpgradingURIConverter buildUpgradingConverter(EModelEvolution evolution) {
		IModelUpgrader upgrader = new EModelEvolutionModelUpgrader(evolution);
		upgrader.setResourceSet(resourceSet);
		UpgradingURIConverter upgradingConverter = new UpgradingURIConverter(upgrader);
		upgradingConverter.getContentHandlers().add(createVersionExtractor(VersionExtractorType.NAMESPACE));
		upgradingConverter.getContentHandlers().add(createVersionExtractor(VersionExtractorType.MULTIPLE_ATTRIBUTE));
		upgradingConverter.getContentHandlers().add(createVersionExtractor(VersionExtractorType.SINGLE_ATTRIBUTE));
		return upgradingConverter;
	}

	private int upgradeSequence = 0;

	/**
	 * Batch upgrade with error isolation: a directory of generated 2.3.0 instances plus a
	 * deliberately-corrupt file is upgraded to 2.4.0; the corrupt file is isolated as a failure
	 * (never aborting the run) and every good file produces an output. Exercises
	 * {@link BatchUpgrader}.
	 */
	public void testBatchUpgradeIsolatesFailures() throws Exception {
		File inputDir = java.nio.file.Files.createTempDirectory("batch-in-").toFile();
		File outputDir = java.nio.file.Files.createTempDirectory("batch-out-").toFile();

		int goodCount = 5;
		for (int seed = 0; seed < goodCount; seed++) {
			EObject library = GeneratedLibraryFactory.generate(new java.util.Random(100 + seed));
			File file = new File(inputDir, "library-" + seed + ".library");
			Resource resource = resourceSet.createResource(URI.createFileURI(file.getAbsolutePath()),
					GeneratedLibraryFactory.currentNsUri());
			resource.getContents().add(library);
			resource.save(null);
			resource.unload();
			resourceSet.getResources().remove(resource);
		}
		// A corrupt instance (isolated as a failure) and a non-matching file (ignored).
		java.nio.file.Files.write(new File(inputDir, "corrupt.library").toPath(),
				"<not-valid-xml".getBytes(java.nio.charset.StandardCharsets.UTF_8));
		java.nio.file.Files.write(new File(inputDir, "notes.txt").toPath(),
				"ignore me".getBytes(java.nio.charset.StandardCharsets.UTF_8));

		String targetContentType = eModelEvolution.findEModel(VERSION_2_4_0).getResourceDescriptor().getContentType();
		BatchUpgrader batchUpgrader = new BatchUpgrader(buildUpgradingConverter(), targetContentType);
		BatchUpgradeReport report = batchUpgrader.upgrade(inputDir, outputDir, "library");

		assertEquals("5 good + 1 corrupt (.txt ignored)", 6, report.total());
		assertEquals("all good instances upgraded", goodCount, report.successCount());
		assertEquals("only the corrupt instance failed", 1, report.failureCount());
		assertTrue("the corrupt file is isolated with a reason",
				report.getFailed().containsKey("corrupt.library"));

		File[] outputs = outputDir.listFiles(new java.io.FilenameFilter() {
			public boolean accept(File dir, String name) {
				return name.endsWith(".library");
			}
		});
		assertEquals("one upgraded output per good input", goodCount, outputs.length);
		for (File output : outputs) {
			assertTrue("upgraded output " + output.getName() + " is non-empty", output.length() > 0);
		}
		logger.info(report.render().trim());
	}

	/**
	 * Runs the full upgrade pipeline for one source instance URI and returns the migrated root
	 * object (the target version is detected/target-set exactly as the acceptance test does).
	 */
	private EObject runUpgradePipeline(URI sourceModelInstanceURI, VersionIdentifier targetVID)
			throws IOException, ModelEvolutionException {
		return runUpgradePipeline(eModelEvolution, sourceModelInstanceURI, targetVID);
	}

	private EObject runUpgradePipeline(EModelEvolution evolution, URI sourceModelInstanceURI,
			VersionIdentifier targetVID) throws IOException, ModelEvolutionException {
		UpgradingURIConverter upgradingConverter = buildUpgradingConverter(evolution);

		Map<String, Object> options = new HashMap<String, Object>();
		String nsURI = evolution.findEModel(targetVID).getResourceDescriptor().getContentType();
		options.put(UpgradingURIConverter.OPTION_TARGET_MODEL_CONTENT_TYPE, nsURI);
		options.put(UpgradingURIConverter.OPTION_PROGRESS_MONITOR, new Printing(System.out));
		InputStream inputStream = upgradingConverter.createInputStream(sourceModelInstanceURI, options);

		EPackage targetVersionEPackage = resourceSet.getPackageRegistry().getEPackage(nsURI);
		assertNotNull("No target EPackage registered for " + nsURI, targetVersionEPackage);

		// In-memory target URI (the factory is chosen by content type, so the URI is immaterial);
		// unique per call so repeated pipeline runs in one test don't collide in the ResourceSet.
		URI upgradedURI = URI.createURI("upgraded:/" + targetVID + "/" + (upgradeSequence++) + "/" + instanceFileName);
		Resource upgradedResource = resourceSet.createResource(upgradedURI, nsURI);
		upgradedResource.load(inputStream, null);
		EcoreUtil.resolveAll(upgradedResource);
		assertFalse("Upgrade to " + targetVID + " produced no root object",
				upgradedResource.getContents().isEmpty());
		return upgradedResource.getContents().get(0);
	}

	/**
	 * {@link UpgradingResourceSet} is the framework's all-in-one alternative to assembling the upgrade
	 * pieces by hand: construct it from the evolution, call {@code init()}, and {@code getResource(oldUri,
	 * true)} upgrades an older instance to the most recent version on load — no explicit
	 * {@link UpgradingURIConverter}, target content type, or manual registry wiring.
	 */
	public void testUpgradingResourceSetUpgradesToMostRecent() throws Exception {
		URI source = TestModelUtil.getTestModelInstanceURI("www.humanfactor.com", "Library", VERSION_0_5_0);

		UpgradingResourceSet upgradingResourceSet = new UpgradingResourceSet(eModelEvolution);
		upgradingResourceSet.init();

		Resource loaded = upgradingResourceSet.getResource(source, true);
		EcoreUtil.resolveAll(loaded);
		assertFalse("all-in-one load produced a root object", loaded.getContents().isEmpty());

		String mostRecentNsURI = eModelEvolution.getMostRecentEModelVersion().getRootEPackage().getNsURI();
		assertEquals("upgraded to the most recent version on load", mostRecentNsURI,
				loaded.getContents().get(0).eClass().getEPackage().getNsURI());
	}

	/**
	 * The evolution source is configurable. Instead of handing the built evolution to the constructor,
	 * publish it into the global {@link EModelEvolution.Registry} and let the resource set resolve it
	 * from a version nsURI the consumer already knows ({@link UpgradingResourceSet#fromRegistry}) — the
	 * "assume the registries are populated" consumption model. The upgrade is identical to the
	 * constructor path.
	 */
	public void testUpgradingResourceSetResolvesEvolutionFromRegistry() throws Exception {
		URI source = TestModelUtil.getTestModelInstanceURI("www.humanfactor.com", "Library", VERSION_0_5_0);
		String baseNsURI = eModelEvolution.findEModel(VERSION_0_5_0).getRootEPackage().getNsURI();

		Object previous = EModelEvolution.Registry.INSTANCE.get(baseNsURI);
		EModelEvolution.Registry.INSTANCE.put(baseNsURI, eModelEvolution);
		try {
			assertSame("registry resolves the published evolution by nsURI", eModelEvolution,
					EModelEvolution.Registry.INSTANCE.getEModelEvolution(baseNsURI));

			UpgradingResourceSet registryResourceSet = UpgradingResourceSet.fromRegistry(baseNsURI);
			registryResourceSet.init();

			Resource loaded = registryResourceSet.getResource(source, true);
			EcoreUtil.resolveAll(loaded);
			assertFalse("registry-resolved load produced a root object", loaded.getContents().isEmpty());

			String mostRecentNsURI = eModelEvolution.getMostRecentEModelVersion().getRootEPackage().getNsURI();
			assertEquals("registry-resolved resource set upgrades to the most recent version, like the constructor",
					mostRecentNsURI, loaded.getContents().get(0).eClass().getEPackage().getNsURI());
		} finally {
			if (previous == null) {
				EModelEvolution.Registry.INSTANCE.remove(baseNsURI);
			} else {
				EModelEvolution.Registry.INSTANCE.put(baseNsURI, previous);
			}
		}
	}

	/**
	 * The zero-configuration form: when exactly one model lineage is registered, {@code new
	 * UpgradingResourceSet()} (no arg) resolves it from the global {@link EModelEvolution.Registry}
	 * without the consumer naming any version nsURI — the upgrade is identical to the other constructors.
	 * The whole registry is snapshotted and reduced to this one lineage for the test (the standalone
	 * classpath scan in {@code setUp} may have registered several), then restored.
	 */
	public void testUpgradingResourceSetDefaultsToSoleRegisteredEvolution() throws Exception {
		URI source = TestModelUtil.getTestModelInstanceURI("www.humanfactor.com", "Library", VERSION_0_5_0);
		String baseNsURI = eModelEvolution.findEModel(VERSION_0_5_0).getRootEPackage().getNsURI();

		Map<String, Object> snapshot = new HashMap<String, Object>(EModelEvolution.Registry.INSTANCE);
		EModelEvolution.Registry.INSTANCE.clear();
		try {
			// Exactly one distinct lineage registered — so the no-arg default is unambiguous.
			EModelEvolution.Registry.INSTANCE.put(baseNsURI, eModelEvolution);
			assertSame("the registry now resolves a single default evolution", eModelEvolution,
					EModelEvolution.Registry.INSTANCE.getEModelEvolution());

			UpgradingResourceSet defaultResourceSet = new UpgradingResourceSet();
			defaultResourceSet.init();

			Resource loaded = defaultResourceSet.getResource(source, true);
			EcoreUtil.resolveAll(loaded);
			assertFalse("default-resolved load produced a root object", loaded.getContents().isEmpty());

			String mostRecentNsURI = eModelEvolution.getMostRecentEModelVersion().getRootEPackage().getNsURI();
			assertEquals("no-arg resource set upgrades to the most recent version, like the constructors",
					mostRecentNsURI, loaded.getContents().get(0).eClass().getEPackage().getNsURI());
		} finally {
			EModelEvolution.Registry.INSTANCE.clear();
			EModelEvolution.Registry.INSTANCE.putAll(snapshot);
		}
	}

	/**
	 * Stage-1 opt-in: build the evolution by <b>reading the {@code .evolution} resource</b> (no
	 * classpath scan) and confirm it upgrades identically to the scanned evolution. {@code setUp}
	 * wrote a portable {@code library.evolution}; {@link ResourceEvolutionSource} loads it and makes
	 * its dynamic packages resolve via the class loader (populating the platform resource map).
	 */
	public void testResourceModeEvolutionUpgradesLikeScan() throws Exception {
		File evolutionFile = new File("library.evolution");
		assertTrue("setUp should have written library.evolution", evolutionFile.isFile());
		EModelEvolution resourceEvolution = ResourceEvolutionSource.load(
				URI.createFileURI(evolutionFile.getAbsolutePath()).toString(), getClass().getClassLoader());
		assertFalse("resource-loaded evolution has models", resourceEvolution.getModels().isEmpty());

		// Scan-free package resolution: a dynamic descriptor resolves its EPackage via the platform
		// resource map that ResourceEvolutionSource populated from the class loader — no classpath scan.
		VersionedEPackageDescriptor dynamic = resourceEvolution.findEPackageDescriptor("Library",
				new VersionIdentifier(0, 5, 0), EPackageDescriptorType.DYNAMIC);
		assertNotNull("dynamic 0.5.0 descriptor present", dynamic);
		assertNotNull("dynamic 0.5.0 EPackage resolves scan-free", dynamic.getEPackage());

		// Stage 2: the portable re-emit recorded each step's migrator implementation class in the
		// .evolution, so read-mode needs no migrator scan at all.
		assertFalse("stage-2 .evolution records migrator class names (no scan needed)",
				ResourceEvolutionSource.needsMigratorScan(resourceEvolution));
		int migratorsWithClassName = 0;
		for (EModel model : resourceEvolution.getModels()) {
			Migrator migrator = model.getMigrator();
			if (migrator != null) {
				assertNotNull("recorded migrator class name for " + model.getRootEPackage().getNsURI(),
						migrator.getMigratorClassName());
				assertFalse("recorded migrator class name is non-empty",
						migrator.getMigratorClassName().trim().isEmpty());
				migratorsWithClassName++;
			}
		}
		assertTrue("evolution has at least one migrator step", migratorsWithClassName > 0);

		// Prove the wiring is scan-free: drop every recorded migrator from the global registry, then
		// re-wire purely from the class names in the file, and confirm each source nsURI resolves again
		// to a freshly-instantiated migrator (no ClasspathMigratorScanner involved).
		java.util.Map<String, IMigrator> saved = new java.util.LinkedHashMap<String, IMigrator>();
		for (EModel model : resourceEvolution.getModels()) {
			if (model.getMigrator() != null) {
				String key = model.getRootEPackage().getNsURI();
				saved.put(key, IMigrator.Registry.INSTANCE.getMigrator(key));
			}
		}
		try {
			for (String key : saved.keySet()) {
				IMigrator.Registry.INSTANCE.remove(key);
				assertNull("migrator cleared before name-wiring: " + key,
						IMigrator.Registry.INSTANCE.getMigrator(key));
			}
			ResourceEvolutionSource.wireMigratorsByClassName(resourceEvolution, getClass().getClassLoader());
			for (String key : saved.keySet()) {
				assertNotNull("migrator re-wired by class name (scan-free): " + key,
						IMigrator.Registry.INSTANCE.getMigrator(key));
			}
		} finally {
			for (java.util.Map.Entry<String, IMigrator> entry : saved.entrySet()) {
				if (entry.getValue() != null) {
					IMigrator.Registry.INSTANCE.put(entry.getKey(), entry.getValue());
				}
			}
		}

		// Functional equivalence: upgrade 2.0.0 -> 2.1.0 through the resource-loaded evolution and
		// check it matches the same known-good corpus instance the scan-mode test verifies against.
		VersionIdentifier source = new VersionIdentifier(2, 0, 0);
		VersionIdentifier target = new VersionIdentifier(2, 1, 0);
		URI sourceURI = TestModelUtil.getTestModelInstanceURI("www.humanfactor.com", "Library", source);
		EObject upgraded = runUpgradePipeline(resourceEvolution, sourceURI, target);

		String nsURI = resourceEvolution.findEModel(target).getResourceDescriptor().getContentType();
		EPackage targetVersionEPackage = resourceSet.getPackageRegistry().getEPackage(nsURI);
		EObject expected = loadReferenceInstance(target, targetVersionEPackage);
		assertModelsEqual(source, target, expected, upgraded);
	}

	/**
	 * §9.3 decisive equivalence gate for Phase 4 (see {@code docs/EModel-Evolution-Authority-Design.md}):
	 * the same instance upgraded through the scan-derived evolution and through the read-back {@code
	 * .evolution} snapshot must yield the <b>same object graph</b>. Structural equivalence
	 * ({@code EvolutionSourceEquivalenceTest}) is necessary but not sufficient — this is the sufficient
	 * check. Upgrades {@code gutenberg.library} across the full {@code 0.5.0 -> 2.4.0} lineage via each
	 * source and asserts the results are structurally identical, exercising the whole read path end to
	 * end: descriptor URI re-resolution, {@code Class.forName} migrator wiring, and every migrator step
	 * (dynamic and generated, including the nested Person packages).
	 */
	public void testResourceModeUpgradesToTheSameGraphAsScan() throws Exception {
		File evolutionFile = new File("library.evolution");
		assertTrue("setUp should have written library.evolution", evolutionFile.isFile());
		EModelEvolution resourceEvolution = ResourceEvolutionSource.load(
				URI.createFileURI(evolutionFile.getAbsolutePath()).toString(), getClass().getClassLoader());

		URI sourceURI = TestModelUtil.getTestModelInstanceURI("www.humanfactor.com", "Library", VERSION_0_5_0);

		EObject viaScan = runUpgradePipeline(eModelEvolution, sourceURI, VERSION_2_4_0);
		EObject viaRead = runUpgradePipeline(resourceEvolution, sourceURI, VERSION_2_4_0);

		assertEquals("both sources upgrade to the same terminal nsURI",
				viaScan.eClass().getEPackage().getNsURI(), viaRead.eClass().getEPackage().getNsURI());
		assertTrue("the upgraded object graph is identical whether the lineage came from the scan or the snapshot",
				EcoreUtil.equals(viaScan, viaRead));
	}

	/**
	 * Property-based confidence beyond the single golden {@code gutenberg.library}: generate many
	 * random-but-valid current (2.3.0) Library instances, run each through the real upgrade
	 * pipeline to 2.4.0, and assert the migration's invariants hold (the two book containments
	 * merge without loss, pages carried across as strings, authors/writers/patrons preserved, the
	 * result validates, no dangling references). See {@link GeneratedLibraryFactory}.
	 */
	public void testGeneratedInstancesRoundTripThrough2_4_0() throws Exception {
		int iterations = 25;
		for (int seed = 0; seed < iterations; seed++) {
			EObject source = GeneratedLibraryFactory.generate(new java.util.Random(seed));

			// Serialize as a 2.3.0 instance to a temp file so the pipeline detects its version.
			File temp = File.createTempFile("generated-library-" + seed + "-", ".library");
			temp.deleteOnExit();
			URI sourceURI = URI.createFileURI(temp.getAbsolutePath());
			Resource sourceResource = resourceSet.createResource(sourceURI, GeneratedLibraryFactory.currentNsUri());
			sourceResource.getContents().add(source);
			sourceResource.save(null);

			EObject upgraded = runUpgradePipeline(sourceURI, VERSION_2_4_0);
			GeneratedLibraryFactory.assertMigrated(seed, source, upgraded);

			// Keep the ResourceSet from accumulating 25 instances' worth of state.
			sourceResource.unload();
			resourceSet.getResources().remove(sourceResource);
		}
		logger.info("Property round-trip: " + iterations + " generated instances migrated 2.3.0 -> 2.4.0 cleanly");
	}

	/**
	 * A migration <b>performance profile</b> a developer can read to see what drives cost, using the
	 * upgrader's {@link MigrationMetrics}. Two views:
	 * <ol>
	 * <li><b>Per-step breakdown</b> — one corpus instance up the whole 2.0.0 → 2.4.0 chain, so the
	 * table shows which single-version transition dominates (the original observation that motivated
	 * this: cost is not evenly spread across steps).</li>
	 * <li><b>Cost vs model size</b> — deterministic 2.3.0 instances of growing size upgraded to
	 * 2.4.0, showing migration cost tracks the number of objects.</li>
	 * </ol>
	 * It reports both tables and asserts the robust structural facts (metrics captured, object counts
	 * scale); absolute timings are host-dependent and reported, not asserted. See
	 * {@code docs/EModel-Migration-Performance.md}.
	 */
	public void testMigrationPerformanceProfile() throws Exception {
		// (1) Per-step breakdown over the corpus 2.0.0 -> 2.4.0 chain.
		URI corpusSource = TestModelUtil.getTestModelInstanceURI("www.humanfactor.com", "Library", VERSION_2_0_0);
		MigrationMetrics chain = upgradeAndCollectMetrics(corpusSource, VERSION_2_4_0);
		assertNotNull("per-step metrics captured", chain);
		assertTrue("a multi-version upgrade records at least two steps", chain.getSteps().size() >= 2);

		StringBuilder perStep = new StringBuilder("\n=== Per-step migration timing (corpus 2.0.0 -> 2.4.0) ===\n");
		perStep.append(String.format("%-20s %-10s%n", "step", "ms"));
		for (MigrationMetrics.Step step : chain.getSteps()) {
			perStep.append(String.format("%-20s %-10.1f%n", step.getFromVersion() + " -> " + step.getToVersion(),
					step.getElapsedMillis()));
		}
		perStep.append(String.format("total %.1f ms over %d source object(s); slowest step: %s%n",
				chain.getTotalElapsedMillis(), chain.getSourceObjectCount(), chain.getSlowestStep()));
		logger.info(perStep.toString());
		System.out.println(perStep);

		// (2) Cost vs model size: generated 2.3.0 instances of growing size, upgraded to 2.4.0.
		int[][] sizes = { { 5, 10, 5 }, { 10, 20, 10 }, { 20, 40, 20 }, { 40, 50, 40 } };
		StringBuilder scaling = new StringBuilder("\n=== Migration cost vs model size (generated 2.3.0 -> 2.4.0) ===\n");
		scaling.append(String.format("%-14s %-10s%n", "objects", "ms"));
		int previousObjects = -1;
		for (int[] size : sizes) {
			EObject instance = GeneratedLibraryFactory.generateSized(size[0], size[1], size[2]);
			File temp = File.createTempFile("perf-lib-", ".library");
			temp.deleteOnExit();
			URI uri = URI.createFileURI(temp.getAbsolutePath());
			Resource resource = resourceSet.createResource(uri, GeneratedLibraryFactory.currentNsUri());
			resource.getContents().add(instance);
			resource.save(null);
			resource.unload();
			resourceSet.getResources().remove(resource);

			MigrationMetrics metrics = upgradeAndCollectMetrics(uri, VERSION_2_4_0);
			assertNotNull("scaling metrics captured", metrics);
			int objects = metrics.getSourceObjectCount();
			assertTrue("object count grows with requested size (" + objects + " > " + previousObjects + ")",
					objects > previousObjects);
			previousObjects = objects;
			scaling.append(String.format("%-14d %-10.1f%n", objects, metrics.getTotalElapsedMillis()));
		}
		logger.info(scaling.toString());
		System.out.println(scaling);
	}

	/**
	 * Upgrades {@code sourceURI} to {@code targetVID} through a dedicated upgrader, and returns that
	 * upgrader's {@link MigrationMetrics} (per-step timing + source object count). Mirrors
	 * {@link #buildUpgradingConverter} but keeps the upgrader reference so its metrics are readable.
	 */
	private MigrationMetrics upgradeAndCollectMetrics(URI sourceURI, VersionIdentifier targetVID) throws Exception {
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(eModelEvolution);
		upgrader.setResourceSet(resourceSet);
		UpgradingURIConverter converter = new UpgradingURIConverter(upgrader);
		converter.getContentHandlers().add(createVersionExtractor(VersionExtractorType.NAMESPACE));
		converter.getContentHandlers().add(createVersionExtractor(VersionExtractorType.MULTIPLE_ATTRIBUTE));
		converter.getContentHandlers().add(createVersionExtractor(VersionExtractorType.SINGLE_ATTRIBUTE));

		Map<String, Object> options = new HashMap<String, Object>();
		options.put(UpgradingURIConverter.OPTION_TARGET_MODEL_CONTENT_TYPE,
				eModelEvolution.findEModel(targetVID).getResourceDescriptor().getContentType());
		InputStream in = converter.createInputStream(sourceURI, options);
		try {
			byte[] buffer = new byte[8192];
			while (in.read(buffer) != -1) {
				// drain so the upgrade pipeline runs to completion
			}
		} finally {
			in.close();
		}
		return upgrader.getLastRunMetrics();
	}

	/**
	 * A migration <b>memory profile</b>: peak heap vs model size, and a <b>leak guard</b> proving the
	 * framework releases per-migration memory across many upgrades. See
	 * {@code docs/EModel-Migration-Memory.md}.
	 * <p>
	 * The leak guard's primary assertions are <em>deterministic</em> — the global migrator registry
	 * and the shared resource set must not grow across upgrades (the two real EMF accumulation
	 * vectors) — because in-process heap deltas are GC-dependent and would flake. The heap delta is
	 * reported and only loosely bounded, as a catastrophic-leak backstop. Peak figures come from
	 * {@link HeapUsage} and are approximate.
	 */
	public void testMigrationMemoryProfile() throws Exception {
		// Warm up class loading / JIT so the first peak measurement isn't dominated by one-time setup.
		upgradeAndCollectMetrics(writeGeneratedInstance(GeneratedLibraryFactory.generateSized(10, 20, 10)),
				VERSION_2_4_0);

		// (1) Peak heap vs model size (report-only; peak is approximate/GC-dependent). Each sample
		// settles GC to a clean baseline, then resets the JVM peak counter, so the figure reflects the
		// upgrade's footprint above that baseline rather than uncollected garbage from earlier work.
		int[][] sizes = { { 5, 10, 5 }, { 20, 40, 20 }, { 40, 50, 40 } };
		StringBuilder peakTable = new StringBuilder("\n=== Peak heap vs model size (generated 2.3.0 -> 2.4.0) ===\n");
		peakTable.append(String.format("%-14s %-14s%n", "objects", "peak heap"));
		for (int[] size : sizes) {
			URI uri = writeGeneratedInstance(GeneratedLibraryFactory.generateSized(size[0], size[1], size[2]));
			usedHeapAfterGc();
			HeapUsage.resetPeak();
			MigrationMetrics metrics = upgradeAndCollectMetrics(uri, VERSION_2_4_0);
			peakTable.append(String.format("%-14d %-14s%n", metrics.getSourceObjectCount(),
					HeapUsage.formatBytes(HeapUsage.peakUsedBytes())));
		}
		logger.info(peakTable.toString());
		System.out.println(peakTable);

		// (2) Leak guard: upgrade one instance many times and confirm nothing accumulates.
		final int warmup = 5;
		final int iterations = 30;
		URI leakSource = writeGeneratedInstance(GeneratedLibraryFactory.generateSized(30, 40, 30));

		for (int i = 0; i < warmup; i++) {
			upgradeAndCollectMetrics(leakSource, VERSION_2_4_0);
		}

		int registryBefore = IMigrator.Registry.INSTANCE.size();
		int resourcesBefore = resourceSet.getResources().size();
		long heapBefore = usedHeapAfterGc();

		// The runtime leak guard should stay silent on this clean path (nothing accumulates).
		ResourceSetLeakWatch leakWatch = ResourceSetLeakWatch.install(resourceSet, resourcesBefore + 5);

		for (int i = 0; i < iterations; i++) {
			upgradeAndCollectMetrics(leakSource, VERSION_2_4_0);
		}

		int leakWarnings = leakWatch.getWarningCount();
		ResourceSetLeakWatch.uninstall(resourceSet);
		long heapAfter = usedHeapAfterGc();
		int registryAfter = IMigrator.Registry.INSTANCE.size();
		int resourcesAfter = resourceSet.getResources().size();
		long growthBytes = heapAfter - heapBefore;

		logger.info(String.format(
				"Leak guard: %d upgrades — registry %d->%d, shared resources %d->%d, heap %s -> %s (delta %s)",
				iterations, registryBefore, registryAfter, resourcesBefore, resourcesAfter,
				HeapUsage.formatBytes(heapBefore), HeapUsage.formatBytes(heapAfter), HeapUsage.formatBytes(growthBytes)));

		// Deterministic: the two real accumulation vectors must not grow.
		assertEquals("no migrator accumulates in the global registry across upgrades", registryBefore, registryAfter);
		assertEquals("no resource accumulates in the shared resource set across upgrades", resourcesBefore,
				resourcesAfter);
		assertEquals("the runtime leak watch stays silent on the clean upgrade path", 0, leakWarnings);
		// Backstop: heap must not balloon (generous bound; a per-upgrade retention leak over 30 runs
		// would blow far past this, while GC/JIT noise stays well under it).
		long backstopBytes = 128L * 1024 * 1024;
		assertTrue("heap growth over " + iterations + " upgrades (" + HeapUsage.formatBytes(growthBytes)
				+ ") should stay within the leak backstop", growthBytes < backstopBytes);

		// (3) Exercise the opt-in batch peak-heap report (feature under test in BatchUpgradeReport).
		File inputDir = java.nio.file.Files.createTempDirectory("mem-batch-in-").toFile();
		File outputDir = java.nio.file.Files.createTempDirectory("mem-batch-out-").toFile();
		for (int i = 0; i < 3; i++) {
			EObject instance = GeneratedLibraryFactory.generateSized(10, 20, 10);
			Resource resource = resourceSet.createResource(
					URI.createFileURI(new File(inputDir, "lib-" + i + ".library").getAbsolutePath()),
					GeneratedLibraryFactory.currentNsUri());
			resource.getContents().add(instance);
			resource.save(null);
			resource.unload();
			resourceSet.getResources().remove(resource);
		}
		String targetContentType = eModelEvolution.findEModel(VERSION_2_4_0).getResourceDescriptor().getContentType();
		BatchUpgrader batchUpgrader = new BatchUpgrader(buildUpgradingConverter(), targetContentType, true);
		BatchUpgradeReport report = batchUpgrader.upgrade(inputDir, outputDir, "library");
		assertEquals("all batch instances upgraded", 3, report.successCount());
		assertTrue("opt-in batch run records a peak-heap figure", report.getPeakHeapBytes() > 0);
		assertTrue("the report renders the peak-heap line", report.render().contains("Peak heap:"));
	}

	/** Serializes a generated 2.3.0 instance to a temp file and leaves the shared resource set clean. */
	private URI writeGeneratedInstance(EObject instance) throws IOException {
		File temp = File.createTempFile("mem-lib-", ".library");
		temp.deleteOnExit();
		URI uri = URI.createFileURI(temp.getAbsolutePath());
		Resource resource = resourceSet.createResource(uri, GeneratedLibraryFactory.currentNsUri());
		resource.getContents().add(instance);
		resource.save(null);
		resource.unload();
		resourceSet.getResources().remove(resource);
		return uri;
	}

	/** A GC-settled used-heap reading (best-effort; {@link System#gc()} is a hint, not a guarantee). */
	private static long usedHeapAfterGc() {
		for (int i = 0; i < 4; i++) {
			System.gc();
			try {
				Thread.sleep(60);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
		return HeapUsage.usedBytes();
	}

	/**
	 * Loads the known-good target instance committed in the corpus. It shares the fully
	 * populated package registry so its objects resolve to the <em>same</em> EPackage /
	 * EClass instances as the upgraded model (required by {@link EcoreUtil.EqualityHelper}),
	 * but uses a plain resource set with no upgrading converter so the on-disk target is
	 * read verbatim.
	 */
	private EObject loadReferenceInstance(VersionIdentifier targetVID, EPackage targetVersionEPackage)
			throws EPackageEvolutionFactoryException, VersionException {
		URI referenceURI = TestModelUtil.getTestModelInstanceURI("www.humanfactor.com", "Library", targetVID);
		ResourceSet referenceResourceSet = new ResourceSetImpl();
		referenceResourceSet.setPackageRegistry(resourceSet.getPackageRegistry());
		referenceResourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap()
				.put("library", new XMIResourceFactoryImpl());
		Resource referenceResource = referenceResourceSet.getResource(referenceURI, true);
		EcoreUtil.resolveAll(referenceResource);
		assertFalse("Reference instance for " + targetVID + " is empty: " + referenceURI.toFileString(),
				referenceResource.getContents().isEmpty());
		return referenceResource.getContents().get(0);
	}

	/** Fails with both serializations when the upgraded model differs from the reference. */
	private void assertModelsEqual(VersionIdentifier sourceVID, VersionIdentifier targetVID, EObject expected,
			EObject actual) {
		normalizeReferenceOrder(expected);
		normalizeReferenceOrder(actual);
		EcoreUtil.EqualityHelper equalityHelper = new EcoreUtil.EqualityHelper();
		if (!equalityHelper.equals(expected, actual)) {
			fail("Upgraded Library " + sourceVID + " -> " + targetVID
					+ " does not match the known-good instance on disk.\n=== expected (corpus) ===\n"
					+ serialize(expected) + "\n=== actual (upgraded) ===\n" + serialize(actual));
		}
	}

	/**
	 * Canonicalizes the order of multi-valued, non-containment references (e.g. a
	 * {@code Writer}'s {@code books}) by sorting them by their target's URI fragment.
	 * Such references are semantically sets — the de-dup/merge migrations legitimately
	 * emit them in a different order than the curated corpus — so the comparison should
	 * verify membership, not order. Containment order (which defines the document
	 * structure) is left untouched.
	 */
	private void normalizeReferenceOrder(EObject root) {
		// Assign every object a position number in one pre-order pass over the containment tree, then
		// sort each set-valued reference below with O(1) key lookups. The old code sorted by
		// EcoreUtil.getURI -> getURIFragment, which is O(container size) for list/feature-map
		// containments (BasicFeatureMap.indexOf is a linear scan); called from inside the sort
		// comparator it profiled as ~75% of the whole test's CPU and grew per step. eAllContents()
		// visits containment depth-first in a deterministic order, so two models with the same
		// structure at a given version number corresponding objects identically and the set-valued
		// references still align for the positional equality check.
		java.util.Map<EObject, Integer> positionIndex = new java.util.IdentityHashMap<EObject, Integer>();
		int position = 0;
		positionIndex.put(root, position++);
		for (java.util.Iterator<EObject> it = root.eAllContents(); it.hasNext();) {
			positionIndex.put(it.next(), position++);
		}
		sortReferences(root, positionIndex);
		for (java.util.Iterator<EObject> it = root.eAllContents(); it.hasNext();) {
			sortReferences(it.next(), positionIndex);
		}
	}

	@SuppressWarnings("unchecked")
	private void sortReferences(EObject eObject, final java.util.Map<EObject, Integer> positionIndex) {
		for (org.eclipse.emf.ecore.EReference reference : eObject.eClass().getEAllReferences()) {
			if (reference.isMany() && !reference.isContainment() && reference.isChangeable()
					&& !reference.isDerived() && eObject.eIsSet(reference)) {
				org.eclipse.emf.common.util.EList<EObject> values =
						(org.eclipse.emf.common.util.EList<EObject>) eObject.eGet(reference);
				if (values.size() > 1) {
					List<EObject> sorted = new ArrayList<EObject>(values);
					Collections.sort(sorted, new Comparator<EObject>() {
						public int compare(EObject a, EObject b) {
							Integer pa = positionIndex.get(a);
							Integer pb = positionIndex.get(b);
							if (pa != null && pb != null) {
								return Integer.compare(pa, pb);
							}
							// Targets outside this root's tree (e.g. cross-document references) are not
							// indexed; order them after indexed ones, by their resource URI. A valid total
							// order overall, and consistent across the two models being compared.
							if (pa != null) {
								return -1;
							}
							if (pb != null) {
								return 1;
							}
							return EcoreUtil.getURI(a).toString().compareTo(EcoreUtil.getURI(b).toString());
						}
					});
					org.eclipse.emf.common.util.ECollections.setEList(values, sorted);
				}
			}
		}
	}

	/** Serializes a copy of {@code eObject} to XMI text for a failure message. */
	private String serialize(EObject eObject) {
		try {
			XMIResource resource = new XMIResourceImpl();
			resource.getContents().add(EcoreUtil.copy(eObject));
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			Map<Object, Object> saveOptions = new HashMap<Object, Object>();
			saveOptions.put(XMLResource.OPTION_ENCODING, "UTF-8");
			resource.save(out, saveOptions);
			return out.toString("UTF-8");
		} catch (IOException e) {
			return "<unserializable: " + e.getMessage() + ">";
		}
	}

	/** Writes the upgraded model under the module's target/ for post-mortem inspection. */
	private void writeUpgradedArtifact(VersionIdentifier targetVID, EObject upgraded) {
		try {
			File outFile = new File("target/upgraded/Library/" + targetVID + "/" + instanceFileName);
			File parent = outFile.getParentFile();
			if (parent != null) {
				parent.mkdirs();
			}
			XMIResource artifact = new XMIResourceImpl(URI.createFileURI(outFile.getAbsolutePath()));
			artifact.getContents().add(EcoreUtil.copy(upgraded));
			artifact.save(null);
		} catch (IOException e) {
			logger.warn("Could not write upgraded artifact for " + targetVID, e);
		}
	}

	

	public EClass findEClassByName(EPackage ePackage, String eClassName) {
		EClass targetEClass;

		// System.out.println("Looking for match for source class '" +
		// sourceEClass.getName());

		EClassifier eClassifier = ePackage.getEClassifier(eClassName);
		if (eClassifier != null) {
			if (eClassifier instanceof EClass) {
				targetEClass = (EClass) eClassifier;
				// System.out.println("Found match for source class '" +
				// sourceEClass.getName()
				// + "': '" + targetEClass.getName() + "'");
			} else {
				logger.error("EClassifier for source class '" + eClassName + "' not an instance of eClass");
				targetEClass = null;
			}
		} else {
			logger.warn("Couldn't find a corresponding name in the target package (" + ePackage.getName()
					+ ") for class '" + eClassName + "'");
			targetEClass = null;
		}

		return targetEClass;
	}

	/*
	 * Look for an eAttribute in the target eClass that has the same name as the source eAttribute
	 */
	public EStructuralFeature findTargetFeatureByName(EClass targetEClass, String featureName) {
		EStructuralFeature targetEStructuralFeature = targetEClass.getEStructuralFeature(featureName);
		return targetEStructuralFeature;
	}

	@Override
	protected void setUp() throws Exception {
		// Logging goes through whatever SLF4J backend is on the classpath (e.g. slf4j-simple); no programmatic setup.

		// resourceSet.setPackageRegistry(new VersionedEPackageRegistry());

		resourceSet = new ResourceSetImpl();

		// Standalone bootstrap: a single classpath scan of the plugin.xml contributions
		// (the same ones Eclipse reads) populates this ResourceSet's package/resource-factory
		// registries, the genmodel-location map, and the global migrator/evolution registries
		// — including registering the compiled generated EPackages so the
		// GeneratedEPackageDescriptors resolve to them. Replaces hand-touching each
		// generated package's eINSTANCE.
		EModelRegistrySetup.initialize(resourceSet);

		eModelEvolution = TestModelUtil.createLibraryEModelEvolution();

		// Populate the registries the ResourceSet so it can read and write all
		// the model formats.
		List<EModel> eModels = eModelEvolution.getModels();
		for (EModel model : eModels) {

			List<VersionedEPackageDescriptor> ePackageDescriptors = model.getDependentEPackages();
			for (VersionedEPackageDescriptor versionedEPackageDescriptor : ePackageDescriptors) {
				resourceSet.getPackageRegistry().put(versionedEPackageDescriptor.getNsURI(),
						versionedEPackageDescriptor);
			}

			ResourceDescriptor resourceDescriptor = model.getResourceDescriptor();
			Factory.Descriptor factoryDescriptor = resourceDescriptor.getFactoryDescriptor();
			resourceSet.getResourceFactoryRegistry().getContentTypeToFactoryMap().put(
					resourceDescriptor.getContentType(), factoryDescriptor);
			// Also register globally: throwaway ResourceSets created deep in the migration
			// pipeline (e.g. CopierMigrator.createMigratedResource) fall back to the global
			// registry, which — unlike in Eclipse — nothing populates in standalone mode.
			Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap().put(
					resourceDescriptor.getContentType(), factoryDescriptor);
		}

		// Register all the ways the version information can be extracted from
		// the model instances files. This matches NS URIs such as
		// 'http:///com.humanfactor.emf.modelmanager.test/1.0.13/Library'
		VersionExtractorContentHandler contentHandler = createVersionExtractor(VersionExtractorType.NAMESPACE);
		// ContentHandler.Registry.INSTANCE.put(ContentHandler.Registry.HIGH_PRIORITY,
		// contentHandler);
		// ModelUpgrader upgrader = new
		// LibraryModelUpgrader(CopierType.NAME_MATCHING_COPIER);

		IModelUpgrader upgrader = new EModelEvolutionModelUpgrader(eModelEvolution);
		upgrader.setResourceSet(resourceSet);
		UpgradingURIConverter upgradingConverter = new UpgradingURIConverter(upgrader);
		upgradingConverter.getContentHandlers().add(contentHandler);

		resourceSet.setURIConverter(upgradingConverter);

		saveEModelEvolution(eModelEvolution);

		super.setUp();
	}

	public EModel createEModel(VersionIdentifier rootVersionId, EPackageDescriptorType descriptorType,
			EModel nextEModel, VersionCopier versionCopier) throws VersionedEPackageException {
		VersionedEPackageDescriptor descriptor = eModelEvolution.findEPackageDescriptor("Library", rootVersionId,
				descriptorType);
		return createEModel(rootVersionId, descriptor, nextEModel, versionCopier);
	}

	public EModel createEModel(VersionIdentifier rootVersionId, VersionedEPackageDescriptor descriptor,
			EModel nextEModel, final VersionCopier versionCopier) {
		EModel eModel = EModelFactory.eINSTANCE.createEModel();

		ResourceDescriptor resourceDescriptor = EModelFactory.eINSTANCE.createGeneratedResourceDescriptor();
		resourceDescriptor.setContentType(descriptor.getNsURI());
		resourceDescriptor.setExtension("library");
		eModelEvolution.getResourceDescriptors().add(resourceDescriptor);

		eModel.setResourceDescriptor(resourceDescriptor);

		SerializationOption option = EModelFactory.eINSTANCE.createSerializationOption();
		option.setKey(findOptionKey(SaveOptionKeyType.OPTION_ENCODING.getName()));
		option.setValue("UTF-8");
		resourceDescriptor.getSerializationOptions().add(option);

		eModel.getDependentEPackages().add(descriptor);
		eModel.setVersionId(rootVersionId);

		if (nextEModel != null) {

			Migrator migrator = new CopierMigratorOrig() {
				@Override
				public VersionCopier createCopier(EModel targetEModel) {
					return versionCopier;
				}
			};
			migrator.setNextEModel(nextEModel);
			eModel.setMigrator(migrator);
		}

		return eModel;
	}

	public OptionKey findOptionKey(String name) {
		OptionKey key = null;
		List<OptionKey> keys = eModelEvolution.getOptionKeys();
		for (OptionKey optionKey : keys) {
			if (optionKey.getName().equals(name)) {
				key = optionKey;
				break;
			}
		}
		return key;
	}

	public List<OptionKey> createLoadOptionKeys() {
		List<OptionKey> optionKeys = new ArrayList<OptionKey>();

		optionKeys
				.add(createLoadOptionKey(LoadOptionKeyType.OPTION_DOM_USE_NAMESPACES_IN_SCOPE, OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_LAX_FEATURE_PROCESSING, OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS,
				OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_RECORD_UNKNOWN_FEATURE, OptionDataType.BOOLEAN));
		optionKeys
				.add(createLoadOptionKey(LoadOptionKeyType.OPTION_USE_ENCODED_ATTRIBUTE_STYLE, OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_USE_LEXICAL_HANDLER, OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_DEFER_ATTACHMENT, OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_DEFER_IDREF_RESOLUTION, OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_USE_DEPRECATED_METHODS, OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_DISABLE_NOTIFY, OptionDataType.BOOLEAN));

		return optionKeys;
	}

	public List<OptionKey> createSaveOptionKeys() {
		List<OptionKey> optionKeys = new ArrayList<OptionKey>();

		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_ENCODING, OptionDataType.STRING));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_XML_VERSION, OptionDataType.STRING));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_PROCESS_DANGLING_HREF, OptionDataType.STRING));

		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_KEEP_DEFAULT_CONTENT, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_SAVE_TYPE_INFORMATION, OptionDataType.BOOLEAN));
		optionKeys
				.add(createSaveOptionKey(SaveOptionKeyType.OPTION_USE_ENCODED_ATTRIBUTE_STYLE, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_DECLARE_XML, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_FORMATTED, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_SAVE_DOCTYPE, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_SCHEMA_LOCATION, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_SCHEMA_LOCATION_IMPLEMENTATION,
				OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_SKIP_ESCAPE, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_SKIP_ESCAPE_URI, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_CONFIGURATION_CACHE, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_USE_FILE_BUFFER, OptionDataType.BOOLEAN));

		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_LINE_WIDTH, OptionDataType.INTEGER));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_FLUSH_THRESHOLD, OptionDataType.INTEGER));

		return optionKeys;
	}

	public OptionKey createLoadOptionKey(LoadOptionKeyType loadOptionKeyType, OptionDataType optionDataType) {
		return createLoadOptionKey(loadOptionKeyType.getName(), loadOptionKeyType.getLiteral(), optionDataType);
	}

	public OptionKey createSaveOptionKey(SaveOptionKeyType saveOptionKeyType, OptionDataType optionDataType) {
		return createSaveOptionKey(saveOptionKeyType.getName(), saveOptionKeyType.getLiteral(), optionDataType);
	}

	public OptionKey createLoadOptionKey(String name, String literal, OptionDataType optionDataType) {
		OptionKey optionKey;
		optionKey = findOptionKey(name);
		if (optionKey == null) {
			optionKey = EModelFactory.eINSTANCE.createOptionKey();
			optionKey.setDataType(optionDataType);
			optionKey.setLoadOption(true);
			optionKey.setName(name);
			optionKey.setLiteral(literal);
		} else {
			optionKey.setLoadOption(true);
		}
		return optionKey;
	}

	public OptionKey createSaveOptionKey(String name, String literal, OptionDataType optionDataType) {
		OptionKey optionKey;
		optionKey = findOptionKey(name);
		if (optionKey == null) {
			optionKey = EModelFactory.eINSTANCE.createOptionKey();
			optionKey.setDataType(optionDataType);
			optionKey.setSaveOption(true);
			optionKey.setName(name);
			optionKey.setLiteral(literal);
		} else {
			optionKey.setSaveOption(true);
		}
		return optionKey;
	}

	@Override
	protected void tearDown() throws Exception {
		// TODO Auto-generated method stub
		super.tearDown();
	}

	public void saveEModelEvolution(EModelEvolution evolution) throws IOException {
		ResourceSet resourceSet = new ResourceSetImpl();
		Resource.Factory.Registry.INSTANCE.getExtensionToFactoryMap().put("emodel", new EModelResourceFactoryImpl());
		// resourceSet.getPackageRegistry().put("http://humanfactor.com/1.0.0/eModel",
		// EModelPackage.eINSTANCE);
		URI evolutionURI = URI.createFileURI("library-evolution.emodel");
		Resource resource = resourceSet.createResource(evolutionURI);
		logger.debug("Saved emodel '" + evolutionURI.toFileString());
		resource.getContents().add(evolution);
		resource.save(null);
	}

	public static void main(String[] args) throws Exception {
		ModelVersionUpgradeTest testCase = new ModelVersionUpgradeTest("testNamespaceVersionExtractor");
		testCase.setUp();
		// testCase.testStaticCopier();
		// logger.debug("Successful static load");

		// testCase.testDynamicCopier();

		// for (VersionExtractorType versionExtractorType :
		// VersionExtractorType.values()) {
		// testCase.testVersionExtractor(versionExtractorType);
		// }

		//testCase.testSingleStepModelUpgrade(VERSION_0_5_0, VERSION_0_6_0);
		//testCase.testSingleStepModelUpgrade(VERSION_0_6_0, VERSION_1_0_0);
		// testCase.testSingleStepModelUpgrade(VERSION_1_0_0, VERSION_1_1_0);
		//testCase.testSingleStepModelUpgrade(VERSION_1_1_0, VERSION_2_0_0);
		// testCase.testSingleStepModelUpgrade(VERSION_2_0_0, VERSION_2_1_0);
		// testCase.testSingleStepModelUpgrade(VERSION_2_1_0, VERSION_2_1_5);
		 testCase.testSingleStepModelUpgrade(VERSION_2_1_5, VERSION_2_2_0);

		// testCase.testAllSingleStepModelUpgrades();

		// testCase.testSingleStepModelUpgrade();
		// logger.debug("File encoding: " +
		// System.getProperty("file.encoding"));
		// testCase.loadDiff(new VersionIdentifier(1, 0, 0));
	}
}
