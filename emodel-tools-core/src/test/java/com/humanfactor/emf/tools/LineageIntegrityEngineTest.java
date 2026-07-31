package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.engine.LineageIntegrityEngine;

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
		migratorRaw(root, name, NS + srcVersion, NS + tgtVersion);
	}

	/** An Ecore at {@code versionDir} carrying an arbitrary (e.g. version-free) nsURI. */
	private Path ecoreRaw(Path root, String versionDir, String nsUri) throws IOException {
		Path dir = root.resolve("corpus/acme.com/Widget/" + versionDir);
		Files.createDirectories(dir);
		Path ecore = dir.resolve("widget.ecore");
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"widget\""
				+ " nsURI=\"" + nsUri + "\" nsPrefix=\"widget\"/>\n";
		Files.write(ecore, xml.getBytes(StandardCharsets.UTF_8));
		return ecore;
	}

	private void migratorRaw(Path root, String name, String srcNsUri, String tgtNsUri) throws IOException {
		Path dir = root.resolve("java/com/acme/model/migrator");
		Files.createDirectories(dir);
		String src = "package com.acme.model.migrator;\n"
				+ "class " + name + " {\n"
				+ "  " + name + "() { super(\"" + srcNsUri + "\", \"" + tgtNsUri + "\"); }\n"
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
	void aVersionFreeBaselineNsUriIsExemptWhenDeclared(@TempDir Path root) throws Exception {
		// Strategy A: the baseline keeps its original, version-free nsURI while declared as 1.0.0.
		String baseline = "http://acme.com/Widget";
		ecoreRaw(root, "1.0.0", baseline);
		ecore(root, "2.0.0", "2.0.0"); // http://acme.com/Widget/2.0.0
		migratorRaw(root, "WidgetMigratorV1_0_0", baseline, NS + "2.0.0");

		List<Version> versions = Arrays.asList(Version.parse("1.0.0"), Version.parse("2.0.0"));
		List<Path> ecores = Arrays.asList(
				root.resolve("corpus/acme.com/Widget/1.0.0/widget.ecore"),
				root.resolve("corpus/acme.com/Widget/2.0.0/widget.ecore"));

		// Without an exemption, the version-free baseline nsURI is flagged.
		assertTrue(has(LineageIntegrityEngine.analyze(versions, ecores, "com.acme.model", root.resolve("java")),
				"nsuri-version-mismatch"), "unexempt baseline is flagged");

		// Declaring it as the baseline exempts it; the rest of the lineage still validates → clean.
		LineageIntegrityEngine.Report exempt = LineageIntegrityEngine.analyze(versions, ecores, "com.acme.model",
				root.resolve("java"), baseline);
		assertTrue(exempt.isClean(), "the declared baseline nsURI is exempt from the version-suffix rule");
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
