package com.humanfactor.emf.emodel.manager.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import com.humanfactor.emf.tools.engine.LineageDocEngine;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.identity.Version;

import junit.framework.TestCase;

/**
 * In-reactor lineage-doc guard: the version lineage documentation generates cleanly from the
 * versioned corpus Ecores and reflects the models ({@code emodel:lineage-doc} run as a build
 * guard). Because the doc is generated, not hand-maintained, it cannot drift; this test proves
 * the generator keeps working over the real corpus and captures the expected deltas.
 */
public class LineageDocGuardTest extends TestCase {

	public void testLineageDocGeneratesAndReflectsTheCorpus() throws Exception {
		Path libraryRoot = locate("test.model/src/main/resources/model/www.humanfactor.com/Library");
		List<Path> orderedEcores = discover(libraryRoot);
		assertTrue("expected several versioned Ecores under " + libraryRoot + ", found " + orderedEcores.size(),
				orderedEcores.size() >= 5);

		String doc = LineageDocEngine.generate("Library", orderedEcores);

		assertTrue("has a Mermaid graph", doc.contains("```mermaid"));
		assertTrue("has a step table", doc.contains("| From → To | Changes | Suggested scenario(s) |"));
		// The terminal step (…-> 2.4.0) is the containment merge + attribute retype.
		assertTrue("captures the pages retype", doc.contains("Book.pages EInt -> EString"));
		assertTrue("captures the containment merge (borrowedBooks removed)", doc.contains("-Library.borrowedBooks"));
		assertTrue("labels a step with its scenario", doc.contains("`containment-restructure`"));
		assertTrue("a step row is present", doc.contains(" → "));
	}

	private static List<Path> discover(Path libraryRoot) throws IOException {
		List<Version> versions = new ArrayList<Version>();
		try (Stream<Path> entries = Files.list(libraryRoot)) {
			for (Path entry : (Iterable<Path>) entries::iterator) {
				if (Files.isRegularFile(entry.resolve("library.ecore"))) {
					try {
						versions.add(Version.parse(entry.getFileName().toString()));
					} catch (ScaffoldException ignored) {
						// not a version directory
					}
				}
			}
		}
		Collections.sort(versions, Comparator.naturalOrder());
		List<Path> ecores = new ArrayList<Path>();
		for (Version version : versions) {
			ecores.add(libraryRoot.resolve(version.toString()).resolve("library.ecore"));
		}
		return ecores;
	}

	private static Path locate(String repoRelative) {
		Path direct = Paths.get(repoRelative);
		if (Files.isDirectory(direct)) {
			return direct;
		}
		Path fromModule = Paths.get("..").resolve(repoRelative);
		if (Files.isDirectory(fromModule)) {
			return fromModule;
		}
		fail("Could not locate " + repoRelative + " (cwd=" + Paths.get("").toAbsolutePath() + ")");
		return null; // unreachable
	}
}
