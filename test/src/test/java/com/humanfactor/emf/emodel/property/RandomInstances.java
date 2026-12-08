package com.humanfactor.emf.emodel.property;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EClassifier;
import org.eclipse.emf.ecore.EDataType;
import org.eclipse.emf.ecore.EEnum;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.util.EcoreUtil;

/**
 * Random, valid instances of any metamodel, for property tests of migration steps: a containment tree under a root
 * of a given class, attributes filled with random values of their types, and cross-references to random objects of
 * the right class. The same seed gives the same instance. Within each feature's bounds; a derived, transient or
 * unchangeable feature is left alone, and so is an attribute of a data type it cannot make a value of.
 */
public final class RandomInstances {

	private static final String[] WORDS = { "alpha", "beta", "gamma", "delta", "Moby Dick", "Ishmael", "Ahab",
			"Queequeg", "whale", "sea", "Pequod", "Nantucket", "harpoon", "", "O'Brien", "Zoë", "a & b", "<tag>" };

	private final Random random;
	private final int maxObjects;
	private final List<EClass> concrete = new ArrayList<EClass>();
	private final List<EObject> objects = new ArrayList<EObject>();

	/**
	 * @param random     the source of randomness; seed it to make an instance reproducible
	 * @param maxObjects about how many objects an instance holds at most
	 */
	public RandomInstances(Random random, int maxObjects) {
		this.random = random;
		this.maxObjects = maxObjects;
	}

	/** A random instance under a new object of {@code rootClass}. */
	public EObject generate(EClass rootClass) {
		concrete.clear();
		objects.clear();
		collectConcrete(rootPackage(rootClass.getEPackage()), new LinkedHashSet<EPackage>());
		EObject root = EcoreUtil.create(rootClass);
		objects.add(root);
		Deque<EObject> todo = new ArrayDeque<EObject>();
		todo.add(root);
		while (!todo.isEmpty()) {
			EObject object = todo.poll();
			for (EReference containment : object.eClass().getEAllContainments()) {
				if (!settable(containment)) {
					continue;
				}
				List<EClass> kinds = kindsOf(containment.getEReferenceType());
				if (kinds.isEmpty()) {
					continue;
				}
				int count = count(containment, objects.size() < maxObjects ? 3 : 0);
				for (int i = 0; i < count; i++) {
					EObject child = EcoreUtil.create(kinds.get(random.nextInt(kinds.size())));
					add(object, containment, child);
					objects.add(child);
					todo.add(child);
				}
			}
		}
		for (EObject object : new ArrayList<EObject>(objects)) {
			for (EAttribute attribute : object.eClass().getEAllAttributes()) {
				if (settable(attribute) && !attribute.isID() && random.nextInt(10) < 7) {
					fill(object, attribute);
				}
			}
		}
		for (EObject object : new ArrayList<EObject>(objects)) {
			for (EReference reference : object.eClass().getEAllReferences()) {
				if (!reference.isContainment() && !reference.isContainer() && settable(reference)
						&& (reference.getEOpposite() == null || !reference.getEOpposite().isContainment())
						&& random.nextInt(10) < 6) {
					link(object, reference);
				}
			}
		}
		return root;
	}

	/** How many objects the last instance holds. */
	public int size() {
		return objects.size();
	}

	private static boolean settable(EStructuralFeature feature) {
		return feature.isChangeable() && !feature.isDerived() && !feature.isTransient() && !feature.isVolatile()
				&& feature.getUpperBound() != 0;
	}

	/** How many values a feature gets: its lower bound at least, its upper at most, up to {@code most} more. */
	private int count(EStructuralFeature feature, int most) {
		int lower = Math.max(0, feature.getLowerBound());
		if (!feature.isMany()) {
			return lower > 0 || random.nextBoolean() ? 1 : 0;
		}
		int upper = feature.getUpperBound() < 0 ? lower + most : Math.min(feature.getUpperBound(), lower + most);
		return lower + (upper > lower ? random.nextInt(upper - lower + 1) : 0);
	}

	@SuppressWarnings("unchecked")
	private static void add(EObject object, EStructuralFeature feature, Object value) {
		if (feature.isMany()) {
			((List<Object>) object.eGet(feature)).add(value);
		} else {
			object.eSet(feature, value);
		}
	}

	private void fill(EObject object, EAttribute attribute) {
		int count = attribute.isMany() ? count(attribute, 3) : 1;
		for (int i = 0; i < count; i++) {
			Object value = valueOf(attribute.getEAttributeType());
			if (value == null) {
				return;
			}
			if (attribute.isMany() && attribute.isUnique() && ((List<?>) object.eGet(attribute)).contains(value)) {
				continue;
			}
			add(object, attribute, value);
		}
	}

	@SuppressWarnings("unchecked")
	private void link(EObject object, EReference reference) {
		List<EObject> candidates = new ArrayList<EObject>();
		for (EObject each : objects) {
			if (reference.getEReferenceType().isSuperTypeOf(each.eClass())) {
				candidates.add(each);
			}
		}
		if (candidates.isEmpty()) {
			return;
		}
		Collections.shuffle(candidates, random);
		if (!reference.isMany()) {
			object.eSet(reference, candidates.get(0));
			return;
		}
		List<EObject> values = (List<EObject>) object.eGet(reference);
		int count = Math.min(candidates.size(), count(reference, 3));
		for (int i = 0; i < count; i++) {
			if (!values.contains(candidates.get(i))) {
				values.add(candidates.get(i));
			}
		}
	}

	/** A random value of {@code type}, or {@code null} if it is a type this cannot make. */
	private Object valueOf(EDataType type) {
		if (type instanceof EEnum) {
			EEnum eEnum = (EEnum) type;
			return eEnum.getELiterals().isEmpty() ? null
					: eEnum.getELiterals().get(random.nextInt(eEnum.getELiterals().size())).getInstance();
		}
		Class<?> c = type.getInstanceClass();
		if (c == null) {
			return null;
		}
		if (c == String.class) {
			return WORDS[random.nextInt(WORDS.length)] + (random.nextBoolean() ? "" : " " + random.nextInt(1000));
		}
		if (c == int.class || c == Integer.class) {
			return random.nextInt(2001) - 1000;
		}
		if (c == long.class || c == Long.class) {
			return 1_600_000_000_000L + (long) random.nextInt(1_000_000_000) * 100L;
		}
		if (c == boolean.class || c == Boolean.class) {
			return random.nextBoolean();
		}
		if (c == double.class || c == Double.class) {
			return Math.round(random.nextDouble() * 100_000) / 100.0;
		}
		if (c == float.class || c == Float.class) {
			return (float) (Math.round(random.nextDouble() * 10_000) / 100.0);
		}
		if (c == short.class || c == Short.class) {
			return (short) random.nextInt(1000);
		}
		if (c == byte.class || c == Byte.class) {
			return (byte) random.nextInt(100);
		}
		if (c == char.class || c == Character.class) {
			return (char) ('a' + random.nextInt(26));
		}
		if (c == Date.class) {
			return new Date(1_600_000_000_000L + (long) random.nextInt(1_000_000_000) * 100L);
		}
		if (c == BigDecimal.class) {
			return BigDecimal.valueOf(random.nextInt(100_000), 2);
		}
		if (c == BigInteger.class) {
			return BigInteger.valueOf(random.nextInt(100_000));
		}
		return null;
	}

	/** The concrete classes, in the root's package tree, of which {@code type} is a supertype. */
	private List<EClass> kindsOf(EClass type) {
		List<EClass> kinds = new ArrayList<EClass>();
		for (EClass each : concrete) {
			if (type.isSuperTypeOf(each)) {
				kinds.add(each);
			}
		}
		return kinds;
	}

	private static EPackage rootPackage(EPackage ePackage) {
		EPackage root = ePackage;
		while (root.getESuperPackage() != null) {
			root = root.getESuperPackage();
		}
		return root;
	}

	private void collectConcrete(EPackage ePackage, Set<EPackage> seen) {
		if (!seen.add(ePackage)) {
			return;
		}
		for (EClassifier classifier : ePackage.getEClassifiers()) {
			if (classifier instanceof EClass && !((EClass) classifier).isAbstract()
					&& !((EClass) classifier).isInterface()) {
				concrete.add((EClass) classifier);
			}
		}
		for (EPackage sub : ePackage.getESubpackages()) {
			collectConcrete(sub, seen);
		}
	}
}
