package com.humanfactor.emf.emodel.partitioning;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.XMLResource;

import com.humanfactor.emf.partitioning.core.DefaultPartitionManager;
import com.humanfactor.emf.partitioning.strategy.PartitioningStrategy;

/**
 * Partitions a model that is one XMI file today into Tessera's directory layout, {@code <base>/partitions/*.xmi},
 * ready for {@link PartitionedMigrationDriver}:
 *
 * <pre>
 * ModelPartitioner.partition(Paths.get("library.xmi"), Paths.get("/data/library"), driver.newResourceSet(),
 *         libraryPackage.getLibrary_Writers());
 * </pre>
 *
 * It loads the file with {@link XMLResource#OPTION_DEFER_IDREF_RESOLUTION}: without it, EMF resolves each reference
 * to an object defined later in the file by scanning the resource, which is quadratic in the model's size. It
 * gives every object without an ID a new UUID, because Tessera names partitions, and the links between them, by
 * ID; objects that already have one keep it. It then partitions the model on the given containment references, or,
 * if none are given, on those the metamodel marks with {@code http://humanfactor.com/emf/partitioning}
 * ({@code fragments=true}).
 * <p>
 * It holds the whole model while it partitions it, so it needs the heap a full-DOM load does, once.
 *
 * @since 1.1.0
 */
public final class ModelPartitioner {

	private ModelPartitioner() {
	}

	/** What {@link #partition} did. */
	public static final class Result {
		/** The root partition's ID. */
		public String rootPartition;
		/** How many partition files it wrote. */
		public int partitions;
		/** How many objects it gave a new ID. */
		public int idsAssigned;

		@Override
		public String toString() {
			return "rootPartition=" + rootPartition + " partitions=" + partitions + " idsAssigned=" + idsAssigned;
		}
	}

	/**
	 * Partitions the model in {@code file} under {@code base}.
	 *
	 * @param file        the model, one XMI file
	 * @param base        the directory to write {@code partitions/} under; created if absent, and must not already
	 *                    hold partitions
	 * @param resourceSet a resource set that can load the model's version, such as
	 *                    {@link PartitionedMigrationDriver#newResourceSet()}; its packages are registered for Tessera
	 *                    too
	 * @param fragmentOn  the containment references each of whose children starts a partition; none to use the
	 *                    metamodel's own marks
	 */
	public static Result partition(Path file, Path base, ResourceSet resourceSet, EReference... fragmentOn)
			throws IOException {
		Map<Object, Object> options = new HashMap<Object, Object>(resourceSet.getLoadOptions());
		options.put(XMLResource.OPTION_DEFER_IDREF_RESOLUTION, Boolean.TRUE);
		Resource resource = resourceSet.createResource(URI.createFileURI(file.toAbsolutePath().toString()));
		if (resource == null) {
			throw new IOException("No resource factory for " + file);
		}
		resource.load(options);
		return partition(resource, base, Arrays.asList(fragmentOn));
	}

	/**
	 * Partitions the model in {@code resource}, already loaded, under {@code base}, giving each object without an ID
	 * a new UUID first.
	 */
	public static Result partition(Resource resource, Path base, Collection<EReference> fragmentOn)
			throws IOException {
		if (resource.getContents().isEmpty()) {
			throw new IOException("The model " + resource.getURI() + " is empty");
		}
		Path partitions = base.resolve(PartitionedMigrationDriver.PARTITIONS);
		if (Files.isDirectory(partitions) && !PartitionedMigrationDriver.listPartitions(base).isEmpty()) {
			throw new IOException(partitions + " already holds partitions");
		}
		Files.createDirectories(base);
		Result result = new Result();
		result.idsAssigned = assignMissingIds(resource);
		DefaultPartitionManager manager = new DefaultPartitionManager(URI.createFileURI(base.toAbsolutePath().toString()));
		ResourceSet partitioned = manager.resourceSet();
		ResourceSet source = resource.getResourceSet();
		if (source != null) {
			partitioned.getPackageRegistry().putAll(source.getPackageRegistry());
		}
		Set<EPackage> rootPackages = new LinkedHashSet<EPackage>();
		for (EObject root : resource.getContents()) {
			EPackage ePackage = root.eClass().getEPackage();
			partitioned.getPackageRegistry().putIfAbsent(ePackage.getNsURI(), ePackage);
			rootPackages.add(ePackage);
		}
		PartitioningStrategy.Builder strategy = PartitioningStrategy.newBuilder();
		if (fragmentOn.isEmpty()) {
			strategy.includeAnnotated(rootPackages.toArray(new EPackage[0]));
		} else {
			for (EReference reference : fragmentOn) {
				if (!reference.isContainment()) {
					throw new IllegalArgumentException(reference.getEContainingClass().getName() + "."
							+ reference.getName() + " is not a containment reference");
				}
				strategy.fragmentOn(reference);
			}
		}
		manager.setStrategy(strategy.build());
		result.rootPartition = manager.partition(resource).id();
		result.partitions = PartitionedMigrationDriver.listPartitions(base).size();
		return result;
	}

	/**
	 * Gives each object in {@code resource} without an ID a new UUID; returns how many. Objects that have an ID keep
	 * it.
	 */
	public static int assignMissingIds(Resource resource) {
		if (!(resource instanceof XMLResource)) {
			throw new IllegalArgumentException("Not an XML resource, so it cannot hold IDs: " + resource.getURI());
		}
		XMLResource xml = (XMLResource) resource;
		int assigned = 0;
		for (Iterator<EObject> it = EcoreUtil.getAllProperContents(resource, false); it.hasNext();) {
			EObject object = it.next();
			if (!object.eIsProxy() && xml.getID(object) == null) {
				xml.setID(object, EcoreUtil.generateUUID());
				assigned++;
			}
		}
		return assigned;
	}
}
