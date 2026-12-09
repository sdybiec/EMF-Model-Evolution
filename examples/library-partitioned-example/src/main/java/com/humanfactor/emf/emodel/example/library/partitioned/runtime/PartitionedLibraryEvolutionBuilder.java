package com.humanfactor.emf.emodel.example.library.partitioned.runtime;

import java.util.List;

import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.SaveOptionKeyType;
import com.humanfactor.emf.emodel.SerializationOption;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.evolutionbuilder.BaseEvolutionBuilder;
import com.humanfactor.emf.emodel.evolutionbuilder.ModelDirectoryEPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.directory.EPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.BaseMetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * The ExtLibrary lineage, 1.0.0 → 1.1.0 → 2.0.0 → 2.1.0, every version <b>generated</b>: each version's
 * {@code extlibrary.genmodel} under {@code model/www.humanfactor.com/ExtLibrary/<version>/} names its generated
 * package, which ModelForge generated at build time. The migrators are found by scanning
 * {@code …partitioned.migrator}.
 */
public class PartitionedLibraryEvolutionBuilder extends BaseEvolutionBuilder {

	static final String PACKAGE_ID = "ExtLibrary";
	static final String MIGRATOR_PACKAGE = "com.humanfactor.emf.emodel.example.library.partitioned.migrator";

	private final String modelBaseUrl;

	/** @param modelBaseUrl a URL ending in {@code /} whose {@code model/} subtree holds the versioned models */
	public PartitionedLibraryEvolutionBuilder(String modelBaseUrl) {
		this.modelBaseUrl = modelBaseUrl.endsWith("/") ? modelBaseUrl : modelBaseUrl + "/";
	}

	private final EPackageEvolutionBuilderFactory factory = new ModelDirectoryEPackageEvolutionBuilderFactory() {
		@Override
		protected String[] getEcoreFileNames(String packageId) {
			return new String[] { "extlibrary.ecore" };
		}

		@Override
		protected String[] getGenModelFileNames(String packageId) {
			return new String[] { "extlibrary.genmodel" };
		}

		@Override
		protected MetadataExtractor getMetadataExtractor() {
			return new DirectoryMetadataExtractor();
		}

		@Override
		protected String getModelPluginSymbolicName() {
			return "com.humanfactor.emf.emodel.example.library.partitioned";
		}

		@Override
		protected String getPluginBaseURL() {
			return modelBaseUrl;
		}
	};

	@Override
	public EPackageEvolutionBuilderFactory getPackageEvolutionBuilderFactory() {
		return factory;
	}

	@Override
	protected String[] getPackageIds() {
		return new String[] { PACKAGE_ID };
	}

	@Override
	public String getNSURIRegExPattern() {
		return "http://www.humanfactor.com/ExtLibrary/\\d+\\.\\d+\\.\\d+$";
	}

	@Override
	public void buildEModels() throws VersionedEPackageException {
		try {
			EModel v2_1_0 = createEModel(PACKAGE_ID, new VersionIdentifier(2, 1, 0), EPackageDescriptorType.GENERATED);
			eModelEvolution.getModels().add(v2_1_0);
			EModel v2_0_0 = createEModel(PACKAGE_ID, new VersionIdentifier(2, 0, 0), EPackageDescriptorType.GENERATED,
					v2_1_0);
			eModelEvolution.getModels().add(v2_0_0);
			EModel v1_1_0 = createEModel(PACKAGE_ID, new VersionIdentifier(1, 1, 0), EPackageDescriptorType.GENERATED,
					v2_0_0);
			eModelEvolution.getModels().add(v1_1_0);
			EModel v1_0_0 = createEModel(PACKAGE_ID, new VersionIdentifier(1, 0, 0), EPackageDescriptorType.GENERATED,
					v1_1_0);
			eModelEvolution.getModels().add(v1_0_0);
		} catch (VersionException e) {
			throw new IllegalStateException(e);
		}
		autoWireScannedMigrators(MIGRATOR_PACKAGE);
	}

	@Override
	public List<SerializationOption> createOptions(EModel eModel) {
		List<SerializationOption> options = super.createOptions(eModel);
		SerializationOption encoding = EModelFactory.eINSTANCE.createSerializationOption();
		encoding.setKey(findOptionKey(SaveOptionKeyType.OPTION_ENCODING.getName()));
		encoding.setValue("UTF-8");
		options.add(encoding);
		return options;
	}

	@Override
	protected String getFileExtension(VersionedEPackageDescriptor descriptor) {
		return "xmi";
	}

	/**
	 * Version, package ID and host from the model file's directory, {@code <host>/<packageId>/<version>/}: the same
	 * for a {@code .ecore} and a {@code .genmodel}, which has no nsURI of its own to read.
	 */
	static final class DirectoryMetadataExtractor extends BaseMetadataExtractor {

		@Override
		public VersionIdentifier extractVersion(URI file) throws EPackageEvolutionFactoryException {
			try {
				return new VersionIdentifier(file.segment(file.segmentCount() - 2));
			} catch (VersionException e) {
				throw new EPackageEvolutionFactoryException(e);
			}
		}

		@Override
		public String extractPackageId(URI file) {
			return file.segment(file.segmentCount() - 3);
		}

		@Override
		public String extractNsURISchemeAndHostName(URI file) {
			return "http://" + file.segment(file.segmentCount() - 4);
		}
	}
}
