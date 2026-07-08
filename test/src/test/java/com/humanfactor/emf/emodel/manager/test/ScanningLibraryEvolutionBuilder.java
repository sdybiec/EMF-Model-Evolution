package com.humanfactor.emf.emodel.manager.test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.log4j.LogManager;
import org.apache.log4j.Logger;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.LoadOptionKeyType;
import com.humanfactor.emf.emodel.SaveOptionKeyType;
import com.humanfactor.emf.emodel.SerializationOption;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.evolutionbuilder.BaseEvolutionBuilder;
import com.humanfactor.emf.emodel.manager.test.migrator.LibraryMigratorV0_5_0;
import com.humanfactor.emf.emodel.manager.test.migrator.LibraryMigratorV0_6_0;
import com.humanfactor.emf.emodel.manager.test.migrator.LibraryMigratorV1_0_0;
import com.humanfactor.emf.emodel.manager.test.migrator.LibraryMigratorV1_1_0;
import com.humanfactor.emf.emodel.manager.test.migrator.LibraryMigratorV2_0_0;
import com.humanfactor.emf.emodel.manager.test.migrator.LibraryMigratorV2_1_0;
import com.humanfactor.emf.emodel.manager.test.migrator.LibraryMigratorV2_1_5;
import com.humanfactor.emf.emodel.manager.test.migrator.LibraryMigratorV2_2_0;
import com.humanfactor.emf.emodel.manager.test.migrator.LibraryMigratorV2_3_0;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.VersionedEPackageEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.directory.EPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.plugin.PluginEPackageEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.plugin.PluginXMLScanningEPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.emodel.registry.IMigratorRegistry;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

public class ScanningLibraryEvolutionBuilder extends BaseEvolutionBuilder {

	@SuppressWarnings("unused")
	private static Logger logger = LogManager.getLogger(ScanningLibraryEvolutionBuilder.class);

	public static VersionIdentifier VERSION_0_5_0;
	public static VersionIdentifier VERSION_0_6_0;
	public static VersionIdentifier VERSION_1_0_0;
	public static VersionIdentifier VERSION_1_1_0;
	public static VersionIdentifier VERSION_1_1_1;
	public static VersionIdentifier VERSION_2_0_0;
	public static VersionIdentifier VERSION_2_1_0;
	public static VersionIdentifier VERSION_2_1_5;
	public static VersionIdentifier VERSION_2_2_0;
	public static VersionIdentifier VERSION_2_3_0;
	public static VersionIdentifier VERSION_2_4_0;

	public ScanningLibraryEvolutionBuilder() {
		try {
			VERSION_0_5_0 = new VersionIdentifier(0, 5, 0);
			VERSION_0_6_0 = new VersionIdentifier(0, 6, 0);
			VERSION_1_0_0 = new VersionIdentifier(1, 0, 0);
			VERSION_1_1_0 = new VersionIdentifier(1, 1, 0);
			VERSION_1_1_1 = new VersionIdentifier(1, 1, 1);
			VERSION_2_0_0 = new VersionIdentifier(2, 0, 0);
			VERSION_2_1_0 = new VersionIdentifier(2, 1, 0);
			VERSION_2_1_5 = new VersionIdentifier(2, 1, 5);
			VERSION_2_2_0 = new VersionIdentifier(2, 2, 0);
			VERSION_2_3_0 = new VersionIdentifier(2, 3, 0);
			VERSION_2_4_0 = new VersionIdentifier(2, 4, 0);
		} catch (VersionException e) {
			e.printStackTrace();
		}
	}

	EPackageEvolutionBuilderFactory projectScanningFactory = new PluginXMLScanningEPackageEvolutionBuilderFactory() {

		@Override
		public List<VersionedEPackageEvolutionBuilder> createPackageEvolutionBuilders(String packageId)
				throws EPackageEvolutionFactoryException {
			VersionedEPackageEvolutionBuilder ePackageEvolutionBuilder = new PluginEPackageEvolutionBuilder(
					getProjectNames(), getMetadataExtractor(packageId), packageId);
			return Collections.singletonList(ePackageEvolutionBuilder);
		}

		@Override
		protected List<String> getProjectNames() {
			List<String> projectNames = new ArrayList<String>();
			projectNames.add("com.humanfactor.emf.emodel.test.model");
			projectNames.add("com.humanfactor.emf.emodel.test.model.library");
			return projectNames;
		}

		@Override
		protected MetadataExtractor getMetadataExtractor(String packageId) {
			return new URISegmentMetadataExtractor(0, 0, 1, "http");
		}
	};

	@Override
	public EPackageEvolutionBuilderFactory getPackageEvolutionBuilderFactory() {
		return projectScanningFactory;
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

		IMigrator.Registry migratorRegistry = IMigratorRegistry.INSTANCE;

		// Terminal version 2.4.0 (generated, library240). It depends on Person 1.1.0 (the
		// person110 package library240 is generated against).
		EModel eModelV2_4_0 = createEModel("Library", VERSION_2_4_0, EPackageDescriptorType.GENERATED);
		if (eModelV2_4_0 != null) {
			VersionedEPackageDescriptor descriptor = eModelEvolution.findEPackageDescriptor("Person", VERSION_1_1_0,
					EPackageDescriptorType.GENERATED);
			eModelV2_4_0.getDependentEPackages().add(descriptor);
			eModelEvolution.getModels().add(eModelV2_4_0);
		}

		IMigrator migrator;

		// 2.3.0 -> 2.4.0: containment merge (borrowed/returned -> books) + Book.pages retype.
		migrator = new LibraryMigratorV2_3_0();
		migrator.setNextEModel(eModelV2_4_0);
		migratorRegistry.put(migrator.getSourceEModelPackageURI(), migrator);
		EModel eModelV2_3_0 = createEModel("Library", VERSION_2_3_0, EPackageDescriptorType.GENERATED, eModelV2_4_0);
		if (eModelV2_3_0 != null) {
			VersionedEPackageDescriptor descriptor = eModelEvolution.findEPackageDescriptor("Person", VERSION_1_1_1,
					EPackageDescriptorType.GENERATED);
			eModelV2_3_0.getDependentEPackages().add(descriptor);
			eModelEvolution.getModels().add(eModelV2_3_0);
		}

		migrator = new LibraryMigratorV2_2_0();
		migrator.setNextEModel(eModelV2_3_0);
		migratorRegistry.put(migrator.getSourceEModelPackageURI(), migrator);
		EModel eModelV2_2_0 = createEModel("Library", VERSION_2_2_0, EPackageDescriptorType.GENERATED, eModelV2_3_0);

		if (eModelV2_2_0 != null) {
			VersionedEPackageDescriptor descriptor = eModelEvolution.findEPackageDescriptor("Person", VERSION_1_1_0,
					EPackageDescriptorType.GENERATED);
			eModelV2_2_0.getDependentEPackages().add(descriptor);
			eModelEvolution.getModels().add(eModelV2_2_0);
		}

		migrator = new LibraryMigratorV2_1_5();
		migrator.setNextEModel(eModelV2_2_0);
		migratorRegistry.put(migrator.getSourceEModelPackageURI(), migrator);
		EModel eModelV2_1_5 = createEModel("Library", VERSION_2_1_5, EPackageDescriptorType.GENERATED, eModelV2_2_0);
		if (eModelV2_1_5 != null) {
			eModelEvolution.getModels().add(eModelV2_1_5);
		}

		migrator = new LibraryMigratorV2_1_0();
		migrator.setNextEModel(eModelV2_1_5);
		migratorRegistry.put(migrator.getSourceEModelPackageURI(), migrator);
		EModel eModelV2_1_0 = createEModel("Library", VERSION_2_1_0, EPackageDescriptorType.GENERATED, eModelV2_1_5);
		if (eModelV2_1_0 != null) {
			eModelEvolution.getModels().add(eModelV2_1_0);
		}

		migrator = new LibraryMigratorV2_0_0();
		migrator.setNextEModel(eModelV2_1_0);
		migratorRegistry.put(migrator.getSourceEModelPackageURI(), migrator);
		EModel eModelV2_0_0 = createEModel("Library", VERSION_2_0_0, EPackageDescriptorType.GENERATED, eModelV2_1_0);
		if (eModelV2_0_0 != null) {
			eModelEvolution.getModels().add(eModelV2_0_0);
		}

		migrator = new LibraryMigratorV1_1_0();
		migrator.setNextEModel(eModelV2_0_0);
		migratorRegistry.put(migrator.getSourceEModelPackageURI(), migrator);
		EModel eModelV1_1_0 = createEModel("Library", VERSION_1_1_0, EPackageDescriptorType.GENERATED, eModelV2_0_0);
		if (eModelV1_1_0 != null) {
			eModelEvolution.getModels().add(eModelV1_1_0);
		}

		migrator = new LibraryMigratorV1_0_0();
		migrator.setNextEModel(eModelV1_1_0);
		migratorRegistry.put(migrator.getSourceEModelPackageURI(), migrator);
		EModel eModelV1_0_0 = createEModel("Library", VERSION_1_0_0, EPackageDescriptorType.DYNAMIC, eModelV1_1_0);
		if (eModelV1_0_0 != null) {
			eModelEvolution.getModels().add(eModelV1_0_0);
		}

		migrator = new LibraryMigratorV0_6_0();
		migrator.setNextEModel(eModelV1_0_0);
		migratorRegistry.put(migrator.getSourceEModelPackageURI(), migrator);
		EModel eModelV0_6_0 = createEModel("Library", VERSION_0_6_0, EPackageDescriptorType.DYNAMIC, eModelV1_0_0);
		if (eModelV0_6_0 != null) {
			eModelEvolution.getModels().add(eModelV0_6_0);
		}

		migrator = new LibraryMigratorV0_5_0();
		migrator.setNextEModel(eModelV0_6_0);
		migratorRegistry.put(migrator.getSourceEModelPackageURI(), migrator);
		EModel eModelV0_5_0 = createEModel("Library", VERSION_0_5_0, EPackageDescriptorType.DYNAMIC, eModelV0_6_0);
		if (eModelV0_5_0 != null) {
			eModelEvolution.getModels().add(eModelV0_5_0);
		}
	}

	@Override
	public List<SerializationOption> createOptions(EModel eModel) {
		List<SerializationOption> serializationOptions = super.createOptions(eModel);
		serializationOptions.add(createOption(SaveOptionKeyType.OPTION_ENCODING, "UTF-8"));
		serializationOptions.add(createOption(LoadOptionKeyType.OPTION_DEFER_IDREF_RESOLUTION, "true"));
		serializationOptions.add(createOption(LoadOptionKeyType.OPTION_RECORD_UNKNOWN_FEATURE, "true"));
		return serializationOptions;
	}

	public SerializationOption createOption(SaveOptionKeyType keyType, String value) {
		SerializationOption option = EModelFactory.eINSTANCE.createSerializationOption();
		option.setKey(findOptionKey(keyType.getName()));
		option.setValue(value);
		return option;
	}

	public SerializationOption createOption(LoadOptionKeyType keyType, String value) {
		SerializationOption option = EModelFactory.eINSTANCE.createSerializationOption();
		option.setKey(findOptionKey(keyType.getName()));
		option.setValue(value);
		return option;
	}

	@Override
	protected String getFileExtension(VersionedEPackageDescriptor descriptor) {
		return "library";
	}
}
