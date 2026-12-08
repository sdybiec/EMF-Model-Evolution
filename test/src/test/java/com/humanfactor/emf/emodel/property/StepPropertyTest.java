package com.humanfactor.emf.emodel.property;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceImpl;
import org.junit.Test;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.outofcore.ExtLibraryEvolution;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.emodel.upgrade.copier.ValueCarryPolicy;

/**
 * Property tests of single migration steps: every step of a lineage, run on many random instances of its source
 * version ({@link RandomInstances}), must
 * <ul>
 * <li>not fail;</li>
 * <li>carry every value across, or declare the loss: the upgrader runs with {@link ValueCarryPolicy#STRICT};</li>
 * <li>keep every object's ID;</li>
 * <li>and give the same result each time it runs on the same input.</li>
 * </ul>
 * Each failure names its step and seed; {@code -Dproperty.seed=N} runs that seed alone. {@code -Dproperty.runs=N}
 * sets how many instances each step gets (default 25).
 */
public class StepPropertyTest {

	private static final int RUNS = Integer.getInteger("property.runs", 25);
	private static final Long ONE_SEED = Long.getLong("property.seed");
	private static final int SIZE = 40;

	@Test
	public void everyExtLibraryStepHoldsItsPropertiesOnRandomInstances() throws Exception {
		ExtLibraryEvolution extLibrary = ExtLibraryEvolution.get();
		check(extLibrary.getEvolution(), extLibrary::newResourceSet, "Library");
	}

	@Test
	public void everyLibraryCorpusStepHoldsItsPropertiesOnRandomInstances() throws Exception {
		org.eclipse.emf.ecore.resource.ResourceSet registries = new org.eclipse.emf.ecore.resource.impl.ResourceSetImpl();
		com.humanfactor.emf.util.projectmap.standalone.EModelRegistrySetup.initialize(registries);
		EModelEvolution evolution = com.humanfactor.emf.emodel.manager.test.util.TestModelUtil
				.createLibraryEModelEvolution();
		// As LibraryBatchUpgradeConfigurer does: each version's packages by descriptor, and its resource factory by
		// content type, globally too, as the steps' own resource sets fall back to the global registry.
		for (EModel model : evolution.getModels()) {
			for (com.humanfactor.emf.emodel.VersionedEPackageDescriptor descriptor : model.getDependentEPackages()) {
				registries.getPackageRegistry().put(descriptor.getNsURI(), descriptor);
			}
			com.humanfactor.emf.emodel.ResourceDescriptor resourceDescriptor = model.getResourceDescriptor();
			registries.getResourceFactoryRegistry().getContentTypeToFactoryMap()
					.put(resourceDescriptor.getContentType(), resourceDescriptor.getFactoryDescriptor());
			Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap()
					.put(resourceDescriptor.getContentType(), resourceDescriptor.getFactoryDescriptor());
		}
		check(evolution, () -> {
			ResourceSet resourceSet = new org.eclipse.emf.ecore.resource.impl.ResourceSetImpl();
			resourceSet.getPackageRegistry().putAll(registries.getPackageRegistry());
			resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap().put(
					Resource.Factory.Registry.DEFAULT_EXTENSION,
					new org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl());
			return resourceSet;
		}, "Library");
	}

	/** Runs every step of {@code evolution} on random instances rooted in {@code rootClass}, and reports failures. */
	static void check(EModelEvolution evolution, Supplier<ResourceSet> resourceSets, String rootClass)
			throws Exception {
		List<String> failures = new ArrayList<String>();
		int steps = 0;
		for (EModel source : evolution.getModels()) {
			if (source.getMigrator() == null || source.getMigrator().getNextEModel() == null) {
				continue;
			}
			EModel target = source.getMigrator().getNextEModel();
			EPackage sourcePackage = resourceSets.get().getPackageRegistry()
					.getEPackage(source.getRootEPackage().getNsURI());
			EClass root = (EClass) sourcePackage.getEClassifier(rootClass);
			if (root == null) {
				continue;
			}
			steps++;
			String step = source.getVersionId() + " -> " + target.getVersionId();
			for (long seed : seeds()) {
				String failure = checkOne(evolution, resourceSets, root, source, target, seed);
				if (failure != null) {
					failures.add(step + ", seed " + seed + ": " + failure);
					break; // one seed per step is enough to report
				}
			}
		}
		assertTrue("no step was checked", steps > 0);
		if (!failures.isEmpty()) {
			fail(failures.size() + " step(s) failed a property:\n  " + String.join("\n  ", failures));
		}
	}

	private static List<Long> seeds() {
		if (ONE_SEED != null) {
			return Collections.singletonList(ONE_SEED);
		}
		List<Long> seeds = new ArrayList<Long>();
		for (long i = 1; i <= RUNS; i++) {
			seeds.add(i * 7919);
		}
		return seeds;
	}

	/** One step on one random instance; the failure, or {@code null}. */
	private static String checkOne(EModelEvolution evolution, Supplier<ResourceSet> resourceSets, EClass root,
			EModel source, EModel target, long seed) throws IOException {
		byte[] instance = instance(root, seed);
		Resource sourceResource = load(resourceSets.get(), instance);
		Set<String> idsBefore = ids(sourceResource);
		java.util.Map<String, String> classById = classesById(sourceResource);
		List<String> first;
		List<String> second;
		Set<String> idsAfter;
		Set<String> classesWithNewIds;
		try {
			EObject migrated = upgrade(evolution, resourceSets.get(), instance, source, target);
			first = dump(migrated, idsBefore);
			idsAfter = ids(migrated.eResource());
			classesWithNewIds = classesWithIdsNotIn(migrated, idsBefore);
			second = dump(upgrade(evolution, resourceSets.get(), instance, source, target), idsBefore);
		} catch (Exception | LinkageError e) {
			return e + where(e);
		}
		// An ID missing from the output is lost if an object of that class there has an ID the source did not have,
		// or none: the object was copied without its ID. One the step merged away or dropped, the value check
		// reports, through the containment that held it.
		for (String id : idsBefore) {
			if (!idsAfter.contains(id) && classesWithNewIds.contains(classById.get(id))) {
				return "the " + classById.get(id) + " " + id + " lost its ID";
			}
		}
		if (!first.equals(second)) {
			List<String> onlyFirst = new ArrayList<String>(first);
			onlyFirst.removeAll(second);
			List<String> onlySecond = new ArrayList<String>(second);
			onlySecond.removeAll(first);
			return "two runs on the same input differ: " + (onlyFirst.isEmpty() ? "" : onlyFirst.get(0)) + " / "
					+ (onlySecond.isEmpty() ? "" : onlySecond.get(0));
		}
		return null;
	}

	/**
	 * A canonical description of the model under {@code root}: a line per object, its values, and each reference by
	 * the name of its target. An object is named by its ID if the source had it, and otherwise, being one the step
	 * created, whose ID may be new each run, by its place in the containment tree.
	 */
	private static List<String> dump(EObject root, Set<String> sourceIds) {
		List<String> lines = new ArrayList<String>();
		for (java.util.Iterator<EObject> it = EcoreUtil.getAllProperContents(Collections.singleton(root), false); it
				.hasNext();) {
			EObject object = it.next();
			StringBuilder line = new StringBuilder(name(object, sourceIds)).append(' ').append(object.eClass().getName());
			for (org.eclipse.emf.ecore.EStructuralFeature feature : object.eClass().getEAllStructuralFeatures()) {
				if (!object.eIsSet(feature) || feature.isTransient() || feature.isDerived()) {
					continue;
				}
				Object value = object.eGet(feature, false);
				line.append(' ').append(feature.getName()).append('=');
				if (org.eclipse.emf.ecore.util.FeatureMapUtil.isFeatureMap(feature)) {
					List<String> entries = new ArrayList<String>();
					for (org.eclipse.emf.ecore.util.FeatureMap.Entry entry : (org.eclipse.emf.ecore.util.FeatureMap) value) {
						Object entryValue = entry.getValue();
						entries.add(entry.getEStructuralFeature().getName() + ":" + (entryValue instanceof EObject
								? name((EObject) entryValue, sourceIds) : String.valueOf(entryValue)));
					}
					line.append(entries);
				} else if (feature instanceof org.eclipse.emf.ecore.EAttribute) {
					line.append(value);
				} else if (feature.isMany()) {
					List<String> names = new ArrayList<String>();
					for (Object each : (List<?>) value) {
						names.add(name((EObject) each, sourceIds));
					}
					line.append(names);
				} else {
					line.append(name((EObject) value, sourceIds));
				}
			}
			lines.add(line.toString());
		}
		Collections.sort(lines);
		return lines;
	}

	private static String name(EObject object, Set<String> sourceIds) {
		if (object.eIsProxy()) {
			return String.valueOf(((org.eclipse.emf.ecore.InternalEObject) object).eProxyURI());
		}
		String id = object.eResource() instanceof XMLResource ? ((XMLResource) object.eResource()).getID(object) : null;
		if (id != null && sourceIds.contains(id)) {
			return id;
		}
		StringBuilder path = new StringBuilder();
		for (EObject each = object; each.eContainer() != null; each = each.eContainer()) {
			org.eclipse.emf.ecore.EReference containment = each.eContainmentFeature();
			Object siblings = each.eContainer().eGet(containment, false);
			path.insert(0, "/" + containment.getName()
					+ (siblings instanceof List ? "." + ((List<?>) siblings).indexOf(each) : ""));
		}
		return "new:" + path;
	}

	/** Where {@code e} was thrown, deepest cause first: the first frames outside the JDK and EMF. */
	private static String where(Throwable e) {
		Throwable root = e;
		while (root.getCause() != null && root.getCause() != root) {
			root = root.getCause();
		}
		StringBuilder at = new StringBuilder();
		int shown = 0;
		for (StackTraceElement frame : root.getStackTrace()) {
			if (frame.getClassName().startsWith("com.humanfactor") && shown++ < 3) {
				at.append("\n      at ").append(frame);
			}
		}
		return at.toString();
	}

	private static EObject upgrade(EModelEvolution evolution, ResourceSet resourceSet, byte[] instance,
			EModel source, EModel target) throws Exception {
		Resource resource = load(resourceSet, instance);
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(evolution);
		upgrader.setValueCarryPolicy(ValueCarryPolicy.STRICT);
		return upgrader.upgrade(resource.getContents().get(0), source, target, new BasicMonitor());
	}

	/** A random instance of {@code root}'s version, as XMI with an ID on every object. */
	private static byte[] instance(EClass root, long seed) throws IOException {
		EObject model = new RandomInstances(new Random(seed), SIZE).generate(root);
		XMIResourceImpl resource = new XMIResourceImpl(URI.createURI("random.xmi")) {
			@Override
			protected boolean useUUIDs() {
				return true;
			}
		};
		resource.getContents().add(model);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		resource.save(bytes, Collections.singletonMap(XMLResource.OPTION_ENCODING, "UTF-8"));
		return bytes.toByteArray();
	}

	private static Resource load(ResourceSet resourceSet, byte[] instance) throws IOException {
		Resource resource = resourceSet.createResource(URI.createURI("random.xmi"));
		resource.load(new ByteArrayInputStream(instance), resourceSet.getLoadOptions());
		return resource;
	}

	private static java.util.Map<String, String> classesById(Resource resource) {
		java.util.Map<String, String> classes = new java.util.HashMap<String, String>();
		for (java.util.Iterator<EObject> it = EcoreUtil.getAllProperContents(resource, false); it.hasNext();) {
			EObject object = it.next();
			String id = ((XMLResource) resource).getID(object);
			if (id != null) {
				classes.put(id, object.eClass().getName());
			}
		}
		return classes;
	}

	/** The classes of the objects under {@code root} that have no ID, or one not in {@code sourceIds}. */
	private static Set<String> classesWithIdsNotIn(EObject root, Set<String> sourceIds) {
		Set<String> classes = new TreeSet<String>();
		for (java.util.Iterator<EObject> it = EcoreUtil.getAllProperContents(Collections.singleton(root), false); it
				.hasNext();) {
			EObject object = it.next();
			String id = object.eResource() instanceof XMLResource ? ((XMLResource) object.eResource()).getID(object)
					: null;
			if (id == null || !sourceIds.contains(id)) {
				classes.add(object.eClass().getName());
			}
		}
		return classes;
	}

	private static Set<String> ids(Resource resource) {
		Set<String> ids = new TreeSet<String>();
		if (resource instanceof XMLResource) {
			for (java.util.Iterator<EObject> it = EcoreUtil.getAllProperContents(resource, false); it.hasNext();) {
				String id = ((XMLResource) resource).getID(it.next());
				if (id != null) {
					ids.add(id);
				}
			}
		}
		return ids;
	}
}
