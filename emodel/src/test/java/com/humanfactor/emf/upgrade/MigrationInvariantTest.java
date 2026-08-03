package com.humanfactor.emf.upgrade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.emf.common.util.Diagnostic;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EcoreFactory;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.junit.jupiter.api.Test;

/**
 * Verifies the instance-level migration verification (PR-4): the referential-integrity invariant flags a
 * migrated model that left a dangling reference, and folds into the {@link ValidationPolicy} — {@code STRICT}
 * isolates it, {@code WARN} reports it. A clean model passes.
 */
class MigrationInvariantTest {

	/** A tiny dynamic model: Node { name, children*(containment), ref(non-containment) -> Node }. */
	private static EClass nodeClass;
	private static EReference childrenRef;
	private static EReference crossRef;

	static {
		EPackage pkg = EcoreFactory.eINSTANCE.createEPackage();
		pkg.setName("t");
		pkg.setNsPrefix("t");
		pkg.setNsURI("http://example.com/t/1.0.0");
		nodeClass = EcoreFactory.eINSTANCE.createEClass();
		nodeClass.setName("Node");
		pkg.getEClassifiers().add(nodeClass);
		EAttribute name = EcoreFactory.eINSTANCE.createEAttribute();
		name.setName("name");
		name.setEType(EcorePackage.Literals.ESTRING);
		nodeClass.getEStructuralFeatures().add(name);
		childrenRef = EcoreFactory.eINSTANCE.createEReference();
		childrenRef.setName("children");
		childrenRef.setEType(nodeClass);
		childrenRef.setContainment(true);
		childrenRef.setUpperBound(-1);
		nodeClass.getEStructuralFeatures().add(childrenRef);
		crossRef = EcoreFactory.eINSTANCE.createEReference();
		crossRef.setName("ref");
		crossRef.setEType(nodeClass);
		nodeClass.getEStructuralFeatures().add(crossRef);
	}

	private EObject node(String name) {
		EObject n = EcoreUtil.create(nodeClass);
		n.eSet(nodeClass.getEStructuralFeature("name"), name);
		return n;
	}

	@SuppressWarnings("unchecked")
	private EObject rootWithDanglingRef() {
		EObject root = node("root");
		EObject child = node("child");
		((java.util.List<EObject>) root.eGet(childrenRef)).add(child);
		// Point 'ref' at a proxy that resolves to nothing — the dangling reference a lossy migration leaves.
		EObject proxy = EcoreUtil.create(nodeClass);
		((InternalEObject) proxy).eSetProxyURI(URI.createURI("missing.xmi#//gone"));
		child.eSet(crossRef, proxy);
		return root;
	}

	@Test
	void referentialIntegrityInvariantDetectsADanglingReference() {
		Diagnostic d = new ReferentialIntegrityInvariant().check(rootWithDanglingRef());
		assertEquals(Diagnostic.ERROR, d.getSeverity(), "the dangling reference is an error");
		assertTrue(d.getChildren().stream().anyMatch(c -> c.getMessage().contains("Unresolved reference 'ref'")),
				"the violation names the offending reference");
	}

	@Test
	void strictPolicyIsolatesAMigrationThatLeavesADanglingReference() {
		MigrationValidator validator = new MigrationValidator()
				.setPolicy(ValidationPolicy.STRICT)
				.addInvariant(new ReferentialIntegrityInvariant());
		assertThrows(ModelValidationException.class, () -> validator.validate(rootWithDanglingRef()),
				"STRICT turns a dangling-reference migration into an isolated failure");
	}

	@Test
	void warnPolicyReportsButDoesNotThrow() throws Exception {
		MigrationValidator validator = new MigrationValidator()
				.setPolicy(ValidationPolicy.WARN)
				.addInvariant(new ReferentialIntegrityInvariant());
		Diagnostic d = validator.validate(rootWithDanglingRef());
		assertEquals(Diagnostic.ERROR, d.getSeverity(), "the violation is recorded at ERROR");
		assertEquals(d, validator.getLastDiagnostic());
	}

	@Test
	void aCleanMigrationPassesTheInvariant() throws Exception {
		EObject root = node("root");
		MigrationValidator validator = new MigrationValidator()
				.setPolicy(ValidationPolicy.STRICT)
				.addInvariant(new ReferentialIntegrityInvariant());
		Diagnostic d = validator.validate(root); // no dangling refs, structurally valid
		assertTrue(d == null || d.getSeverity() < Diagnostic.ERROR, "a clean model is not flagged");
		assertNull(new ReferentialIntegrityInvariant().check(root).getChildren().isEmpty() ? null : "",
				"no referential-integrity violations on a clean model");
	}
}
