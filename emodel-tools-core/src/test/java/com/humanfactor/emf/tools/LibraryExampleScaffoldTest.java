package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.scaffold.LibraryExampleScaffold;

/**
 * Structure test for {@link LibraryExampleScaffold}: it projects the schema half of the {@code test.model}
 * corpus into an example's {@code model/} tree and the chosen {@code gutenberg} goldens into {@code
 * instances/}. This asserts the shape of that projection against the real in-repo corpus, so it fails if the
 * corpus layout drifts from what the two Library examples are built on. (Compiling + running the upgrade is
 * the Phase&nbsp;6 acceptance harness's job.)
 */
class LibraryExampleScaffoldTest {

	/** The in-repo corpus {@code model} directory (contains {@code www.humanfactor.com/…}). */
	private static Path corpusModelRoot() {
		// emodel-tools-core tests run with CWD = the module dir, so the sibling corpus is ../test.model/…;
		// fall back to a repo-root-relative path in case the test is driven from the reactor root.
		Path sibling = Paths.get("..", "test.model", "src", "main", "resources", "model");
		if (Files.isDirectory(sibling)) {
			return sibling;
		}
		return Paths.get("test.model", "src", "main", "resources", "model");
	}

	@Test
	void projectsTheSchemaHalfPreservingTheCorpusLayout(@TempDir Path root) throws Exception {
		Path corpus = corpusModelRoot();
		assumeTrue(Files.isDirectory(corpus), "in-repo test.model corpus is available");

		Path modelDir = root.resolve("library-example/model");
		java.util.List<Path> written = new java.util.ArrayList<Path>();

		// Dynamic flavour: .ecore only, no genmodels.
		List<Path> ecoreOnly = LibraryExampleScaffold.projectSchema(corpus, modelDir, false, written);
		List<String> ecoreNames = names(ecoreOnly);
		assertFalse(ecoreOnly.isEmpty(), "schema files were copied");
		assertTrue(ecoreNames.stream().allMatch(n -> n.endsWith(".ecore")),
				"the dynamic flavour copies only .ecore (got " + ecoreNames + ")");

		// The Library lineage schemas land under the preserved <host>/<segment>/<version>/ layout, and the
		// instance-only 2.3.0 contributes no schema.
		Path libV050 = modelDir.resolve("www.humanfactor.com/Library/0.5.0/library.ecore");
		Path libTip = modelDir.resolve("www.humanfactor.com/Library/2.4.0/library.ecore");
		assertTrue(Files.isRegularFile(libV050), "0.5.0 schema copied to the versioned slot");
		assertTrue(Files.isRegularFile(libTip), "2.4.0 tip schema copied to the versioned slot");
		assertFalse(Files.exists(modelDir.resolve("www.humanfactor.com/Library/2.3.0/library.ecore")),
				"instance-only 2.3.0 has no schema to copy");
		// The sibling Person schema is projected too (the corpus is not a single lineage).
		assertTrue(Files.isRegularFile(modelDir.resolve("www.humanfactor.com/Person/1.1.0/person.ecore")),
				"the Person schema is projected alongside the Library lineage");

		// Corpus identity is preserved verbatim.
		String v050 = read(libV050);
		assertTrue(v050.contains("nsURI=\"http://www.humanfactor.com/Library/0.5.0\""),
				"the copied schema keeps the corpus nsURI");
		assertTrue(v050.contains("name=\"library050\""), "the copied schema keeps the versioned EPackage name");
	}

	@Test
	void generatedFlavourAlsoCopiesGenmodels(@TempDir Path root) throws Exception {
		Path corpus = corpusModelRoot();
		assumeTrue(Files.isDirectory(corpus), "in-repo test.model corpus is available");

		Path modelDir = root.resolve("library-generated/model");
		java.util.List<Path> written = new java.util.ArrayList<Path>();
		LibraryExampleScaffold.projectSchema(corpus, modelDir, true, written);

		// Each discovered schema version has BOTH an .ecore and a .genmodel (the generated flavour needs them).
		List<String> schemaVersions = LibraryExampleScaffold.discoverSchemaVersions(corpus);
		assertTrue(schemaVersions.contains("0.5.0") && schemaVersions.contains("2.4.0"),
				"discovered the lineage endpoints: " + schemaVersions);
		assertFalse(schemaVersions.contains("2.3.0"), "instance-only 2.3.0 is not a schema version");
		for (String v : schemaVersions) {
			Path dir = modelDir.resolve("www.humanfactor.com/Library/" + v);
			assertTrue(Files.isRegularFile(dir.resolve("library.ecore")), v + " ecore copied");
			assertTrue(Files.isRegularFile(dir.resolve("library.genmodel")), v + " genmodel copied");
		}
	}

	@Test
	void copiesTheSelectedGutenbergGoldens(@TempDir Path root) throws Exception {
		Path corpus = corpusModelRoot();
		assumeTrue(Files.isDirectory(corpus), "in-repo test.model corpus is available");

		Path instancesDir = root.resolve("library-example/instances");
		java.util.List<Path> written = new java.util.ArrayList<Path>();
		List<Path> instances = LibraryExampleScaffold.copyDemoInstances(corpus, instancesDir,
				LibraryExampleScaffold.DEMO_INSTANCE_VERSIONS, written);

		assertEquals(2, instances.size(), "two demo goldens copied");
		Path oldest = instancesDir.resolve("gutenberg-0.5.0.library");
		Path mid = instancesDir.resolve("gutenberg-2.1.0.library");
		assertTrue(Files.isRegularFile(oldest), "the 0.5.0 golden (full-chain upgrade input) was copied");
		assertTrue(Files.isRegularFile(mid), "the 2.1.0 golden (batch input) was copied");
		assertTrue(Files.size(oldest) > 1_000_000L, "the golden is the real ~4MB corpus instance, not a stub");
	}

	private static List<String> names(List<Path> paths) {
		return paths.stream().map(p -> p.getFileName().toString()).collect(Collectors.toList());
	}

	private static String read(Path p) throws IOException {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}

	@SuppressWarnings("unused")
	private static List<Path> filesUnder(Path dir, String suffix) throws IOException {
		if (!Files.isDirectory(dir)) {
			return List.of();
		}
		try (Stream<Path> s = Files.walk(dir)) {
			return s.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(suffix))
					.collect(Collectors.toList());
		}
	}
}
