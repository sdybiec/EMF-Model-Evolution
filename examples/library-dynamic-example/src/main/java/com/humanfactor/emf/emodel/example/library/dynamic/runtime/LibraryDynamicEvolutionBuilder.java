package com.humanfactor.emf.emodel.example.library.dynamic.runtime;

import java.util.Collections;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.LoadOptionKeyType;
import com.humanfactor.emf.emodel.SaveOptionKeyType;
import com.humanfactor.emf.emodel.SerializationOption;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.evolutionbuilder.BaseEvolutionBuilder;
import com.humanfactor.emf.emodel.evolutionbuilder.ModelDirectoryEPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.packageevolution.factory.directory.EPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Builds the all-dynamic Library evolution for the example. Unlike the corpus's builder (which registers the
 * tail versions as generated packages), every version here is {@link EPackageDescriptorType#DYNAMIC} —
 * sourced from the {@code .ecore} files under {@code model/} via
 * {@link ModelDirectoryEPackageEvolutionBuilderFactory}, so no generated Java is involved. The migrator chain
 * is discovered by scanning the example's migrator package; each {@code CopierMigrator} self-describes its
 * source/target nsURIs, so the links are not hand-listed.
 */
public class LibraryDynamicEvolutionBuilder extends BaseEvolutionBuilder {

	private static Logger logger = LoggerFactory.getLogger(LibraryDynamicEvolutionBuilder.class);

	private static final String MIGRATOR_PACKAGE = "com.humanfactor.emf.emodel.example.library.dynamic.migrator";

	private final String pluginBaseUrl;

	private VersionIdentifier V0_5_0, V0_6_0, V1_0_0, V1_1_0, V2_0_0, V2_1_0, V2_1_5, V2_2_0, V2_3_0, V2_4_0;
	private VersionIdentifier PERSON_1_1_0, PERSON_1_1_1;

	/**
	 * @param modelBaseUrl a {@code file:} (or {@code jar:}) URL ending in {@code /} whose {@code model/}
	 *                     subtree holds the versioned ecores (e.g. the classpath root {@code target/classes/})
	 */
	public LibraryDynamicEvolutionBuilder(String modelBaseUrl) {
		this.pluginBaseUrl = modelBaseUrl.endsWith("/") ? modelBaseUrl : modelBaseUrl + "/";
		try {
			V0_5_0 = new VersionIdentifier(0, 5, 0);
			V0_6_0 = new VersionIdentifier(0, 6, 0);
			V1_0_0 = new VersionIdentifier(1, 0, 0);
			V1_1_0 = new VersionIdentifier(1, 1, 0);
			V2_0_0 = new VersionIdentifier(2, 0, 0);
			V2_1_0 = new VersionIdentifier(2, 1, 0);
			V2_1_5 = new VersionIdentifier(2, 1, 5);
			V2_2_0 = new VersionIdentifier(2, 2, 0);
			V2_3_0 = new VersionIdentifier(2, 3, 0);
			V2_4_0 = new VersionIdentifier(2, 4, 0);
			PERSON_1_1_0 = new VersionIdentifier(1, 1, 0);
			PERSON_1_1_1 = new VersionIdentifier(1, 1, 1);
		} catch (VersionException e) {
			throw new IllegalStateException(e);
		}
	}

	private final EPackageEvolutionBuilderFactory factory = new ModelDirectoryEPackageEvolutionBuilderFactory() {
		@Override
		protected String[] getEcoreFileNames(String packageId) {
			return new String[] { packageId.equals("Person") ? "person.ecore" : "library.ecore" };
		}

		@Override
		protected String[] getGenModelFileNames(String packageId) {
			return new String[0];
		}

		@Override
		protected MetadataExtractor getMetadataExtractor() {
			// The directory factory hands the extractor each ecore's FILE URI, so derive the version/packageId
			// from the ecore's own nsURI (not filesystem segments, which would hit '/home/user/...').
			return new NsUriMetadataExtractor();
		}

		@Override
		protected String getModelPluginSymbolicName() {
			return "com.humanfactor.emf.emodel.example.library.dynamic";
		}

		@Override
		protected String getPluginBaseURL() {
			return pluginBaseUrl;
		}
	};

	@Override
	public EPackageEvolutionBuilderFactory getPackageEvolutionBuilderFactory() {
		return factory;
	}

	@Override
	protected String[] getPackageIds() {
		return new String[] { "Library", "Person" };
	}

	@Override
	public String getNSURIRegExPattern() {
		return "http://www.humanfactor.com/Library/\\d+\\.\\d+\\.\\d+$";
	}

	@Override
	public void buildEModels() throws VersionedEPackageException {
		// Newest-first, every version DYNAMIC. Each Library version's dependent (external) Person package is
		// wired explicitly; the nested Person 1.0.0/1.0.5 subpackages ride inside library210/library215.
		EModel v2_4_0 = createEModel("Library", V2_4_0, EPackageDescriptorType.DYNAMIC);
		if (v2_4_0 != null) {
			addDependent(v2_4_0, "Person", PERSON_1_1_0);
			eModelEvolution.getModels().add(v2_4_0);
		}
		EModel v2_3_0 = createEModel("Library", V2_3_0, EPackageDescriptorType.DYNAMIC, v2_4_0);
		if (v2_3_0 != null) {
			addDependent(v2_3_0, "Person", PERSON_1_1_1);
			eModelEvolution.getModels().add(v2_3_0);
		}
		EModel v2_2_0 = createEModel("Library", V2_2_0, EPackageDescriptorType.DYNAMIC, v2_3_0);
		if (v2_2_0 != null) {
			addDependent(v2_2_0, "Person", PERSON_1_1_0);
			eModelEvolution.getModels().add(v2_2_0);
		}
		EModel v2_1_5 = createEModel("Library", V2_1_5, EPackageDescriptorType.DYNAMIC, v2_2_0);
		if (v2_1_5 != null) {
			eModelEvolution.getModels().add(v2_1_5);
		}
		EModel v2_1_0 = createEModel("Library", V2_1_0, EPackageDescriptorType.DYNAMIC, v2_1_5);
		if (v2_1_0 != null) {
			eModelEvolution.getModels().add(v2_1_0);
		}
		EModel v2_0_0 = createEModel("Library", V2_0_0, EPackageDescriptorType.DYNAMIC, v2_1_0);
		if (v2_0_0 != null) {
			eModelEvolution.getModels().add(v2_0_0);
		}
		EModel v1_1_0 = createEModel("Library", V1_1_0, EPackageDescriptorType.DYNAMIC, v2_0_0);
		if (v1_1_0 != null) {
			eModelEvolution.getModels().add(v1_1_0);
		}
		EModel v1_0_0 = createEModel("Library", V1_0_0, EPackageDescriptorType.DYNAMIC, v1_1_0);
		if (v1_0_0 != null) {
			eModelEvolution.getModels().add(v1_0_0);
		}
		EModel v0_6_0 = createEModel("Library", V0_6_0, EPackageDescriptorType.DYNAMIC, v1_0_0);
		if (v0_6_0 != null) {
			eModelEvolution.getModels().add(v0_6_0);
		}
		EModel v0_5_0 = createEModel("Library", V0_5_0, EPackageDescriptorType.DYNAMIC, v0_6_0);
		if (v0_5_0 != null) {
			eModelEvolution.getModels().add(v0_5_0);
		}

		int wired = autoWireScannedMigrators(MIGRATOR_PACKAGE);
		logger.debug("Auto-wired {} scanned migrators from {}", wired, MIGRATOR_PACKAGE);
	}

	private void addDependent(EModel eModel, String packageId, VersionIdentifier version)
			throws VersionedEPackageException {
		VersionedEPackageDescriptor descriptor =
				eModelEvolution.findEPackageDescriptor(packageId, version, EPackageDescriptorType.DYNAMIC);
		if (descriptor != null) {
			eModel.getDependentEPackages().add(descriptor);
		} else {
			logger.warn("No DYNAMIC descriptor for {} {}", packageId, version);
		}
	}

	@Override
	public List<SerializationOption> createOptions(EModel eModel) {
		List<SerializationOption> options = super.createOptions(eModel);
		options.add(option(SaveOptionKeyType.OPTION_ENCODING.getName(), "UTF-8"));
		options.add(option(LoadOptionKeyType.OPTION_RECORD_UNKNOWN_FEATURE.getName(), "true"));
		return options;
	}

	private SerializationOption option(String keyName, String value) {
		SerializationOption option = EModelFactory.eINSTANCE.createSerializationOption();
		option.setKey(findOptionKey(keyName));
		option.setValue(value);
		return option;
	}

	@Override
	protected String getFileExtension(VersionedEPackageDescriptor descriptor) {
		return "library";
	}

	static List<String> personIds() {
		return Collections.singletonList("Person");
	}

	/**
	 * Reads a versioned model's metadata straight from the ecore's own nsURI. For
	 * {@code http://www.humanfactor.com/Library/2.1.0} the packageId is the second-to-last segment
	 * ({@code Library}), the version the last ({@code 2.1.0}), and the scheme+host {@code http://…} — so it is
	 * independent of where on disk the ecore sits.
	 */
	static final class NsUriMetadataExtractor
			extends com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.BaseMetadataExtractor {

		@Override
		public VersionIdentifier extractVersion(org.eclipse.emf.common.util.URI ecoreFileURI)
				throws com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException {
			org.eclipse.emf.common.util.URI ns = org.eclipse.emf.common.util.URI.createURI(getNsURI(ecoreFileURI));
			try {
				return new VersionIdentifier(ns.segment(ns.segmentCount() - 1));
			} catch (VersionException e) {
				throw new com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException(e);
			}
		}

		@Override
		public String extractPackageId(org.eclipse.emf.common.util.URI ecoreFileURI)
				throws com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException {
			org.eclipse.emf.common.util.URI ns = org.eclipse.emf.common.util.URI.createURI(getNsURI(ecoreFileURI));
			return ns.segment(ns.segmentCount() - 2);
		}

		@Override
		public String extractNsURISchemeAndHostName(org.eclipse.emf.common.util.URI ecoreFileURI)
				throws com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException {
			org.eclipse.emf.common.util.URI ns = org.eclipse.emf.common.util.URI.createURI(getNsURI(ecoreFileURI));
			return ns.scheme() + "://" + ns.host();
		}
	}
}
