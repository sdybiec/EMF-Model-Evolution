package com.humanfactor.emf.emodel.example.library.partitioned.runtime;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Path;

import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;

import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.evolutionbuilder.EModelEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.partitioning.ModelPartitioner;
import com.humanfactor.emf.emodel.partitioning.PartitionVerifier;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;

/**
 * The example's bootstrap: registers the four generated ExtLibrary packages, builds the evolution over them, and
 * hands out the out-of-core driver, a verifier that knows what the 1.0.0 → 1.1.0 step copies across partitions,
 * and the partitioner. The evolution is built once per JVM, because the migrator registry it fills is global.
 */
public final class PartitionedLibrary {

	public static final String NS = "http://www.humanfactor.com/ExtLibrary/";
	public static final String V1_0_0 = NS + "1.0.0";
	public static final String V1_1_0 = NS + "1.1.0";
	public static final String V2_0_0 = NS + "2.0.0";
	public static final String V2_1_0 = NS + "2.1.0";

	/** Where the versioned models are on the classpath. */
	private static final String MODELS = "model/www.humanfactor.com/ExtLibrary";

	private static PartitionedLibrary instance;

	private final EModelEvolution evolution;

	private PartitionedLibrary() {
		// Touching each generated package registers it in the global registry, where the evolution's generated
		// descriptors find it.
		EPackage[] packages = {
				com.humanfactor.emf.emodel.example.library.partitioned.model.v1_0_0.extlib.ExtLibraryPackage.eINSTANCE,
				com.humanfactor.emf.emodel.example.library.partitioned.model.v1_1_0.extlib.ExtLibraryPackage.eINSTANCE,
				com.humanfactor.emf.emodel.example.library.partitioned.model.v2_0_0.extlib.ExtLibraryPackage.eINSTANCE,
				com.humanfactor.emf.emodel.example.library.partitioned.model.v2_1_0.extlib.ExtLibraryPackage.eINSTANCE };
		for (EPackage ePackage : packages) {
			// CopierMigrator creates each migrated resource by its version's content type, the nsURI.
			Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap().put(ePackage.getNsURI(),
					new XMIResourceFactoryImpl());
		}
		// This example's own models, not any model/ folder: other jars on the classpath have one too.
		URL model = PartitionedLibrary.class.getClassLoader().getResource(MODELS);
		if (model == null) {
			throw new IllegalStateException(MODELS + "/ is not on the classpath");
		}
		String url = model.toString();
		url = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
		try {
			evolution = new EModelEvolutionBuilderFactory(
					new PartitionedLibraryEvolutionBuilder(url.substring(0, url.length() - MODELS.length())))
					.createEModelEvolution();
		} catch (Exception e) {
			throw new IllegalStateException("Failed to build the ExtLibrary evolution", e);
		}
	}

	public static synchronized PartitionedLibrary get() {
		if (instance == null) {
			instance = new PartitionedLibrary();
		}
		return instance;
	}

	public EModelEvolution getEvolution() {
		return evolution;
	}

	/** An out-of-core driver for the evolution. */
	public PartitionedMigrationDriver driver() {
		return new PartitionedMigrationDriver(evolution);
	}

	/**
	 * The check of a migrated model: links, versions and opposites, and, from 1.1.0, that every loan's
	 * {@code bookTitle} is its book's title, wherever the book is.
	 */
	public PartitionVerifier verifier() {
		return driver().newVerifier().join(new PartitionVerifier.Join("Loan", "item", "bookTitle", "title"));
	}

	/**
	 * Partitions the one-file model in {@code file} under {@code base}, on the references the metamodel marks as
	 * fragmenting: {@code Library.branches}, so each branch library is a partition.
	 */
	public ModelPartitioner.Result partition(Path file, Path base) throws IOException {
		return ModelPartitioner.partition(file, base, driver().newResourceSet());
	}
}
