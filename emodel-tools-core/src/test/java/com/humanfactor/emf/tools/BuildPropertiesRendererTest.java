package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import com.humanfactor.emf.tools.render.BuildPropertiesModel;
import com.humanfactor.emf.tools.render.BuildPropertiesRenderer;

/**
 * The build.properties projection: {@link BuildPropertiesRenderer#render} is a pure function of a {@link
 * BuildPropertiesModel} (green-field), and {@link BuildPropertiesRenderer#reconcile} folds the managed content
 * into an existing file additively — unioning bin.includes, appending a jre profile, preserving everything
 * else. These are the model-driven substrate the {@code BuildPropertiesEngine} adapter and the PDE scaffold
 * now render from.
 */
class BuildPropertiesRendererTest {

	@Test
	void rendersAGreenFieldPdeBuildProperties() {
		String out = BuildPropertiesRenderer.render(new BuildPropertiesModel("src/", "bin/",
				Arrays.asList("META-INF/", ".", "model/"), null));
		assertEquals("source.. = src/\n"
				+ "output.. = bin/\n"
				+ "bin.includes = META-INF/,\\\n"
				+ "               .,\\\n"
				+ "               model/\n", out);
	}

	@Test
	void rendersASingleEntryWithoutCompileRoots() {
		assertEquals("bin.includes = feature.xml\n",
				BuildPropertiesRenderer.render(BuildPropertiesModel.ofBinIncludes(List.of("feature.xml"))));
	}

	@Test
	void reconcileUnionsMissingEntriesAndPreservesForeignOnes() {
		String existing = "source.. = src/\n"
				+ "output.. = bin/\n"
				+ "bin.includes = META-INF/,\\\n"
				+ "               .,\\\n"
				+ "               about.html\n"; // a developer-added entry
		BuildPropertiesRenderer.Reconciliation r = BuildPropertiesRenderer.reconcile(existing,
				BuildPropertiesModel.ofBinIncludes(Arrays.asList("model/", "plugin.xml")));

		assertEquals(Arrays.asList("model/", "plugin.xml"), r.addedBinIncludes());
		assertTrue(r.content().contains("about.html"), "the developer's entry is preserved");
		assertTrue(r.content().contains("model/") && r.content().contains("plugin.xml"), "the managed entries are added");
		assertTrue(r.content().contains("source.. = src/"), "foreign keys are untouched");
	}

	@Test
	void reconcileIsIdempotentAndSlashInsensitive() {
		String existing = "bin.includes = META-INF/,\\\n               model\n"; // model, no trailing slash
		BuildPropertiesRenderer.Reconciliation r = BuildPropertiesRenderer.reconcile(existing,
				BuildPropertiesModel.ofBinIncludes(Arrays.asList("model/", "META-INF/")));
		assertFalse(r.isChanged(), "model (slash-insensitive) and META-INF/ already present");
		assertEquals(existing, r.content(), "unchanged content is returned verbatim");
	}

	@Test
	void reconcileCreatesBinIncludesWhenAbsent() {
		BuildPropertiesRenderer.Reconciliation r = BuildPropertiesRenderer.reconcile("source.. = src/\n",
				BuildPropertiesModel.ofBinIncludes(Arrays.asList("META-INF/", "model/")));
		assertTrue(r.isChanged());
		assertTrue(r.content().contains("source.. = src/"), "the existing key is kept");
		assertTrue(r.content().contains("bin.includes = META-INF/,\\\n               model/"), "the block is created");
	}

	@Test
	void reconcileAppendsAJreProfileWhenAbsentButNotWhenPresent() {
		BuildPropertiesRenderer.Reconciliation added = BuildPropertiesRenderer.reconcile(
				"bin.includes = META-INF/\n", BuildPropertiesModel.ofJreProfile("JavaSE-17"));
		assertTrue(added.jreProfileAdded());
		assertTrue(added.content().endsWith("jre.compilation.profile = JavaSE-17\n"));

		BuildPropertiesRenderer.Reconciliation none = BuildPropertiesRenderer.reconcile(
				added.content(), BuildPropertiesModel.ofJreProfile("JavaSE-11"));
		assertFalse(none.jreProfileAdded(), "an existing jre.compilation.profile is not duplicated");
		assertEquals(added.content(), none.content());
	}

	@Test
	void reconcileHandlesBinIncludesAndJreProfileInOnePass() {
		BuildPropertiesRenderer.Reconciliation r = BuildPropertiesRenderer.reconcile("source.. = src/\n",
				new BuildPropertiesModel(null, null, List.of("plugin.xml"), "JavaSE-8"));
		assertEquals(List.of("plugin.xml"), r.addedBinIncludes());
		assertTrue(r.jreProfileAdded());
		assertTrue(r.content().contains("bin.includes = plugin.xml")
				&& r.content().contains("jre.compilation.profile = JavaSE-8"));
	}
}
