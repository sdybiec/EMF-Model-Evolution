package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.engine.EvolutionResourceCheckEngine.Report;
import com.humanfactor.emf.tools.engine.EvolutionResourceCheckEngine;

class EvolutionResourceCheckEngineTest {

	private static final String NS = "http://acme.com/Library/";

	/** A stand-in .evolution snapshot: it declares 1.0.0 and 2.0.0 (by their nsURIs) but not 3.0.0. */
	private static Path snapshot(Path dir) throws IOException {
		String text = "<emodel:EModelEvolution xmlns:emodel=\"http://humanfactor.com/eModel/1.0.0\">\n"
				+ "  <descriptor nsURI=\"" + NS + "1.0.0\"/>\n"
				+ "  <descriptor nsURI=\"" + NS + "2.0.0\"/>\n"
				+ "</emodel:EModelEvolution>\n";
		Path file = dir.resolve("library.evolution");
		Files.write(file, text.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	/** A snapshot declaring the given versioned nsURIs and (optionally) content-handler patterns. */
	private static Path snapshot(Path dir, String[] versions, String[] handlerPatterns) throws IOException {
		StringBuilder sb = new StringBuilder("<emodel:EModelEvolution xmlns:emodel=\"http://x/\">\n");
		for (String pattern : handlerPatterns) {
			sb.append("  <contentHandlers nsURIPattern=\"").append(pattern).append("\"/>\n");
		}
		for (String v : versions) {
			sb.append("  <descriptor nsURI=\"").append(NS).append(v).append("\"/>\n");
		}
		sb.append("</emodel:EModelEvolution>\n");
		Path file = dir.resolve("library.evolution");
		Files.write(file, sb.toString().getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static Map<String, String> versions(String... versionList) {
		Map<String, String> map = new LinkedHashMap<String, String>();
		for (String v : versionList) {
			map.put(v, NS + v);
		}
		return map;
	}

	@Test
	void currentSnapshotIsNotStale(@TempDir Path dir) throws Exception {
		Report report = EvolutionResourceCheckEngine.check(snapshot(dir), versions("1.0.0", "2.0.0"));
		assertTrue(report.isPresent());
		assertFalse(report.isStale());
		assertTrue(report.getMissingVersions().isEmpty());
	}

	@Test
	void staleSnapshotReportsTheMissingVersion(@TempDir Path dir) throws Exception {
		Report report = EvolutionResourceCheckEngine.check(snapshot(dir), versions("1.0.0", "2.0.0", "3.0.0"));
		assertTrue(report.isStale());
		assertEquals(1, report.getMissingVersions().size());
		assertTrue(report.getMissingVersions().get(0).startsWith("3.0.0 "));
		assertTrue(report.render().contains("STALE: missing version 3.0.0"));
	}

	@Test
	void orphanVersionInTheSnapshotIsStructuralDrift(@TempDir Path dir) throws Exception {
		// The snapshot declares 1.0.0, 2.0.0, 3.0.0 but only 1.0.0/2.0.0 exist on disk -> 3.0.0 is an orphan.
		Path snap = snapshot(dir, new String[] { "1.0.0", "2.0.0", "3.0.0" }, new String[0]);
		Report report = EvolutionResourceCheckEngine.check(snap, versions("1.0.0", "2.0.0"));
		assertFalse(report.isStale(), "nothing is missing from the snapshot");
		assertTrue(report.hasStructuralDrift(), "but an orphan is structural drift");
		assertEquals(1, report.getOrphanVersions().size());
		assertTrue(report.getOrphanVersions().get(0).startsWith("3.0.0 "));
		assertTrue(report.render().contains("ORPHAN: snapshot declares version 3.0.0"));
	}

	@Test
	void danglingContentHandlerIsOverlayDrift(@TempDir Path dir) throws Exception {
		// One handler matches the live nsURIs; the other targets a prefix that appears nowhere.
		String live = "http://acme\\.com/Library/\\d+\\.\\d+\\.\\d+$";
		String dead = "http://acme\\.com/Removed/\\d+\\.\\d+\\.\\d+$";
		Path snap = snapshot(dir, new String[] { "1.0.0", "2.0.0" }, new String[] { live, dead });
		Report report = EvolutionResourceCheckEngine.check(snap, versions("1.0.0", "2.0.0"));
		assertFalse(report.hasStructuralDrift(), "the lineage itself is in sync");
		assertTrue(report.hasOverlayDrift(), "but the dead handler references nonexistent nsURIs");
		assertEquals(1, report.getDanglingHandlers().size());
		assertEquals(dead, report.getDanglingHandlers().get(0));
		assertTrue(report.render().contains("DANGLING: content handler pattern " + dead));
	}

	@Test
	void aCleanTwoWaySnapshotReportsNoDrift(@TempDir Path dir) throws Exception {
		String live = "http://acme\\.com/Library/\\d+\\.\\d+\\.\\d+$";
		Path snap = snapshot(dir, new String[] { "1.0.0", "2.0.0" }, new String[] { live });
		Report report = EvolutionResourceCheckEngine.check(snap, versions("1.0.0", "2.0.0"));
		assertFalse(report.hasStructuralDrift());
		assertFalse(report.hasOverlayDrift());
		assertTrue(report.render().contains("current"));
	}

	private static final String PKG = "com.acme.model.migrator";

	/** A snapshot wiring the given migrator simple names (as {@code PKG.<name>} FQNs). */
	private static Path snapshotWithMigrators(Path dir, String... migratorSimpleNames) throws IOException {
		StringBuilder sb = new StringBuilder("<emodel:EModelEvolution xmlns:emodel=\"http://x/\">\n");
		sb.append("  <descriptor nsURI=\"").append(NS).append("1.0.0\"/>\n");
		sb.append("  <descriptor nsURI=\"").append(NS).append("2.0.0\"/>\n");
		for (String name : migratorSimpleNames) {
			sb.append("  <models><migrator migratorClassName=\"").append(PKG).append('.').append(name)
					.append("\"/></models>\n");
		}
		sb.append("</emodel:EModelEvolution>\n");
		Path file = dir.resolve("library.evolution");
		Files.write(file, sb.toString().getBytes(StandardCharsets.UTF_8));
		return file;
	}

	/** Writes a concrete migrator source (with the {@code super("src","tgt")} edge) under the package. */
	private static void writeMigrator(Path sourceRoot, String simpleName) throws IOException {
		Path dir = sourceRoot.resolve(PKG.replace('.', '/'));
		Files.createDirectories(dir);
		String src = "package " + PKG + ";\n"
				+ "public class " + simpleName + " {\n"
				+ "  public " + simpleName + "() { super(\"" + NS + "1.0.0\", \"" + NS + "2.0.0\"); }\n"
				+ "}\n";
		Files.write(dir.resolve(simpleName + ".java"), src.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void aMigratorOnDiskNotWiredIsStructuralDrift(@TempDir Path dir) throws Exception {
		Path src = dir.resolve("src");
		writeMigrator(src, "LibraryMigratorV1_0_0"); // wired
		writeMigrator(src, "LibraryMigratorV1_1_0"); // NOT wired -> missing
		Path snap = snapshotWithMigrators(dir, "LibraryMigratorV1_0_0");
		Report report = EvolutionResourceCheckEngine.check(snap, versions("1.0.0", "2.0.0"), src);
		assertTrue(report.hasStructuralDrift());
		assertEquals(1, report.getMissingMigrators().size());
		assertEquals("LibraryMigratorV1_1_0", report.getMissingMigrators().get(0));
		assertTrue(report.render().contains("STALE: migrator LibraryMigratorV1_1_0"));
	}

	@Test
	void aWiredMigratorWithNoSourceIsAnOrphan(@TempDir Path dir) throws Exception {
		Path src = dir.resolve("src");
		writeMigrator(src, "LibraryMigratorV1_0_0"); // exists
		Path snap = snapshotWithMigrators(dir, "LibraryMigratorV1_0_0", "LibraryMigratorGone");
		Report report = EvolutionResourceCheckEngine.check(snap, versions("1.0.0", "2.0.0"), src);
		assertTrue(report.hasStructuralDrift());
		assertEquals(1, report.getOrphanMigrators().size());
		assertTrue(report.getOrphanMigrators().get(0).endsWith("LibraryMigratorGone"));
		assertTrue(report.render().contains("ORPHAN: snapshot wires migrator"));
	}

	@Test
	void migratorDriftIsSkippedWhenTheSourceRootDoesNotLocateThePackage(@TempDir Path dir) throws Exception {
		// A source root that does not contain the migrator package must not flag every wired migrator.
		Path emptyRoot = dir.resolve("elsewhere");
		Files.createDirectories(emptyRoot);
		Path snap = snapshotWithMigrators(dir, "LibraryMigratorV1_0_0", "LibraryMigratorV1_1_0");
		Report report = EvolutionResourceCheckEngine.check(snap, versions("1.0.0", "2.0.0"), emptyRoot);
		assertFalse(report.hasStructuralDrift(), "no false positives when the root doesn't locate migrators");
		assertTrue(report.getOrphanMigrators().isEmpty());
		assertTrue(report.getMissingMigrators().isEmpty());
	}

	@Test
	void absentSnapshotIsNotStale(@TempDir Path dir) throws Exception {
		Report report = EvolutionResourceCheckEngine.check(dir.resolve("none.evolution"), versions("1.0.0"));
		assertFalse(report.isPresent());
		assertFalse(report.isStale(), "an absent snapshot is opt-out, not stale");
		assertTrue(report.render().contains("not present"));
	}

	@Test
	void readsNsUriFromEcore(@TempDir Path dir) throws Exception {
		String ecore = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\"\n"
				+ "    name=\"library\" nsURI=\"" + NS + "2.4.0\" nsPrefix=\"library\"/>\n";
		Path file = dir.resolve("library.ecore");
		Files.write(file, ecore.getBytes(StandardCharsets.UTF_8));
		assertEquals(NS + "2.4.0", EvolutionResourceCheckEngine.readNsUri(file));
	}
}
