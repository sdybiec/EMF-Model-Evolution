package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.project.ModelIntrospector;

class ModelIntrospectorTest {

	private Path write(Path dir, String name, String content) throws IOException {
		Files.createDirectories(dir);
		Path file = dir.resolve(name);
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static final String FOO_ECORE =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\""
			+ " xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
			+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\""
			+ " name=\"foo\" nsURI=\"http://acme.com/foo\" nsPrefix=\"foo\">\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Foo\">\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"label\""
			+ " eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n"
			+ "  </eClassifiers>\n"
			+ "</ecore:EPackage>\n";

	private static final String FOO_GENMODEL =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<genmodel:GenModel xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\">\n"
			+ "  <genPackages prefix=\"Foo\" basePackage=\"com.acme.model\" ecorePackage=\"foo.ecore#/\"/>\n"
			+ "</genmodel:GenModel>\n";

	@Test
	void introspectsAGeneratedVersionFreeModel(@TempDir Path root) throws Exception {
		Path ecore = write(root, "foo.ecore", FOO_ECORE);
		Path genmodel = write(root, "foo.genmodel", FOO_GENMODEL);

		ModelIntrospector.ModelFacts facts = ModelIntrospector.introspect(ecore, genmodel);

		assertEquals("http://acme.com/foo", facts.getNsURI());
		assertEquals("foo", facts.getPackageName());
		assertEquals("Foo", facts.getModelName(), "model name from the genmodel prefix");
		assertEquals("com.acme.model", facts.getBasePackage());
		assertEquals("foo", facts.getModelFileBaseName());
		assertEquals("acme.com", facts.getHost());
		assertEquals("http://acme.com", facts.getNsUriBase());
		assertEquals("Foo", facts.getRootClassName());
		assertTrue(facts.isGenerated());
		assertTrue(facts.getReferencedEcoreFiles().isEmpty());
	}

	@Test
	void withoutAGenmodelDerivesTheModelNameFromThePackage(@TempDir Path root) throws Exception {
		Path ecore = write(root, "foo.ecore", FOO_ECORE);

		ModelIntrospector.ModelFacts facts = ModelIntrospector.introspect(ecore, null);

		assertFalse(facts.isGenerated());
		assertEquals("Foo", facts.getModelName(), "capitalized package name when no genmodel");
		assertEquals("com.acme", facts.getBasePackage(),
				"no genmodel -> base package derived from the nsURI (http://acme.com/foo -> com.acme)");
	}

	@Test
	void detectsReferencedEcoresForAMultiPackageModel(@TempDir Path root) throws Exception {
		String primary = FOO_ECORE.replace("</eClassifiers>\n",
				"    <eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"bar\""
				+ " eType=\"ecore:EClass bar.ecore#//Bar\" containment=\"true\"/>\n  </eClassifiers>\n");
		Path ecore = write(root, "foo.ecore", primary);

		ModelIntrospector.ModelFacts facts = ModelIntrospector.introspect(ecore, null);
		assertEquals(1, facts.getReferencedEcoreFiles().size());
		assertTrue(facts.getReferencedEcoreFiles().contains("bar.ecore"));
	}
}
