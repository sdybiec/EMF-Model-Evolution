package com.humanfactor.emf.util;

import java.util.Iterator;
import java.util.List;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.resource.Resource;

/**
 * EMF resource helpers used by the upgrade pipeline.
 */
public class EMFUtil {

	private EMFUtil() {
	}

	/**
	 * Clears any non-containment cross-references that point at objects outside a
	 * resource (dangling / proxy targets), so a migrated model can be re-serialized
	 * without unresolved HREFs. Containment and container references are left
	 * untouched.
	 *
	 * @param resource the resource to clean.
	 */
	public static void removeDanglingReferences(Resource resource) {
		if (resource == null) {
			return;
		}
		for (Iterator<EObject> it = resource.getAllContents(); it.hasNext();) {
			removeDanglingReferences(it.next());
		}
	}

	@SuppressWarnings("unchecked")
	private static void removeDanglingReferences(EObject eObject) {
		for (EReference reference : eObject.eClass().getEAllReferences()) {
			if (!reference.isChangeable() || reference.isContainment() || reference.isContainer()
					|| reference.isDerived() || !eObject.eIsSet(reference)) {
				continue;
			}
			if (reference.isMany()) {
				for (Iterator<EObject> values = ((List<EObject>) eObject.eGet(reference)).iterator(); values
						.hasNext();) {
					if (isDangling(values.next())) {
						values.remove();
					}
				}
			} else {
				EObject value = (EObject) eObject.eGet(reference);
				if (isDangling(value)) {
					eObject.eUnset(reference);
				}
			}
		}
	}

	private static boolean isDangling(EObject value) {
		return value != null && (value.eResource() == null || value.eIsProxy());
	}
}
