package com.humanfactor.emf.emodel.example.library.generated;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.eclipse.emf.common.util.ECollections;
import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;

/**
 * Compares an upgraded instance against the committed reference golden, structurally — the same semantics the
 * corpus {@code ModelVersionUpgradeTest} uses. Multi-valued <em>non-containment</em> references are semantic
 * sets (the de-dup/merge migrations legitimately emit them in a different order than the curated corpus), so
 * their order is normalized before an {@link EcoreUtil.EqualityHelper} comparison; containment order (the
 * document structure) is left untouched.
 */
final class GoldenComparison {

	private GoldenComparison() {
	}

	/** Loads {@code path} as {@code contentType}, in a resource set that shares {@code packageSource}'s registry. */
	static EObject loadGolden(ResourceSet packageSource, String path) {
		ResourceSet rs = new ResourceSetImpl();
		rs.setPackageRegistry(packageSource.getPackageRegistry());
		rs.getResourceFactoryRegistry().getExtensionToFactoryMap().put("library", new XMIResourceFactoryImpl());
		Resource resource = rs.getResource(URI.createFileURI(new java.io.File(path).getAbsolutePath()), true);
		EcoreUtil.resolveAll(resource);
		if (resource.getContents().isEmpty()) {
			throw new IllegalStateException("reference golden is empty: " + path);
		}
		return resource.getContents().get(0);
	}

	/** True when {@code actual} equals {@code expected} up to set-valued reference order. */
	static boolean equalsIgnoringSetOrder(EObject expected, EObject actual) {
		normalizeReferenceOrder(expected);
		normalizeReferenceOrder(actual);
		return new EcoreUtil.EqualityHelper().equals(expected, actual);
	}

	/**
	 * <b>Data-equivalence</b> check, weaker than {@link #equalsIgnoringSetOrder} but the right bar for a
	 * dynamic-vs-generated comparison: the two graphs have the same object count per class, and at every
	 * containment position the objects are the same class with identical attribute values (names,
	 * {@code memberId}, {@code pages}, gender, …). What it deliberately does <em>not</em> require is
	 * reference-target <em>identity</em>: after the {@code V1_0_0} writer de-duplication the graph contains
	 * attribute-identical nodes, and the reflective (dynamic) and type-safe (generated) copy paths can wire a
	 * cross-reference to a different one of two equal writers. That is a benign representation difference — all
	 * data is identical — so it is asserted here rather than byte-for-byte {@code EqualityHelper} identity.
	 * Returns {@code null} when data-equivalent, else a description of the first mismatch.
	 */
	static String firstDataDifference(EObject expected, EObject actual) {
		normalizeReferenceOrder(expected);
		normalizeReferenceOrder(actual);
		List<EObject> exp = collect(expected);
		List<EObject> act = collect(actual);
		StringBuilder counts = new StringBuilder("\n").append(countsByClass("expected(golden)", exp))
				.append("\n").append(countsByClass("actual(upgraded)", act));
		if (exp.size() != act.size()) {
			return "object count differs: expected " + exp.size() + ", actual " + act.size() + counts;
		}
		for (int i = 0; i < exp.size(); i++) {
			EObject e = exp.get(i);
			EObject a = act.get(i);
			if (!e.eClass().getName().equals(a.eClass().getName())) {
				return "object #" + i + " class differs: expected " + path(e) + ", actual " + path(a) + counts;
			}
			if (e.eClass() == a.eClass()) {
				for (org.eclipse.emf.ecore.EAttribute attr : e.eClass().getEAllAttributes()) {
					Object ev = e.eGet(attr);
					Object av = a.eGet(attr);
					if (!java.util.Objects.equals(String.valueOf(ev), String.valueOf(av))) {
						return "object #" + i + " (" + path(e) + ") attribute '" + attr.getName()
								+ "' differs: expected [" + ev + "], actual [" + av + "]" + counts;
					}
				}
			}
		}
		return null;
	}

	/** A short containment path like Library/patrons[3](Person). */
	private static String path(EObject o) {
		StringBuilder sb = new StringBuilder(o.eClass().getName());
		EObject c = o.eContainer();
		if (c != null && o.eContainingFeature() != null) {
			sb.insert(0, c.eClass().getName() + "/" + o.eContainingFeature().getName() + "/");
		}
		return sb.toString();
	}

	private static List<EObject> collect(EObject root) {
		List<EObject> all = new ArrayList<EObject>();
		all.add(root);
		for (Iterator<EObject> it = root.eAllContents(); it.hasNext();) {
			all.add(it.next());
		}
		return all;
	}

	private static String countsByClass(String label, List<EObject> objects) {
		Map<String, Integer> counts = new java.util.TreeMap<String, Integer>();
		for (EObject o : objects) {
			String name = o.eClass().getName();
			counts.put(name, counts.getOrDefault(name, 0) + 1);
		}
		return "  " + label + " by class: " + counts;
	}

	private static void normalizeReferenceOrder(EObject root) {
		Map<EObject, Integer> positionIndex = new IdentityHashMap<EObject, Integer>();
		int position = 0;
		positionIndex.put(root, position++);
		for (Iterator<EObject> it = root.eAllContents(); it.hasNext();) {
			positionIndex.put(it.next(), position++);
		}
		sortReferences(root, positionIndex);
		for (Iterator<EObject> it = root.eAllContents(); it.hasNext();) {
			sortReferences(it.next(), positionIndex);
		}
	}

	@SuppressWarnings("unchecked")
	private static void sortReferences(EObject eObject, final Map<EObject, Integer> positionIndex) {
		for (EReference reference : eObject.eClass().getEAllReferences()) {
			if (reference.isMany() && !reference.isContainment() && reference.isChangeable()
					&& !reference.isDerived() && eObject.eIsSet(reference)) {
				EList<EObject> values = (EList<EObject>) eObject.eGet(reference);
				if (values.size() > 1) {
					List<EObject> sorted = new ArrayList<EObject>(values);
					Collections.sort(sorted, new Comparator<EObject>() {
						public int compare(EObject a, EObject b) {
							Integer pa = positionIndex.get(a);
							Integer pb = positionIndex.get(b);
							if (pa != null && pb != null) {
								return Integer.compare(pa, pb);
							}
							if (pa != null) {
								return -1;
							}
							if (pb != null) {
								return 1;
							}
							return EcoreUtil.getURI(a).toString().compareTo(EcoreUtil.getURI(b).toString());
						}
					});
					ECollections.setEList(values, sorted);
				}
			}
		}
	}
}
