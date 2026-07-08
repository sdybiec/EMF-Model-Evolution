package com.humanfactor.emf.emodel.manager.test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import junit.framework.TestCase;

/**
 * Drift guard for <code>docs/Library-Evolution-Test-Cases.md</code>: the Library
 * version lineage documented there (&sect;1) must match the <code>&lt;models&gt;</code>
 * declared in <code>test/library.evolution</code>. If a Library version is added or
 * removed, this test fails until both the documentation and the {@link #DOCUMENTED}
 * set below are updated — a cheap reminder to keep the developer docs in sync with
 * the corpus.
 */
public class LibraryEvolutionLineageDocTest extends TestCase {

	/** The Library versions documented in docs/Library-Evolution-Test-Cases.md (&sect;1). */
	private static final Set<String> DOCUMENTED = new TreeSet<String>(Arrays.asList(
			"0.5.0", "0.6.0", "1.0.0", "1.1.0", "2.0.0", "2.1.0", "2.1.5", "2.2.0", "2.3.0", "2.4.0"));

	public void testDocumentedLineageMatchesEvolutionModel() throws Exception {
		Path evolution = locateEvolutionFile();
		String xml = new String(Files.readAllBytes(evolution), StandardCharsets.UTF_8);

		// Each Library EModel version is a top-level <models versionId="X.Y.Z"> element;
		// Person versions live under <packageEvolutions> and are intentionally excluded.
		Set<String> declared = new TreeSet<String>();
		Matcher m = Pattern.compile("<models\\b[^>]*\\bversionId=\"([^\"]+)\"").matcher(xml);
		while (m.find()) {
			declared.add(m.group(1));
		}

		assertEquals("docs/Library-Evolution-Test-Cases.md (section 1) is out of sync with "
				+ evolution + ". Update the doc AND this test's DOCUMENTED set when a Library "
				+ "version is added or removed.", DOCUMENTED, declared);
	}

	private static Path locateEvolutionFile() {
		Path[] candidates = {
				Paths.get("library.evolution"),         // cwd = the test module (Surefire default)
				Paths.get("test", "library.evolution"), // cwd = repo root
		};
		for (Path candidate : candidates) {
			if (Files.isRegularFile(candidate)) {
				return candidate;
			}
		}
		fail("Could not locate library.evolution (looked in " + Arrays.toString(candidates)
				+ "; cwd=" + Paths.get("").toAbsolutePath() + ")");
		return null; // unreachable
	}
}
