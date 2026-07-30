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
import com.humanfactor.emf.tools.EModelProjectSpec;
import com.humanfactor.emf.tools.LegacySplitExtractEngine;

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
}
