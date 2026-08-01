package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.ModelIntrospector;
import com.humanfactor.emf.tools.project.ModelIntrospector.ModelFacts;

/**
 * Verifies that a Strategy-A adopt of the version-free EMF Java example records model-naming settings — so the
 * project reads as an EModel project ({@code namesAModel()}), which the .ecore menu gating depends on. The adopt
 * writes {@code MODEL_NAME}/{@code BASE_PACKAGE} straight from {@link ModelIntrospector}, so introspecting the
 * example's Ecore + genmodel is the faithful check.
 */
class JavaAdoptReproTest {

	private static final String JAVA_ECORE =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\""
			+ " xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
			+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"java\""
			+ " nsURI=\"http://www.eclipse.org/emf/2002/Java\" nsPrefix=\"java\">\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"JClass\"/>\n"
			+ "</ecore:EPackage>\n";

	// The EMF Java example genmodel: prefix Java, basePackage org.eclipse.emf.
	private static final String JAVA_GENMODEL =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<genmodel:GenModel xmlns:xmi=\"http://www.omg.org/XMI\""
			+ " xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\""
			+ " modelDirectory=\"/org.eclipse.emf.java/src\" modelName=\"Java\">\n"
			+ "  <foreignModel>Java.ecore</foreignModel>\n"
			+ "  <genPackages prefix=\"Java\" basePackage=\"org.eclipse.emf\" ecorePackage=\"Java.ecore#/\"/>\n"
			+ "</genmodel:GenModel>\n";

	private static EModelSettings adoptSettings(ModelFacts facts) {
		// Mirror what AdoptWizard.run persists: MODEL_NAME/BASE_PACKAGE straight from the introspected facts.
		return new EModelSettings()
				.set(EModelSettings.MODEL_NAME, facts.getModelName())
				.set(EModelSettings.BASE_PACKAGE, facts.getBasePackage());
	}

	@Test
	void adoptedJavaExampleReadsAsAnEModelProject(@TempDir Path dir) throws Exception {
		Path ecore = dir.resolve("Java.ecore");
		Path genmodel = dir.resolve("Java.genmodel");
		Files.write(ecore, JAVA_ECORE.getBytes(StandardCharsets.UTF_8));
		Files.write(genmodel, JAVA_GENMODEL.getBytes(StandardCharsets.UTF_8));

		ModelFacts facts = ModelIntrospector.introspect(ecore, genmodel);
		assertEquals("Java", facts.getModelName());
		assertEquals("org.eclipse.emf", facts.getBasePackage());
		assertTrue(adoptSettings(facts).namesAModel(),
				"a version-free Java example with its genmodel adopts to a recognized EModel project");
	}

	@Test
	void withoutAGenmodelTheBasePackageIsDerivedFromTheNsUri(@TempDir Path dir) throws Exception {
		// A dynamic (Ecore-only) model has no genmodel to supply a basePackage; it is derived from the nsURI so the
		// adopt still records one and the project is recognized (namesAModel() true).
		Path ecore = dir.resolve("Java.ecore");
		Files.write(ecore, JAVA_ECORE.getBytes(StandardCharsets.UTF_8));

		ModelFacts facts = ModelIntrospector.introspect(ecore, null);
		assertEquals("Java", facts.getModelName());
		assertEquals("org.eclipse.emf", facts.getBasePackage(),
				"http://www.eclipse.org/emf/2002/Java -> org.eclipse.emf (www dropped, 2002 dropped, Java is the model)");
		assertTrue(adoptSettings(facts).namesAModel(), "a dynamic adopt is recognized via the derived base package");
	}

	@Test
	void deriveBasePackageSanitizesAndFallsBack() {
		assertEquals("org.eclipse.emf",
				ModelIntrospector.deriveBasePackage("http://www.eclipse.org/emf/2002/Java", "java"));
		assertEquals("com.acme", ModelIntrospector.deriveBasePackage("http://acme.com/Widget", "widget"));
		// Authority-less / unusable nsURI -> falls back to the (sanitized) package name.
		assertEquals("library", ModelIntrospector.deriveBasePackage("Library", "Library"));
	}
}
