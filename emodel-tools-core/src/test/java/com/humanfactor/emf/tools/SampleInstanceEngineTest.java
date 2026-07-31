package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import com.humanfactor.emf.tools.engine.SampleInstanceEngine;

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

	// A richer, Library-like model: containment, a required cross-reference, an enum, and an abstract
	// type with a concrete subtype — to exercise generateSized.
	private static final String D = "http://www.eclipse.org/emf/2002/Ecore#//";
	private static final String LIBRARY =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\""
			+ " xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
			+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\""
			+ " name=\"lib\" nsURI=\"http://acme.com/Library/1.0.0\" nsPrefix=\"lib\">\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Library\">\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"name\" eType=\"ecore:EDataType " + D + "EString\"/>\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"books\" upperBound=\"-1\" containment=\"true\" eType=\"#//Book\"/>\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"writers\" upperBound=\"-1\" containment=\"true\" eType=\"#//Writer\"/>\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"featured\" containment=\"true\" eType=\"#//Media\"/>\n"
			+ "  </eClassifiers>\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"title\" eType=\"ecore:EDataType " + D + "EString\"/>\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"category\" eType=\"#//BookCategory\"/>\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"author\" lowerBound=\"1\" eType=\"#//Writer\"/>\n"
			+ "  </eClassifiers>\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Writer\">\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"firstName\" eType=\"ecore:EDataType " + D + "EString\"/>\n"
			+ "  </eClassifiers>\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Media\" abstract=\"true\"/>\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Article\" eSuperTypes=\"#//Media\">\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"headline\" eType=\"ecore:EDataType " + D + "EString\"/>\n"
			+ "  </eClassifiers>\n"
			+ "  <eClassifiers xsi:type=\"ecore:EEnum\" name=\"BookCategory\">\n"
			+ "    <eLiterals name=\"FICTION\"/>\n"
			+ "    <eLiterals name=\"NONFICTION\" value=\"1\"/>\n"
			+ "  </eClassifiers>\n"
			+ "</ecore:EPackage>\n";

	private static org.w3c.dom.Document parseXml(String xml) throws Exception {
		return javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
				.parse(new java.io.ByteArrayInputStream(xml.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
	}

	@Test
	void sizedInstanceIsWellFormedDeepAndReferenceResolved() throws Exception {
		SampleInstanceEngine.Result result = SampleInstanceEngine.generateSized(LIBRARY, "Library", 60, 7L);
		String xmi = result.getXmi();
		parseXml(xmi); // well-formed
		assertTrue(result.getObjectCount() > 5, "a size-60 request yields many objects: " + result.getObjectCount());

		// Every required author reference points to an id that exists in the document.
		java.util.Set<String> ids = new java.util.HashSet<String>();
		java.util.regex.Matcher idM = java.util.regex.Pattern.compile("xmi:id=\"([^\"]+)\"").matcher(xmi);
		while (idM.find()) {
			ids.add(idM.group(1));
		}
		java.util.regex.Matcher authorM = java.util.regex.Pattern.compile("author=\"([^\"]+)\"").matcher(xmi);
		int authors = 0;
		while (authorM.find()) {
			authors++;
			assertTrue(ids.contains(authorM.group(1)), "author reference resolves to a real object id");
		}
		assertTrue(authors > 0, "the required author reference is populated");

		assertTrue(xmi.contains("category=\"FICTION\""), "enum attribute set to a literal");
		assertTrue(xmi.contains("xsi:type=\"lib:Article\""), "abstract Media resolved to its concrete Article subtype");
	}

	@Test
	void sizedGenerationIsDeterministic() throws Exception {
		String a = SampleInstanceEngine.generateSized(LIBRARY, "Library", 40, 42L).getXmi();
		String b = SampleInstanceEngine.generateSized(LIBRARY, "Library", 40, 42L).getXmi();
		assertEquals(a, b, "same (ecore, root, size, seed) yields identical XMI");
	}

	@Test
	void objectCountGrowsWithSize() throws Exception {
		int small = SampleInstanceEngine.generateSized(LIBRARY, "Library", 10, 1L).getObjectCount();
		int large = SampleInstanceEngine.generateSized(LIBRARY, "Library", 200, 1L).getObjectCount();
		assertTrue(large > small, "size 200 yields more objects than size 10 (" + small + " -> " + large + ")");
	}
}
