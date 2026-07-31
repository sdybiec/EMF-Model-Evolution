package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.project.ModelDiscovery;

class ModelDiscoveryTest {

	private void ecore(Path dir) throws Exception {
		Files.createDirectories(dir);
		Files.write(dir.resolve("widget.ecore"), "<ecore/>".getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void findsVersionsAscendingAndSkipsNonVersionDirs(@TempDir Path modelDir) throws Exception {
		Path base = modelDir.resolve("acme.com/Widget");
		ecore(base.resolve("2.0.0"));
		ecore(base.resolve("1.0.0"));
		ecore(base.resolve("1.1.0"));
		Files.createDirectories(base.resolve("notes")); // not a version

		List<String> versions = ModelDiscovery.findVersions(modelDir, "acme.com", "Widget");
		assertEquals(List.of("1.0.0", "1.1.0", "2.0.0"), versions, "versions sorted, non-version dirs skipped");

		assertNotNull(ModelDiscovery.findVersionEcore(modelDir, "acme.com", "Widget", "1.1.0", "widget"));
		assertNull(ModelDiscovery.findVersionEcore(modelDir, "acme.com", "Widget", "9.9.9", "widget"));
	}

	@Test
	void noVersionsForAnUnknownModel(@TempDir Path modelDir) throws Exception {
		assertTrue(ModelDiscovery.findVersions(modelDir, "acme.com", "Nope").isEmpty());
	}

	@Test
	void detectsPreAdoptionFlatModel(@TempDir Path modelDir) throws Exception {
		// A flat model/foo.ecore with no versioned layout -> pre-adoption.
		ecore(modelDir);
		assertTrue(ModelDiscovery.looksPreAdoption(modelDir));
	}

	@Test
	void versionedLayoutIsNotPreAdoption(@TempDir Path modelDir) throws Exception {
		ecore(modelDir.resolve("acme.com/Widget/1.0.0"));
		assertFalse(ModelDiscovery.looksPreAdoption(modelDir), "already has a versioned layout");
	}
}
