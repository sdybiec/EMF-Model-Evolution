package com.humanfactor.emf.emodel.example.library.generated;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;

import com.humanfactor.emf.upgrade.InstanceComparison;

/**
 * Test support: loads the committed reference golden, and delegates the comparison to the framework's
 * {@link InstanceComparison} (structural equality up to set-order, and data-equivalence). The comparison
 * logic that used to live here was promoted into the framework (PR-4) so both examples and applications share
 * it.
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

	static boolean equalsIgnoringSetOrder(EObject expected, EObject actual) {
		return InstanceComparison.equalsIgnoringSetOrder(expected, actual);
	}

	static String firstDataDifference(EObject expected, EObject actual) {
		return InstanceComparison.firstDataDifference(expected, actual);
	}
}
