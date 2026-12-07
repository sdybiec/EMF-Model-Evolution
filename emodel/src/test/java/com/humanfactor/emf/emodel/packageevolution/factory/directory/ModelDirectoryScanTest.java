package com.humanfactor.emf.emodel.packageevolution.factory.directory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.eclipse.emf.common.util.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The directory scan behind the directory-based evolution builders: a directory on the file system is scanned
 * whether or not Eclipse is running, so an OSGi application can keep its models in a {@code file:} folder, not only
 * in a {@code platform:/plugin} one.
 */
class ModelDirectoryScanTest {

	private static final String[] ECORE = { "library.ecore" };

	@TempDir
	Path temp;

	@Test
	void aFileDirectoryIsScannedWithOrWithoutEclipse() throws IOException {
		Path models = lineage(temp.resolve("models"), "1.0.0", "1.1.0", "2.0.0");
		DynamicEPackageEvolutionBuilder builder = new DynamicEPackageEvolutionBuilder(
				URI.createFileURI(models.toString()), ECORE);
		List<String> expected = names(models, "1.0.0", "1.1.0", "2.0.0");
		assertEquals(expected, sorted(builder.scanForFiles(ECORE, false)), "outside Eclipse");
		assertEquals(expected, sorted(builder.scanForFiles(ECORE, true)), "inside a running Eclipse");
	}

	@Test
	void aDirectoryThatIsNotThereGivesNoFilesAndDoesNotThrow() {
		for (URI missing : new URI[] { URI.createFileURI(temp.resolve("absent").toString()),
				URI.createURI("platform:/resource/no.such.project/models"),
				URI.createURI("http://example.com/models") }) {
			DynamicEPackageEvolutionBuilder builder = new DynamicEPackageEvolutionBuilder(missing, ECORE);
			assertTrue(builder.scanForFiles(ECORE, false).isEmpty(), missing.toString());
			assertTrue(builder.scanForFiles(ECORE, true).isEmpty(), missing.toString());
		}
	}

	private static Path lineage(Path root, String... versions) throws IOException {
		for (String version : versions) {
			Path dir = Files.createDirectories(root.resolve("http/www.example.com/Library").resolve(version));
			Files.write(dir.resolve("library.ecore"), new byte[0]);
			Files.write(dir.resolve("library.genmodel"), new byte[0]);
		}
		return root;
	}

	private static List<String> names(Path root, String... versions) {
		List<String> names = new ArrayList<String>();
		for (String version : versions) {
			names.add(URI.createFileURI(root.resolve("http/www.example.com/Library").resolve(version)
					.resolve("library.ecore").toAbsolutePath().toString()).toString());
		}
		Collections.sort(names);
		return names;
	}

	private static List<String> sorted(List<URI> uris) {
		List<String> names = new ArrayList<String>();
		for (URI uri : uris) {
			names.add(uri.toString());
		}
		Collections.sort(names);
		return names;
	}
}
