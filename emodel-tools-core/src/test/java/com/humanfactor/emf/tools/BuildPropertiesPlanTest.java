package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.humanfactor.emf.tools.spec.EModelProjectSpec.PackagingStyle;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.render.BuildPropertiesPlan;

/**
 * The build.properties reconcile tail (§5/§8): {@link BuildPropertiesPlan} projects each bundle's managed {@code
 * bin.includes} from {@link BundleLayout#managedBinIncludes} and folds it into the existing {@code
 * build.properties} additively — the third spec-driven plan alongside {@link LineagePlan} / {@link ManifestPlan}.
 * A native-PDE bundle must ship {@code model/} (no resources copy); a Tycho bundle must not (the corpus ships via
 * {@code .}). Canonical bundles plan clean; the reconcile is idempotent and preserves developer-added entries.
 */
class BuildPropertiesPlanTest {

	private static EModelProjectSpec spec(PackagingStyle packaging) {
		return new EModelProjectSpec()
				.setGroupId("com.example").setArtifactId("demo").setBasePackage("com.example.demo")
				.setModelName("Demo").setInitialVersion("1.0.0").setNsUriBase("http://example.com")
				.setHost("example.com").setModelFileBaseName("demo").setGenerated(true).setSplit(true)
				.setPackaging(packaging);
	}

	@Test
	void aNativePdeBundleMissingModelFromBinIncludesIsFlaggedAndTheReconcileAddsIt() {
		String props = "source.. = src/\noutput.. = bin/\nbin.includes = META-INF/,\\\n               .\n";
		BuildPropertiesPlan plan = BuildPropertiesPlan.forSingleProject(spec(PackagingStyle.PDE), props);

		assertFalse(plan.isClean());
		BuildPropertiesPlan.BundlePlan model = plan.bundles().get(0);
		assertTrue(model.reconciliation().addedBinIncludes().contains("model/"),
				"native PDE ships its Ecores only if bin.includes names model/");
		assertTrue(model.desiredContent().contains("model/"));
		// The developer-owned compile roots are preserved.
		assertTrue(model.desiredContent().contains("source.. = src/"));
	}

	@Test
	void aCanonicalNativePdeBuildPropertiesPlansClean() {
		String props = "source.. = src/\noutput.. = bin/\n"
				+ "bin.includes = META-INF/,\\\n               .,\\\n               model/\n";
		BuildPropertiesPlan plan = BuildPropertiesPlan.forSingleProject(spec(PackagingStyle.PDE), props);
		assertTrue(plan.isClean(), plan.render());
	}

	@Test
	void aTychoBundleDoesNotGetModelAddedBecauseTheCorpusShipsViaTheResourcesCopy() {
		String props = "source.. = src/main/java/\noutput.. = target/classes/\n"
				+ "bin.includes = META-INF/,\\\n               .\n";
		BuildPropertiesPlan plan = BuildPropertiesPlan.forSingleProject(spec(PackagingStyle.TYCHO), props);
		assertTrue(plan.isClean(), plan.render());
		assertFalse(plan.bundles().get(0).desiredContent().contains("model/"),
				"listing model/ on Tycho would package a stray second copy of the corpus");
	}

	@Test
	void applyWritesTheReconciledFileBackPreservesForeignEntriesAndIsIdempotent() throws Exception {
		Path root = Files.createTempDirectory("buildprops-plan");
		Path file = root.resolve("build.properties");
		// Missing model/, plus a developer-added entry that must survive.
		Files.write(file, ("source.. = src/\nbin.includes = META-INF/,\\\n               .,\\\n"
				+ "               about.html\n").getBytes(StandardCharsets.UTF_8));

		BuildPropertiesPlan plan = BuildPropertiesPlan.forSingleProject(spec(PackagingStyle.PDE), root);
		assertFalse(plan.isClean());
		assertEquals(List.of(file), plan.apply());

		String after = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
		assertTrue(after.contains("model/"), "managed entry added");
		assertTrue(after.contains("about.html"), "developer-added entry preserved");

		// Idempotent: a second plan over the reconciled file is clean.
		assertTrue(BuildPropertiesPlan.forSingleProject(spec(PackagingStyle.PDE), root).isClean());
	}

	@Test
	void anAbsentBuildPropertiesIsSkippedRatherThanCreated() throws Exception {
		Path root = Files.createTempDirectory("buildprops-absent");
		BuildPropertiesPlan plan = BuildPropertiesPlan.forSingleProject(spec(PackagingStyle.MAVEN), root);
		assertTrue(plan.isClean(), "a bundle with no build.properties is simply not part of the plan");
		assertTrue(plan.bundles().isEmpty());
		assertTrue(plan.apply().isEmpty());
		assertFalse(Files.exists(root.resolve("build.properties")), "the plan never creates a build.properties");
	}

	@Test
	void theSplitPlansAllThreeCorpusBundles() {
		BuildPropertiesPlan plan = BuildPropertiesPlan.forSplit(spec(PackagingStyle.PDE), "", "", "");
		assertEquals(3, plan.bundles().size());
		for (BuildPropertiesPlan.BundlePlan b : plan.bundles()) {
			assertTrue(b.reconciliation().addedBinIncludes().contains("model/"),
					b.role() + " is a corpus bundle and must ship model/ on native PDE");
		}
	}
}
