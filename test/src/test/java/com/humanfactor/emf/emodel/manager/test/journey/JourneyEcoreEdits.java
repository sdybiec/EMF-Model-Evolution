package com.humanfactor.emf.emodel.manager.test.journey;

import java.nio.file.Path;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EDataType;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EcoreFactory;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.EcoreResourceFactoryImpl;

/**
 * Small EMF helpers the developer-journey harness uses to author additive schema deltas on a living ecore
 * between freeze-and-bumps — the way a developer would in the model editor. Loading and saving with a fresh
 * {@link EcoreResourceFactoryImpl} resource set round-trips the ecore XMI faithfully.
 */
final class JourneyEcoreEdits {

	private JourneyEcoreEdits() {
	}

	/** Add {@code <className>.<attrName>} of {@code type} with a default literal to a version's living ecore. */
	static void addAttribute(Path ecoreFile, String className, String attrName, EDataType type, String defaultLiteral)
			throws Exception {
		EPackage pkg = load(ecoreFile);
		EClass owner = (EClass) pkg.getEClassifier(className);
		EAttribute attr = EcoreFactory.eINSTANCE.createEAttribute();
		attr.setName(attrName);
		attr.setEType(type);
		attr.setDefaultValueLiteral(defaultLiteral);
		owner.getEStructuralFeatures().add(attr);
		pkg.eResource().save(null);
	}

	/** Add a new EClass (with a {@code String id}) plus a {@code [0..*]} containment to it from an owner class. */
	static void addClassWithContainment(Path ecoreFile, String newClassName, String ownerClassName, String refName)
			throws Exception {
		EPackage pkg = load(ecoreFile);

		EClass added = EcoreFactory.eINSTANCE.createEClass();
		added.setName(newClassName);
		EAttribute id = EcoreFactory.eINSTANCE.createEAttribute();
		id.setName("id");
		id.setEType(EcorePackage.eINSTANCE.getEString());
		added.getEStructuralFeatures().add(id);
		pkg.getEClassifiers().add(added);

		EClass owner = (EClass) pkg.getEClassifier(ownerClassName);
		EReference ref = EcoreFactory.eINSTANCE.createEReference();
		ref.setName(refName);
		ref.setEType(added);
		ref.setContainment(true);
		ref.setUpperBound(-1);
		owner.getEStructuralFeatures().add(ref);

		pkg.eResource().save(null);
	}

	/** Load the root {@link EPackage} of an ecore file (into its own resource set, so saves round-trip). */
	static EPackage load(Path ecoreFile) {
		ResourceSet rs = new ResourceSetImpl();
		rs.getResourceFactoryRegistry().getExtensionToFactoryMap().put("ecore", new EcoreResourceFactoryImpl());
		rs.getPackageRegistry().put(EcorePackage.eNS_URI, EcorePackage.eINSTANCE);
		Resource resource = rs.getResource(URI.createFileURI(ecoreFile.toAbsolutePath().toString()), true);
		for (EObject content : resource.getContents()) {
			if (content instanceof EPackage) {
				return (EPackage) content;
			}
		}
		throw new IllegalStateException("no EPackage in " + ecoreFile);
	}
}
