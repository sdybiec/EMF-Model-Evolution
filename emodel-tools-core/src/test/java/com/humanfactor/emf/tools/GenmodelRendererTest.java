package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import com.humanfactor.emf.tools.render.GenmodelModel;
import com.humanfactor.emf.tools.render.GenmodelRenderer;

/**
 * The genmodel projection: {@link GenmodelRenderer#reconcile} applies the framework's managed stamps to a
 * frozen {@code .genmodel} — gen-package reference renames and the {@code modelDirectory} / {@code
 * modelPluginID} / {@code complianceLevel} attributes — as targeted textual edits, preserving the rest of the
 * heavily developer-owned file. This is the substrate the freeze engine's genmodel stamping now renders from.
 */
class GenmodelRendererTest {

	private static final String GENMODEL =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<genmodel:GenModel xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\""
			+ " xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\""
			+ " modelDirectory=\"/living/src\" modelName=\"Library\" complianceLevel=\"5.0\">\n"
			+ "  <genPackages prefix=\"Library\" basePackage=\"com.acme.model\" ecorePackage=\"library.ecore#/\">\n"
			+ "    <genClasses ecoreClass=\"library.ecore#//Book\">\n"
			+ "      <genFeatures notify=\"false\" ecoreFeature=\"#//library/Book/title\"/>\n"
			+ "    </genClasses>\n"
			+ "  </genPackages>\n"
			+ "</genmodel:GenModel>\n";

	@Test
	void retargetsGenPackageFragmentReferencesToTheRenamedPackage() {
		Map<String, String> renames = new LinkedHashMap<String, String>();
		renames.put("library", "library230");
		String out = GenmodelRenderer.reconcile(GENMODEL, new GenmodelModel(renames, null, null, null));

		assertTrue(out.contains("ecoreFeature=\"#//library230/Book/title\""), "the #//pkg fragment follows the rename");
		// A <file>.ecore#//Class reference (fragment is a class, not a package) is left untouched.
		assertTrue(out.contains("ecoreClass=\"library.ecore#//Book\""), "an ecore#//Class ref is not touched");
	}

	@Test
	void replacesAnExistingModelDirectoryAndComplianceLevelAndInsertsModelPluginId() {
		String out = GenmodelRenderer.reconcile(GENMODEL,
				new GenmodelModel(Map.of(), "/library-legacy/src/main/java", "library-legacy", "8.0"));

		assertTrue(out.contains("modelDirectory=\"/library-legacy/src/main/java\""), "modelDirectory re-homed");
		assertFalse(out.contains("modelDirectory=\"/living/src\""), "the old modelDirectory is gone");
		assertTrue(out.contains("complianceLevel=\"8.0\""), "complianceLevel replaced");
		// modelPluginID was absent — it is inserted into the GenModel open tag.
		assertTrue(out.contains("modelPluginID=\"library-legacy\""), "modelPluginID inserted");
		assertTrue(out.contains("<genmodel:GenModel modelPluginID=\"library-legacy\""), "inserted right after the tag name");
	}

	@Test
	void leavesTheGenmodelUntouchedWhenNothingIsManaged() {
		assertEquals(GENMODEL, GenmodelRenderer.reconcile(GENMODEL, new GenmodelModel(Map.of(), null, null, "  ")),
				"null/blank stamps and an empty rename map are a no-op");
	}

	@Test
	void preservesTheRestOfTheFile() {
		String out = GenmodelRenderer.reconcile(GENMODEL,
				new GenmodelModel(Map.of(), "/legacy/src", "legacy", "8.0"));
		assertTrue(out.contains("basePackage=\"com.acme.model\"") && out.contains("<genClasses")
				&& out.contains("modelName=\"Library\""), "developer-owned genmodel content is preserved");
	}
}
