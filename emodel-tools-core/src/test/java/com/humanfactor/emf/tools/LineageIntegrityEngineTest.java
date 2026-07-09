package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LineageIntegrityEngineTest {

	private static final String NS = "http://acme.com/Widget/";

	private Path root;

	private Path ecore(Path root, String versionDir, String nsUriVersion) throws IOException {
		Path dir = root.resolve("corpus/acme.com/Widget/" + versionDir);
		Files.createDirectories(dir);
		Path ecore = dir.resolve("widget.ecore");
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"widget\""
				+ " nsURI=\"" + NS + nsUriVersion + "\" nsPrefix=\"widget\"/>\n";
		Files.write(ecore, xml.getBytes(StandardCharsets.UTF_8));
		return ecore;
	}

	private void migrator(Path root, String name, String srcVersion, String tgtVersion) throws IOException {
		Path dir = root.resolve("java/com/acme/model/migrator");
		Files.createDirectories(dir);
		String src = "package com.acme.model.migrator;\n"
				+ "class " + name + " {\n"
				+ "  " + name + "() { super(\"" + NS + srcVersion + "\", \"" + NS + tgtVersion + "\"); }\n"
				+ "}\n";
		Files.write(dir.resolve(name + ".java"), src.getBytes(StandardCharsets.UTF_8));
	}

	private LineageIntegrityEngine.Report analyze(Path root, String... versionDirs) throws Exception {
		List<Version> versions = new ArrayList<Version>();
		List<Path> ecores = new ArrayList<Path>();
		for (String v : versionDirs) {
			versions.add(Version.parse(v));
			ecores.add(root.resolve("corpus/acme.com/Widget/" + v + "/widget.ecore"));
		}
		return LineageIntegrityEngine.analyze(versions, ecores, "com.acme.model", root.resolve("java"));
	}

	private boolean has(LineageIntegrityEngine.Report r, String category) {
		for (LineageIntegrityEngine.Violation v : r.getViolations()) {
			if (v.getCategory().equals(category)) {
				return true;
			}
		}
		return false;
	}

	@Test
	void aCleanLinearChainHasNoViolations(@TempDir Path root) throws Exception {
		ecore(root, "1.0.0", "1.0.0");
		ecore(root, "1.1.0", "1.1.0");
		ecore(root, "2.0.0", "2.0.0");
		migrator(root, "WidgetMigratorV1_0_0", "1.0.0", "1.1.0");
		migrator(root, "WidgetMigratorV1_1_0", "1.1.0", "2.0.0");

		LineageIntegrityEngine.Report r = analyze(root, "1.0.0", "1.1.0", "2.0.0");
		assertTrue(r.isClean(), "a well-formed chain is clean");
		assertEquals(3, r.getVersionCount());
		assertEquals(2, r.getStepCount());
	}

	@Test
	void flagsMultipleTerminalsWhenAStepIsMissing(@TempDir Path root) throws Exception {
		ecore(root, "1.0.0", "1.0.0");
		ecore(root, "1.1.0", "1.1.0");
		ecore(root, "2.0.0", "2.0.0");
		migrator(root, "WidgetMigratorV1_0_0", "1.0.0", "1.1.0"); // no 1.1.0 -> 2.0.0

		LineageIntegrityEngine.Report r = analyze(root, "1.0.0", "1.1.0", "2.0.0");
		assertFalse(r.isClean());
		assertTrue(has(r, "multiple-terminals"), "1.1.0 and 2.0.0 are both terminal");
	}

	@Test
	void flagsANonIncreasingStep(@TempDir Path root) throws Exception {
		ecore(root, "1.0.0", "1.0.0");
		ecore(root, "2.0.0", "2.0.0");
		migrator(root, "WidgetMigratorV2_0_0", "2.0.0", "1.0.0"); // backwards

		LineageIntegrityEngine.Report r = analyze(root, "1.0.0", "2.0.0");
		assertTrue(has(r, "non-increasing-step"));
	}

	@Test
	void flagsAnOrphanMigratorReferencingAnUnknownVersion(@TempDir Path root) throws Exception {
		ecore(root, "1.0.0", "1.0.0");
		ecore(root, "1.1.0", "1.1.0");
		migrator(root, "WidgetMigratorV1_0_0", "1.0.0", "9.9.9"); // target not a lineage version

		LineageIntegrityEngine.Report r = analyze(root, "1.0.0", "1.1.0");
		assertTrue(has(r, "orphan-migrator"));
	}

	@Test
	void flagsAnNsUriThatDoesNotDeclareItsVersion(@TempDir Path root) throws Exception {
		ecore(root, "1.0.0", "1.0.0");
		ecore(root, "2.0.0", "9.9.9"); // dir says 2.0.0 but nsURI says 9.9.9
		migrator(root, "WidgetMigratorV1_0_0", "1.0.0", "2.0.0");

		LineageIntegrityEngine.Report r = analyze(root, "1.0.0", "2.0.0");
		assertTrue(has(r, "nsuri-version-mismatch"));
	}
}
