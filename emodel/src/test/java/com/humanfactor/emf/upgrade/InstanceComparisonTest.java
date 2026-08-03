package com.humanfactor.emf.upgrade;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EcoreFactory;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.junit.jupiter.api.Test;

/**
 * Verifies the promoted {@link InstanceComparison} utility (PR-4): structural equality up to set-order, and
 * data-equivalence that catches an attribute change but tolerates benign reference-order differences.
 */
class InstanceComparisonTest {

	private final EClass nodeClass;
	private final EReference children;

	InstanceComparisonTest() {
		EPackage pkg = EcoreFactory.eINSTANCE.createEPackage();
		pkg.setName("c");
		pkg.setNsPrefix("c");
		pkg.setNsURI("http://example.com/c/1.0.0");
		nodeClass = EcoreFactory.eINSTANCE.createEClass();
		nodeClass.setName("Node");
		pkg.getEClassifiers().add(nodeClass);
		EAttribute name = EcoreFactory.eINSTANCE.createEAttribute();
		name.setName("name");
		name.setEType(EcorePackage.Literals.ESTRING);
		nodeClass.getEStructuralFeatures().add(name);
		children = EcoreFactory.eINSTANCE.createEReference();
		children.setName("children");
		children.setEType(nodeClass);
		children.setContainment(true);
		children.setUpperBound(-1);
		nodeClass.getEStructuralFeatures().add(children);
	}

	@SuppressWarnings("unchecked")
	private EObject tree(String rootName, String... childNames) {
		EObject root = create(rootName);
		for (String c : childNames) {
			((List<EObject>) root.eGet(children)).add(create(c));
		}
		return root;
	}

	private EObject create(String name) {
		EObject n = EcoreUtil.create(nodeClass);
		n.eSet(nodeClass.getEStructuralFeature("name"), name);
		return n;
	}

	@Test
	void identicalTreesAreEqualAndDataEquivalent() {
		EObject a = tree("root", "x", "y", "z");
		EObject b = tree("root", "x", "y", "z");
		assertTrue(InstanceComparison.equalsIgnoringSetOrder(a, b), "identical trees are structurally equal");
		assertNull(InstanceComparison.firstDataDifference(tree("root", "x", "y"), tree("root", "x", "y")),
				"identical trees are data-equivalent");
	}

	@Test
	void anAttributeDifferenceIsReported() {
		EObject a = tree("root", "x", "y");
		EObject b = tree("root", "x", "DIFFERENT");
		assertFalse(InstanceComparison.equalsIgnoringSetOrder(a, b), "differing content is not equal");
		String diff = InstanceComparison.firstDataDifference(tree("root", "x", "y"), tree("root", "x", "DIFFERENT"));
		assertNotNull(diff, "the attribute difference is reported");
		assertTrue(diff.contains("name"), "the report names the differing attribute: " + diff);
	}

	@Test
	void differentObjectCountsAreReported() {
		String diff = InstanceComparison.firstDataDifference(tree("root", "x"), tree("root", "x", "y"));
		assertNotNull(diff, "a count difference is reported");
		assertTrue(diff.contains("object count differs"), diff);
	}
}
