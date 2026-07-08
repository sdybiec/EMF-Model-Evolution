package ${package}.builder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.evolutionbuilder.BaseEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.VersionedEPackageEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.directory.EPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.plugin.PluginEPackageEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.plugin.PluginXMLScanningEPackageEvolutionBuilderFactory;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Builds the {@code EModelEvolution} for the ${modelName} model — the lineage of
 * versions and the migrators that connect them. This starter wires the single initial
 * version ${initialVersion}; grow the chain as you add versions.
 *
 * <p>To add version {@code X.Y.Z} (successor of {@code P.Q.R}):
 * <ol>
 *   <li>Scaffold the model files:
 *       {@code mvn com.humanfactor.emf:emodel-maven-plugin:add-version
 *       -Demf.modelName=${modelName} -Demf.version=X.Y.Z}</li>
 *   <li>Scaffold the copier + migrator for the P.Q.R -> X.Y.Z step:
 *       {@code mvn com.humanfactor.emf:emodel-maven-plugin:new-migrator
 *       -Demf.modelName=${modelName} -Demf.sourceVersion=P.Q.R -Demf.targetVersion=X.Y.Z
 *       -Demf.basePackage=${package}}</li>
 *   <li>In {@link #buildEModels()} below, create the new EModel node. You do <b>not</b> wire
 *       the migrator: {@code autoWireScannedMigrators} discovers it by scanning the migrator
 *       package, so it joins the chain simply by existing.</li>
 * </ol>
 * The framework's {@code ScanningLibraryEvolutionBuilder} in the EModel test corpus is
 * the fully-worked multi-version reference for this class.
 */
public class ${modelName}EvolutionBuilder extends BaseEvolutionBuilder {

	private static final String MODEL_NAME = "${modelName}";
	private static final String NS_URI_BASE = "${nsUriBase}";

	/** The file extension of ${modelName} instances (e.g. {@code foo.${modelFileBaseName}}). */
	private static final String MODEL_FILE_EXTENSION = "${modelFileBaseName}";

	public VersionIdentifier initialVersion;

	public ${modelName}EvolutionBuilder() {
		try {
			initialVersion = new VersionIdentifier("${initialVersion}");
		} catch (VersionException e) {
			throw new IllegalStateException("Bad initial version literal", e);
		}
	}

	/**
	 * Discovers each version's Ecore by scanning the projects named below. Point
	 * {@code getProjectNames()} at wherever your model resources ship at runtime (this
	 * project's own artifact, by default). The corpus scans its OSGi bundle names.
	 */
	private final EPackageEvolutionBuilderFactory scanningFactory = new PluginXMLScanningEPackageEvolutionBuilderFactory() {

		@Override
		public List<VersionedEPackageEvolutionBuilder> createPackageEvolutionBuilders(String packageId)
				throws EPackageEvolutionFactoryException {
			VersionedEPackageEvolutionBuilder builder = new PluginEPackageEvolutionBuilder(getProjectNames(),
					getMetadataExtractor(packageId), packageId);
			return Collections.singletonList(builder);
		}

		@Override
		protected List<String> getProjectNames() {
			List<String> projectNames = new ArrayList<String>();
			projectNames.add("${artifactId}");
			return projectNames;
		}

		@Override
		protected MetadataExtractor getMetadataExtractor(String packageId) {
			return new URISegmentMetadataExtractor(0, 0, 1, "http");
		}
	};

	@Override
	public EPackageEvolutionBuilderFactory getPackageEvolutionBuilderFactory() {
		return scanningFactory;
	}

	@Override
	protected String[] getPackageIds() {
		return new String[] { MODEL_NAME };
	}

	@Override
	public String getNSURIRegExPattern() {
		return NS_URI_BASE + "/" + MODEL_NAME + "/\\d+\\.\\d+\\.\\d+$";
	}

	@Override
	public void buildEModels() throws VersionedEPackageException {
		// The initial version has no predecessor, so it needs no migrator.
		EModel initialModel = createEModel(MODEL_NAME, initialVersion, EPackageDescriptorType.DYNAMIC);
		if (initialModel != null) {
			eModelEvolution.getModels().add(initialModel);
		}

		// As you add versions, create each new EModel node here, newest first, e.g.:
		//
		//   EModel newerModel = createEModel(MODEL_NAME, VERSION_X_Y_Z, EPackageDescriptorType.GENERATED);
		//   if (newerModel != null) { eModelEvolution.getModels().add(newerModel); }
		//   EModel olderModel = createEModel(MODEL_NAME, VERSION_P_Q_R, EPackageDescriptorType.GENERATED, newerModel);
		//   if (olderModel != null) { eModelEvolution.getModels().add(olderModel); }
		//
		// (Use EPackageDescriptorType.GENERATED once a version has generated Java classes.)

		// Discover the migrator chain by scanning the migrator package: every CopierMigrator
		// new-migrator generates is registered and linked to its target EModel by its own
		// source/target nsURIs — so you never hand-wire migrators or drift from plugin.xml.
		autoWireScannedMigrators("${package}.migrator");
	}

	@Override
	protected String getFileExtension(VersionedEPackageDescriptor descriptor) {
		return MODEL_FILE_EXTENSION;
	}
}
