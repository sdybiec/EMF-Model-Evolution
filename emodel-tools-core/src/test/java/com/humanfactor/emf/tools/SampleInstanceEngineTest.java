package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SampleInstanceEngineTest {

	private static final String ECORE =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\""
			+ " xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
			+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\""
			+ " name=\"widget\" nsURI=\"http://acme.com/Widget/1.0.0\" nsPrefix=\"widget\">\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Widget\">\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"label\""
			+ " eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"size\""
			+ " eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EInt\"/>\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"active\""
			+ " eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EBoolean\"/>\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"tags\" upperBound=\"-1\""
			+ " eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"owner\""
			+ " eType=\"ecore:EClass #//Person\" containment=\"true\"/>\n"
			+ "  </eClassifiers>\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Person\"/>\n"
			+ "</ecore:EPackage>\n";

	@Test
	void buildsAValidInstanceOfTheRootClassWithScalarAttributes() throws Exception {
		SampleInstanceEngine.Result result = SampleInstanceEngine.generate(ECORE, "Widget");

		assertEquals("Widget", result.getRootClass());
		assertEquals("http://acme.com/Widget/1.0.0", result.getNsUri());
		String xmi = result.getXmi();

		assertTrue(xmi.contains("<widget:Widget"), "root element is the prefixed root class");
		assertTrue(xmi.contains("xmlns:widget=\"http://acme.com/Widget/1.0.0\""), "declares the version nsURI");
		assertTrue(xmi.contains("label=\"sample-label\""), "EString sampled");
		assertTrue(xmi.contains("size=\"1\""), "EInt sampled");
		assertTrue(xmi.contains("active=\"true\""), "EBoolean sampled");
		assertFalse(xmi.contains("tags="), "multi-valued attribute skipped");
		assertFalse(xmi.contains("owner="), "reference skipped");
		assertEquals(3, result.getAttributeCount(), "three scalar attributes populated");
	}

	@Test
	void picksTheNamedRootAndFallsBackToTheFirstClass() throws Exception {
		// Preferred name resolves to Widget even though Person is also concrete.
		assertEquals("Widget", SampleInstanceEngine.generate(ECORE, "Widget").getRootClass());
		// No preference → the first concrete class in document order (Widget).
		assertEquals("Widget", SampleInstanceEngine.generate(ECORE).getRootClass());
	}

	@Test
	void theGeneratedInstanceIsWellFormedXml() throws Exception {
		String xmi = SampleInstanceEngine.generate(ECORE, "Widget").getXmi();
		javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
				.parse(new java.io.ByteArrayInputStream(xmi.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
	}

	@Test
	void rejectsAnEcoreWithoutNsUri() {
		assertThrows(ScaffoldException.class, () -> SampleInstanceEngine.generate(
				"<ecore:EPackage xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"x\"/>"));
	}
}
