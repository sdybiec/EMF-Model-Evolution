package com.humanfactor.emf.upgrade;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

import org.eclipse.emf.common.util.ECollections;
import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.util.EcoreUtil;

/**
 * Compares two model instances for equivalence — the reusable form of the check the framework's own example
 * acceptance tests use to compare an upgraded instance against a committed golden. Two levels are offered:
 *
 * <ul>
 * <li><b>Structural equality</b> ({@link #equalsIgnoringSetOrder}) — {@link EcoreUtil.EqualityHelper} identity
 * after normalizing the order of multi-valued <em>non-containment</em> references (which are semantic sets: a
 * de-dup/merge migration legitimately emits them in a different order). Containment order — the document
 * structure — is preserved and compared.</li>
 * <li><b>Data equivalence</b> ({@link #firstDataDifference}) — weaker but often the right bar when comparing a
 * dynamically-loaded model against a generated-loaded one: same object count per class and identical
 * attribute values at every containment position, <em>without</em> requiring reference-target identity (after
 * de-duplication a graph has attribute-identical nodes that two copy paths may wire interchangeably — a benign
 * representation difference). Returns {@code null} when data-equivalent, else a description of the first
 * mismatch.</li>
 * </ul>
 *
 * <p>Both mutate the inputs' set-valued reference order in place (normalization); pass copies if that matters.
 */
public final class InstanceComparison {

	private InstanceComparison() {
	}

	/** True when {@code actual} equals {@code expected} up to the order of set-valued references. */
	public static boolean equalsIgnoringSetOrder(EObject expected, EObject actual) {
		normalizeReferenceOrder(expected);
		normalizeReferenceOrder(actual);
		return new EcoreUtil.EqualityHelper().equals(expected, actual);
	}

	/**
	 * Data-equivalence check: returns {@code null} when the two graphs have the same object count per class
	 * and identical attribute values at every containment position, else a human-readable description of the
	 * first difference (object-count mismatch, a class mismatch with its path, or an attribute mismatch).
	 * Reference-target identity is deliberately not required.
	 */
	public static String firstDataDifference(EObject expected, EObject actual) {
		normalizeReferenceOrder(expected);
		normalizeReferenceOrder(actual);
		List<EObject> exp = collect(expected);
		List<EObject> act = collect(actual);
		String counts = "\n" + countsByClass("expected", exp) + "\n" + countsByClass("actual", act);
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
				for (EAttribute attr : e.eClass().getEAllAttributes()) {
					Object ev = e.eGet(attr);
					Object av = a.eGet(attr);
					if (!Objects.equals(String.valueOf(ev), String.valueOf(av))) {
						return "object #" + i + " (" + path(e) + ") attribute '" + attr.getName()
								+ "' differs: expected [" + ev + "], actual [" + av + "]" + counts;
					}
				}
			}
		}
		return null;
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
		Map<String, Integer> counts = new TreeMap<String, Integer>();
		for (EObject o : objects) {
			counts.merge(o.eClass().getName(), 1, Integer::sum);
		}
		return "  " + label + " by class: " + counts;
	}

	private static String path(EObject o) {
		StringBuilder sb = new StringBuilder(o.eClass().getName());
		EObject c = o.eContainer();
		if (c != null && o.eContainingFeature() != null) {
			sb.insert(0, c.eClass().getName() + "/" + o.eContainingFeature().getName() + "/");
		}
		return sb.toString();
	}

	/**
	 * Canonicalizes the order of multi-valued, non-containment references by their target's pre-order position,
	 * so a positional {@link EcoreUtil.EqualityHelper} comparison treats them as sets. Containment order is
	 * untouched.
	 */
	public static void normalizeReferenceOrder(EObject root) {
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
