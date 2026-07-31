package com.humanfactor.emf.emodel.manager.test.journey;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.plugin.PluginEPackageEvolutionBuilder;
import com.humanfactor.emf.tools.spec.CopierStyle;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.engine.FreezeAndBumpEngine;
import com.humanfactor.emf.tools.spec.FreezeAndBumpSpec;
import com.humanfactor.emf.tools.engine.LegacySplitExtractEngine;

/**
 * End-to-end (headless) proof for the brown-field split evolution fix: split an extlibrary-shaped project,
 * then run the <b>actual runtime classpath scan</b> ({@link PluginEPackageEvolutionBuilder}, the same class the
 * generated {@code <Model>EvolutionBuilder} drives) against the split output, and assert it discovers the
 * frozen version's EPackage — but ONLY when keyed by the real nsURI segment ({@code extlibrary.ecore}), not the
 * model name ({@code EXTLibrary}). The scanner finds projects by their {@code bin} output folder whose parent
 * holds the {@code .project} + {@code plugin.xml} (as it does in Eclipse), so the split output is laid out that
 * way and put on {@code java.class.path} for the scan (restored after).
 */
public class BrownfieldSplitScanDiscoveryTest extends JourneyTestBase {

	private static final String PREFIX = "http:///org/eclipse/emf/examples/library/extlibrary.ecore";
	private static final String LIVING = "org.eclipse.emf.examples.library";
	private static final String LEGACY = "org.eclipse.emf.examples.library.legacy";

	private static String ecore(String name, String version) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\" "
				+ "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" "
				+ "xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"" + name + "\" "
				+ "nsURI=\"" + PREFIX + "/" + version + "\" nsPrefix=\"" + name + "\">\n"
				+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\"/>\n"
				+ "</ecore:EPackage>\n";
	}

	private static void w(Path f, String c) throws Exception {
		Files.createDirectories(f.getParent());
		Files.write(f, c.getBytes(StandardCharsets.UTF_8));
	}

	public void testSplitOutputIsDiscoveredByTheRealScanOnlyWhenKeyedByTheNsUriSegment() throws Exception {
		String base = "org.eclipse.emf.examples";
		Path source = work.resolve(LIVING);
		// The living project after adopt + first freeze: version-free tip file (nsURI bumped to 2.0.0) + a frozen
		// 1.0.0 corpus, and a plugin.xml declaring the frozen 1.0.0 as an EMF dynamic_package (the scan reads it).
		w(source.resolve("model/extlibrary.ecore"), ecore("extlibrary", "2.0.0"));
		w(source.resolve("model/library/extlibrary.ecore/1.0.0/extlibrary.ecore"), ecore("extlibrary100", "1.0.0"));
		w(source.resolve("src/org/eclipse/emf/examples/extlibrary/Book.java"), "package org.eclipse.emf.examples.extlibrary;\n");
		w(source.resolve("src/org/eclipse/emf/examples/extlibrary100/Book.java"), "package org.eclipse.emf.examples.extlibrary100;\n");
		w(source.resolve("src/org/eclipse/emf/examples/upgrade/BaseEXTLibraryVersionCopier.java"), "package org.eclipse.emf.examples.upgrade;\n");
		w(source.resolve("plugin.xml"),
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "    <resource uri=\"" + PREFIX + "/1.0.0\" location=\"model/library/extlibrary.ecore/1.0.0/extlibrary.ecore\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"" + PREFIX + "/2.0.0\" location=\"extlibrary.evolution\"/>\n"
				+ "  </extension>\n</plugin>\n");
		w(source.resolve(".project"), "<projectDescription><name>" + LIVING + "</name></projectDescription>\n");
		w(source.resolve("META-INF/MANIFEST.MF"), "Manifest-Version: 1.0\nBundle-SymbolicName: " + LIVING + "\n");

		EModelProjectSpec spec = new EModelProjectSpec().setGroupId(base).setArtifactId(LIVING)
				.setBasePackage(base).setModelName("EXTLibrary").setInitialVersion("1.0.0")
				.setNsUriBase(PREFIX).setHost("").setModelFileBaseName("extlibrary").setLivingProjectName(LIVING);

		Path target = work.resolve("target");
		LegacySplitExtractEngine.extract(source, spec, target,
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true)
						.setPackaging(EModelProjectSpec.PackagingStyle.PDE));

		// The frozen 1.0.0 dynamic_package moved to the legacy bundle's plugin.xml (routed off the terminal uri).
		Path legacy = target.resolve(LEGACY);
		assertTrue("split routed the frozen 1.0.0 dynamic_package to the legacy plugin.xml",
				new String(Files.readAllBytes(legacy.resolve("plugin.xml")), StandardCharsets.UTF_8)
						.contains(PREFIX + "/1.0.0"));

		// Lay both projects out the way the scanner discovers them: a bin/ output folder whose parent holds the
		// .project + plugin.xml, and put the bin/ folders on java.class.path.
		Files.createDirectories(source.resolve("bin"));
		Files.createDirectories(legacy.resolve("bin"));
		List<String> projectNames = Arrays.asList(LIVING, LEGACY);

		String savedClassPath = System.getProperty("java.class.path");
		try {
			System.setProperty("java.class.path", savedClassPath + java.io.File.pathSeparator
					+ source.resolve("bin") + java.io.File.pathSeparator + legacy.resolve("bin"));

			// CORRECT keying (the fix): packageId = the real nsURI segment; version at segment 6, packageId at 5.
			List<DynamicEPackageDescriptor> found = new PluginEPackageEvolutionBuilder(projectNames,
					new URISegmentMetadataExtractor(0, 5, 6, "http"), "extlibrary.ecore")
					.buildDynamicEPackageDescriptors();
			assertFalse("the real scan discovers the frozen version when keyed by the nsURI segment "
					+ "'extlibrary.ecore' (the fix) — non-empty package evolutions", found.isEmpty());
			boolean has1_0_0 = false;
			for (DynamicEPackageDescriptor d : found) {
				if ((PREFIX + "/1.0.0").equals(d.getNsURI())) {
					has1_0_0 = true;
				}
			}
			assertTrue("the discovered version is the frozen 1.0.0", has1_0_0);

			// The OLD (buggy) keying: packageId = the model name; offsets shifted by the spurious extra segment.
			// extractPackageId(nsURI) at segment 6 is the version, never equal to 'EXTLibrary' -> zero found.
			List<DynamicEPackageDescriptor> foundOld = new PluginEPackageEvolutionBuilder(projectNames,
					new URISegmentMetadataExtractor(0, 6, 7, "http"), "EXTLibrary")
					.buildDynamicEPackageDescriptors();
			assertTrue("the OLD model-name keying finds nothing — reproduces the empty packageEvolutions bug",
					foundOld.isEmpty());
		} finally {
			System.setProperty("java.class.path", savedClassPath);
		}
	}

	public void testSplitKeepsTheLivingGeneratedPackageSoTheTipIsScannedAsGenerated() throws Exception {
		String base = "org.eclipse.emf.examples";
		Path source = work.resolve(LIVING);
		// A GENERATED living tip at 2.0.0: the freeze advanced the tip's generated_package to the current
		// version (the fix). Its class is the tip's (not version-stamped), so the split keeps it in living.
		w(source.resolve("model/extlibrary.ecore"), ecore("extlibrary", "2.0.0"));
		w(source.resolve("model/extlibrary.genmodel"),
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<genmodel:GenModel xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\" "
				+ "xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\" modelName=\"Extlibrary\">\n"
				+ "  <genPackages prefix=\"Extlibrary\" basePackage=\"" + base + "\" ecorePackage=\"extlibrary.ecore#/\"/>\n"
				+ "</genmodel:GenModel>\n");
		w(source.resolve("model/library/extlibrary.ecore/1.0.0/extlibrary.ecore"), ecore("extlibrary100", "1.0.0"));
		w(source.resolve("src/org/eclipse/emf/examples/extlibrary/Book.java"), "package org.eclipse.emf.examples.extlibrary;\n");
		w(source.resolve("plugin.xml"),
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"" + PREFIX + "/2.0.0\" class=\"" + base + ".extlibrary.ExtlibraryPackage\""
				+ " genModel=\"model/extlibrary.genmodel\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"" + PREFIX + "/2.0.0\" location=\"extlibrary.evolution\"/>\n"
				+ "  </extension>\n</plugin>\n");
		w(source.resolve(".project"), "<projectDescription><name>" + LIVING + "</name></projectDescription>\n");
		w(source.resolve("META-INF/MANIFEST.MF"), "Manifest-Version: 1.0\nBundle-SymbolicName: " + LIVING + "\n");

		EModelProjectSpec spec = new EModelProjectSpec().setGroupId(base).setArtifactId(LIVING)
				.setBasePackage(base).setModelName("EXTLibrary").setInitialVersion("1.0.0")
				.setNsUriBase(PREFIX).setHost("").setModelFileBaseName("extlibrary").setLivingProjectName(LIVING);

		Path target = work.resolve("target");
		LegacySplitExtractEngine.extract(source, spec, target,
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true)
						.setPackaging(EModelProjectSpec.PackagingStyle.PDE));

		// The split KEEPS the tip's generated_package in the living project (routed by its non-version-stamped
		// class), so the tip stays a generated model — the link that makes the .evolution carry a generated
		// descriptor for the tip.
		String livingPluginXml = new String(Files.readAllBytes(source.resolve("plugin.xml")), StandardCharsets.UTF_8);
		assertTrue("the split keeps the living tip's generated_package:\n" + livingPluginXml,
				livingPluginXml.contains("point=\"org.eclipse.emf.ecore.generated_package\"")
						&& livingPluginXml.contains(PREFIX + "/2.0.0"));

		Files.createDirectories(source.resolve("bin"));
		List<String> projectNames = Arrays.asList(LIVING);
		String savedClassPath = System.getProperty("java.class.path");
		try {
			System.setProperty("java.class.path", savedClassPath + java.io.File.pathSeparator + source.resolve("bin"));
			// The real scan produces a GENERATED descriptor for the tip (not just a dynamic one) — the fix for
			// the reported "missing packageEvolution for the generated tip".
			List<GeneratedEPackageDescriptor> generated = new PluginEPackageEvolutionBuilder(projectNames,
					new URISegmentMetadataExtractor(0, 5, 6, "http"), "extlibrary.ecore")
					.buildGeneratedEPackageDescriptors();
			boolean tipGenerated = false;
			for (GeneratedEPackageDescriptor d : generated) {
				if ((PREFIX + "/2.0.0").equals(d.getNsURI())) {
					tipGenerated = true;
				}
			}
			assertTrue("the scan yields a generatedEPackageDescriptor for the living tip 2.0.0", tipGenerated);
		} finally {
			System.setProperty("java.class.path", savedClassPath);
		}
	}

	/**
	 * The whole reported journey, driven through the real engines and scanned by the real builder: a generated
	 * brown-field model at 1.0.0 is frozen to 2.0.0 (single project), split into living/legacy/migration, then
	 * frozen again to 3.0.0. The resulting {@code .evolution} must carry EVERY version exactly once and in the
	 * right kind — the two reported defects were a spurious dynamic descriptor for the generated tip (the tip
	 * resolving to two EModels) and an older frozen version vanishing from the legacy bundle.
	 */
	public void testFullGeneratedTwoFreezePipelineRegistersEveryVersionOnceInTheRightKind() throws Exception {
		String base = "org.eclipse.emf.examples";
		Path living = work.resolve(LIVING);
		w(living.resolve("model/extlibrary.ecore"), ecore("extlibrary", "1.0.0"));
		w(living.resolve("model/extlibrary.genmodel"),
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<genmodel:GenModel xmi:version=\"2.0\" "
				+ "xmlns:xmi=\"http://www.omg.org/XMI\" xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\" "
				+ "modelName=\"Extlibrary\">\n  <genPackages prefix=\"Extlibrary\" basePackage=\"" + base
				+ "\" ecorePackage=\"extlibrary.ecore#/\"/>\n</genmodel:GenModel>\n");
		w(living.resolve("src/org/eclipse/emf/examples/extlibrary/Book.java"), "package org.eclipse.emf.examples.extlibrary;\n");
		// This journey takes the DYNAMIC-frozen choice (no frozen genmodel copied into the corpus), so each frozen
		// version is discovered dynamically from its ecore — matching the reported .evolution, and keeping the
		// frozen versions purely dynamic (no generated class to load in this headless scan).
		w(living.resolve(".project"), "<projectDescription><name>" + LIVING + "</name></projectDescription>\n");
		w(living.resolve("META-INF/MANIFEST.MF"), "Manifest-Version: 1.0\nBundle-SymbolicName: " + LIVING + "\n");
		w(living.resolve("plugin.xml"),
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"" + PREFIX + "/1.0.0\" class=\"" + base + ".extlibrary.ExtlibraryPackage\" genModel=\"model/extlibrary.genmodel\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"" + PREFIX + "/1.0.0\" location=\"extlibrary.evolution\"/>\n"
				+ "  </extension>\n</plugin>\n");

		// freeze 1.0.0 -> 2.0.0 (single project): advances the living generated_package + tip nsURI to 2.0.0.
		FreezeAndBumpEngine.run(new FreezeAndBumpSpec().setModelName("EXTLibrary").setNewVersion("2.0.0")
				.setBasePackage(base).setCopierStyle(CopierStyle.REFLECTIVE)
				.setLivingEcore(living.resolve("model/extlibrary.ecore"))
				.setModelDirectory(living.resolve("model")).setOutputDirectory(living.resolve("src"))
				.setPluginXml(living.resolve("plugin.xml")));

		// split (preserve, PDE): frozen 1.0.0 corpus moves to legacy; living keeps the generated tip.
		EModelProjectSpec spec = new EModelProjectSpec().setGroupId(base).setArtifactId(LIVING)
				.setBasePackage(base).setModelName("EXTLibrary").setInitialVersion("1.0.0")
				.setNsUriBase(PREFIX).setHost("").setModelFileBaseName("extlibrary").setLivingProjectName(LIVING);
		Path target = work.resolve("target");
		LegacySplitExtractEngine.extract(living, spec, target,
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true)
						.setPackaging(EModelProjectSpec.PackagingStyle.PDE));
		Path legacy = target.resolve(LEGACY);
		Path migration = target.resolve("org.eclipse.emf.examples.library.migration");

		// freeze 2.0.0 -> 3.0.0 (split-aware): freezes 2.0.0 into legacy, advances the living generated tip to
		// 3.0.0, and registers EVERY frozen version (1.0.0 + 2.0.0) in the legacy bundle.
		FreezeAndBumpEngine.run(new FreezeAndBumpSpec().setModelName("EXTLibrary").setNewVersion("3.0.0")
				.setBasePackage(base).setMigrationBasePackage("org.eclipse.emf.examples.library.migration")
				.setCopierStyle(CopierStyle.REFLECTIVE)
				.setLivingEcore(living.resolve("model/extlibrary.ecore"))
				.setModelDirectory(legacy.resolve("model")).setOutputDirectory(migration.resolve("src"))
				.setPluginXml(living.resolve("plugin.xml"))
				.setLegacyPluginXml(legacy.resolve("plugin.xml"))
				.setMigrationPluginXml(migration.resolve("plugin.xml")));

		// The living tip is registered ONLY as a generated_package at 3.0.0 — no dynamic_package for it.
		String livingXml = new String(Files.readAllBytes(living.resolve("plugin.xml")), StandardCharsets.UTF_8);
		assertTrue("living registers the generated tip at 3.0.0:\n" + livingXml,
				livingXml.contains("point=\"org.eclipse.emf.ecore.generated_package\"") && livingXml.contains(PREFIX + "/3.0.0"));
		assertFalse("the generated tip is NOT also declared as a dynamic_package:\n" + livingXml,
				livingXml.contains("dynamic_package"));

		// The legacy bundle registers BOTH frozen versions (1.0.0 and 2.0.0).
		String legacyXml = new String(Files.readAllBytes(legacy.resolve("plugin.xml")), StandardCharsets.UTF_8);
		assertTrue("legacy registers frozen 1.0.0:\n" + legacyXml, legacyXml.contains("contentTypeIdentifier=\"" + PREFIX + "/1.0.0\""));
		assertTrue("legacy registers frozen 2.0.0:\n" + legacyXml, legacyXml.contains("contentTypeIdentifier=\"" + PREFIX + "/2.0.0\""));

		// The REAL scan agrees: the LEGACY bundle's dynamic descriptors are exactly the two frozen versions
		// {1.0.0, 2.0.0}. The generated tip 3.0.0 lives only in the living bundle (asserted above via plugin.xml,
		// and its generated descriptor is proven by testSplitKeepsTheLivingGeneratedPackage...); it must NOT leak
		// into the legacy dynamic set (a dynamic 3.0.0 there would be the spurious duplicate the fix removed).
		// Only the legacy bundle is scanned here: the living tip ships both its .ecore and a generated_package, so
		// scanning it standalone would try to load the (uncompiled) generated ExtlibraryPackage class — a headless
		// harness limitation, not a product concern (a real generated bundle has the class on its classpath).
		Files.createDirectories(legacy.resolve("bin"));
		List<String> projectNames = Arrays.asList(LEGACY);
		String savedClassPath = System.getProperty("java.class.path");
		try {
			System.setProperty("java.class.path", savedClassPath + java.io.File.pathSeparator + legacy.resolve("bin"));
			List<DynamicEPackageDescriptor> dynamic = new PluginEPackageEvolutionBuilder(projectNames,
					new URISegmentMetadataExtractor(0, 5, 6, "http"), "extlibrary.ecore").buildDynamicEPackageDescriptors();
			boolean d100 = false, d200 = false, d300 = false;
			for (DynamicEPackageDescriptor d : dynamic) {
				if ((PREFIX + "/1.0.0").equals(d.getNsURI())) d100 = true;
				if ((PREFIX + "/2.0.0").equals(d.getNsURI())) d200 = true;
				if ((PREFIX + "/3.0.0").equals(d.getNsURI())) d300 = true;
			}
			assertTrue("the scan discovers a dynamic descriptor for the frozen 1.0.0", d100);
			assertTrue("the scan discovers a dynamic descriptor for the frozen 2.0.0", d200);
			assertFalse("the generated tip 3.0.0 has NO dynamic descriptor in the legacy bundle", d300);
		} finally {
			System.setProperty("java.class.path", savedClassPath);
		}
	}

	/**
	 * The same journey under the GENERATED-frozen choice ({@code frozenGenmodelModelDirectory} set — codegen emits
	 * each frozen version's types into the legacy bundle). Every version, frozen and tip, is registered as a
	 * generated_package, so the real scan yields a generated descriptor for each of {1.0.0, 2.0.0, 3.0.0} — none
	 * as dynamic. The scan reads the genmodel path + declared uri, so it needs no compiled generated classes.
	 */
	public void testGeneratedFrozenPipelineScanYieldsGeneratedDescriptorForEveryVersion() throws Exception {
		String base = "org.eclipse.emf.examples";
		String genmodel = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<genmodel:GenModel xmi:version=\"2.0\" "
				+ "xmlns:xmi=\"http://www.omg.org/XMI\" xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\" "
				+ "modelDirectory=\"/" + LIVING + "/src\" modelName=\"Extlibrary\">\n  <genPackages prefix=\"Extlibrary\" "
				+ "basePackage=\"" + base + "\" ecorePackage=\"extlibrary.ecore#/\"/>\n</genmodel:GenModel>\n";
		Path living = work.resolve(LIVING);
		w(living.resolve("model/extlibrary.ecore"), ecore("extlibrary", "1.0.0"));
		w(living.resolve("model/extlibrary.genmodel"), genmodel);
		w(living.resolve("src/org/eclipse/emf/examples/extlibrary/Book.java"), "package org.eclipse.emf.examples.extlibrary;\n");
		w(living.resolve(".project"), "<projectDescription><name>" + LIVING + "</name></projectDescription>\n");
		w(living.resolve("META-INF/MANIFEST.MF"), "Manifest-Version: 1.0\nBundle-SymbolicName: " + LIVING + "\n");
		w(living.resolve("plugin.xml"),
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"" + PREFIX + "/1.0.0\" class=\"" + base + ".extlibrary.ExtlibraryPackage\" genModel=\"model/extlibrary.genmodel\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"" + PREFIX + "/1.0.0\" location=\"extlibrary.evolution\"/>\n"
				+ "  </extension>\n</plugin>\n");

		FreezeAndBumpEngine.run(new FreezeAndBumpSpec().setModelName("EXTLibrary").setNewVersion("2.0.0")
				.setBasePackage(base).setCopierStyle(CopierStyle.REFLECTIVE)
				.setLivingEcore(living.resolve("model/extlibrary.ecore"))
				.setLivingGenmodel(living.resolve("model/extlibrary.genmodel"))
				.setModelDirectory(living.resolve("model")).setOutputDirectory(living.resolve("src"))
				.setPluginXml(living.resolve("plugin.xml")));

		EModelProjectSpec spec = new EModelProjectSpec().setGroupId(base).setArtifactId(LIVING)
				.setBasePackage(base).setModelName("EXTLibrary").setInitialVersion("1.0.0")
				.setNsUriBase(PREFIX).setHost("").setModelFileBaseName("extlibrary").setLivingProjectName(LIVING);
		Path target = work.resolve("target");
		LegacySplitExtractEngine.extract(living, spec, target,
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true)
						.setPackaging(EModelProjectSpec.PackagingStyle.PDE));
		Path legacy = target.resolve(LEGACY);
		Path migration = target.resolve("org.eclipse.emf.examples.library.migration");

		FreezeAndBumpEngine.run(new FreezeAndBumpSpec().setModelName("EXTLibrary").setNewVersion("3.0.0")
				.setBasePackage(base).setMigrationBasePackage("org.eclipse.emf.examples.library.migration")
				.setCopierStyle(CopierStyle.REFLECTIVE)
				.setLivingEcore(living.resolve("model/extlibrary.ecore"))
				.setLivingGenmodel(living.resolve("model/extlibrary.genmodel"))
				.setModelDirectory(legacy.resolve("model")).setOutputDirectory(migration.resolve("src"))
				.setPluginXml(living.resolve("plugin.xml"))
				.setLegacyPluginXml(legacy.resolve("plugin.xml"))
				.setMigrationPluginXml(migration.resolve("plugin.xml"))
				.setFrozenGenmodelModelDirectory("/" + LEGACY + "/src"));

		// The legacy frozen versions are generated_package (version-stamped class), NOT dynamic_package.
		String legacyXml = new String(Files.readAllBytes(legacy.resolve("plugin.xml")), StandardCharsets.UTF_8);
		assertTrue("legacy 1.0.0 is a generated_package with its version-stamped class:\n" + legacyXml,
				legacyXml.contains("class=\"" + base + ".extlibrary100.ExtlibraryPackage\""));
		assertTrue("legacy 2.0.0 is a generated_package with its version-stamped class:\n" + legacyXml,
				legacyXml.contains("class=\"" + base + ".extlibrary200.ExtlibraryPackage\""));
		assertFalse("no dynamic_package for the generated-frozen versions:\n" + legacyXml, legacyXml.contains("dynamic_package"));

		// The real scan yields a GENERATED descriptor for every version {1.0.0, 2.0.0, 3.0.0}.
		Files.createDirectories(living.resolve("bin"));
		Files.createDirectories(legacy.resolve("bin"));
		List<String> projectNames = Arrays.asList(LIVING, LEGACY);
		String savedClassPath = System.getProperty("java.class.path");
		try {
			System.setProperty("java.class.path", savedClassPath + java.io.File.pathSeparator
					+ living.resolve("bin") + java.io.File.pathSeparator + legacy.resolve("bin"));
			List<GeneratedEPackageDescriptor> generated = new PluginEPackageEvolutionBuilder(projectNames,
					new URISegmentMetadataExtractor(0, 5, 6, "http"), "extlibrary.ecore").buildGeneratedEPackageDescriptors();
			boolean g100 = false, g200 = false, g300 = false;
			for (GeneratedEPackageDescriptor d : generated) {
				if ((PREFIX + "/1.0.0").equals(d.getNsURI())) g100 = true;
				if ((PREFIX + "/2.0.0").equals(d.getNsURI())) g200 = true;
				if ((PREFIX + "/3.0.0").equals(d.getNsURI())) g300 = true;
			}
			assertTrue("the scan yields a generated descriptor for the frozen 1.0.0", g100);
			assertTrue("the scan yields a generated descriptor for the frozen 2.0.0", g200);
			assertTrue("the scan yields a generated descriptor for the living tip 3.0.0", g300);
		} finally {
			System.setProperty("java.class.path", savedClassPath);
		}
	}
}
