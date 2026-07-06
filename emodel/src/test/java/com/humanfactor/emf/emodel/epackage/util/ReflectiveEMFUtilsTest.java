package com.humanfactor.emf.emodel.epackage.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EcoreFactory;
import org.eclipse.emf.ecore.EcorePackage;
import org.junit.jupiter.api.Test;

/**
 * Exercises the reflective feature accessors the harness copiers rely on, and
 * confirms the {@code EFactory.*} message keys resolve (a missing key would throw
 * {@code MissingResourceException} from these error paths).
 */
class ReflectiveEMFUtilsTest {

	private final EcoreFactory ecore = EcoreFactory.eINSTANCE;

	private EPackage buildPackage() {
		EPackage p = ecore.createEPackage();
		p.setName("t");
		p.setNsPrefix("t");
		p.setNsURI("http://humanfactor.com/reflutil/1.0.0");

		EClass item = ecore.createEClass();
		item.setName("Item");
		p.getEClassifiers().add(item);
		EAttribute name = ecore.createEAttribute();
		name.setName("name");
		name.setEType(EcorePackage.Literals.ESTRING);
		item.getEStructuralFeatures().add(name);

		EClass container = ecore.createEClass();
		container.setName("Container");
		p.getEClassifiers().add(container);
		EReference items = ecore.createEReference();
		items.setName("items");
		items.setEType(item);
		items.setContainment(true);
		items.setUpperBound(-1);
		container.getEStructuralFeatures().add(items);

		return p;
	}

	@Test
	void getSetAddRemoveAndListAccessors() throws Exception {
		EPackage p = buildPackage();
		EClass containerClass = (EClass) p.getEClassifier("Container");
		EClass itemClass = (EClass) p.getEClassifier("Item");

		EObject container = p.getEFactoryInstance().create(containerClass);
		EObject a = p.getEFactoryInstance().create(itemClass);
		ReflectiveEMFUtils.eSet(a, "name", "alpha");
		assertEquals("alpha", ReflectiveEMFUtils.eGet(a, "name"));
		assertEquals("alpha", ReflectiveEMFUtils.eGetAsString(a, "name"));

		ReflectiveEMFUtils.eAdd(container, "items", a);
		List<EObject> items = ReflectiveEMFUtils.eGetAsEObjectList(container, "items");
		assertEquals(1, items.size());
		assertSame(a, items.get(0));

		assertTrue(ReflectiveEMFUtils.eExist(container, "items"));
		assertTrue(ReflectiveEMFUtils.eValid(a, "name"));
		assertFalse(ReflectiveEMFUtils.eValid(a, "bogus"));

		ReflectiveEMFUtils.eRemove(container, "items", a);
		assertEquals(0, ReflectiveEMFUtils.eGetAsEObjectList(container, "items").size());

		// eGet falls through to an EObject method ('eClass') when no feature matches.
		assertSame(itemClass, ReflectiveEMFUtils.eGet(a, "eClass"));
	}

	@Test
	void unknownFeatureThrowsWithResolvedMessage() {
		EPackage p = buildPackage();
		EObject a = p.getEFactoryInstance().create((EClass) p.getEClassifier("Item"));

		ReflectiveException ex = assertThrows(ReflectiveException.class,
				() -> ReflectiveEMFUtils.eStructuralFeature(a, "missing"));
		// Message came from plugin.properties (EFactory.FeatureNotFound), not a raw key.
		assertTrue(ex.getMessage().contains("missing"));
		assertFalse(ex.getMessage().startsWith("EFactory."));
	}
}
