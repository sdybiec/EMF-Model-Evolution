package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.spec.VersionSpec;
import com.humanfactor.emf.tools.scaffold.VersionScaffold;

class VersionScaffoldTest {

	private VersionSpec librarySpec(String version) {
		return new VersionSpec().setModelName("Library").setVersion(version);
	}

	@Test
	void writesEcoreSkeletonAtConventionalPath(@TempDir Path root) throws Exception {
		List<Path> written = VersionScaffold.generate(librarySpec("2.4.0"), root, false);
		assertEquals(1, written.size(), "dynamic version emits the ecore only");

		Path ecore = root.resolve("www.humanfactor.com/Library/2.4.0/library.ecore");
		assertTrue(Files.isRegularFile(ecore), "ecore at <host>/<Model>/<version>/<base>.ecore");

		String src = read(ecore);
		assertTrue(src.contains("nsURI=\"http://www.humanfactor.com/Library/2.4.0\""));
		assertTrue(src.contains("name=\"library240\""), "package name is <model><digits>");
		assertTrue(src.contains("nsPrefix=\"library240\""));
		assertTrue(src.contains("<eClassifiers xsi:type=\"ecore:EClass\" name=\"Library\">"));
		assertTrue(src.contains("EString"), "root class carries a name attribute");
	}

	@Test
	void generatedVersionAlsoWritesGenModel(@TempDir Path root) throws Exception {
		VersionSpec spec = librarySpec("2.4.0")
				.setGenerated(true)
				.setBasePackage("com.humanfactor.emf.emodel.manager.test.model");
		List<Path> written = VersionScaffold.generate(spec, root, false);
		assertEquals(2, written.size(), "generated version emits ecore + genmodel");

		Path genmodel = root.resolve("www.humanfactor.com/Library/2.4.0/library.genmodel");
		assertTrue(Files.isRegularFile(genmodel));
		String src = read(genmodel);
		assertTrue(src.contains("<foreignModel>library.ecore</foreignModel>"));
		assertTrue(src.contains("basePackage=\"com.humanfactor.emf.emodel.manager.test.model\""));
		assertTrue(src.contains("modelName=\"Library\""));
		assertTrue(src.contains("ecoreClass=\"library.ecore#//Library\""), "genClass matches the skeleton root class");
	}

	@Test
	void generatedVersionRequiresBasePackage(@TempDir Path root) {
		assertThrows(ScaffoldException.class,
				() -> VersionScaffold.generate(librarySpec("2.4.0").setGenerated(true), root, false));
	}

	@Test
	void doesNotClobberExistingEcoreUnlessOverwrite(@TempDir Path root) throws Exception {
		VersionSpec spec = librarySpec("1.0.0");
		VersionScaffold.generate(spec, root, false);

		Path ecore = root.resolve("www.humanfactor.com/Library/1.0.0/library.ecore");
		Files.write(ecore, "<!-- hand-edited -->".getBytes(StandardCharsets.UTF_8));

		List<Path> second = VersionScaffold.generate(spec, root, false);
		assertFalse(second.contains(ecore.toAbsolutePath()), "existing ecore not rewritten without overwrite");
		assertEquals("<!-- hand-edited -->", read(ecore));

		VersionScaffold.generate(spec, root, true);
		assertTrue(read(ecore).contains("nsURI="), "overwrite regenerates");
	}

	@Test
	void rejectsMalformedVersion(@TempDir Path root) {
		assertThrows(ScaffoldException.class, () -> VersionScaffold.generate(librarySpec("2.4"), root, false));
	}

	@Test
	void honoursOverrides(@TempDir Path root) throws Exception {
		VersionSpec spec = librarySpec("3.0.0")
				.setNsUriBase("http://example.org/models")
				.setRootClassName("Catalog")
				.setNsPrefix("acme.catalog")
				.setModelFileBaseName("catalog");
		VersionScaffold.generate(spec, root, false);

		Path ecore = root.resolve("example.org/Library/3.0.0/catalog.ecore");
		assertTrue(Files.isRegularFile(ecore), "host derives from nsUriBase, file base is overridden");
		String src = read(ecore);
		assertTrue(src.contains("nsURI=\"http://example.org/models/Library/3.0.0\""));
		assertTrue(src.contains("nsPrefix=\"acme.catalog\""));
		assertTrue(src.contains("name=\"Catalog\""));
	}

	private static String read(Path p) throws IOException {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}
}
