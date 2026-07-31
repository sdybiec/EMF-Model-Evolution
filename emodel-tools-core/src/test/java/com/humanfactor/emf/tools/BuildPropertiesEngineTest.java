package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.render.BuildPropertiesEngine;

class BuildPropertiesEngineTest {

	private static final String PDE_BUILD_PROPERTIES =
			"source.. = src/\n"
			+ "output.. = bin/\n"
			+ "bin.includes = META-INF/,\\\n"
			+ "               .,\\\n"
			+ "               plugin.xml\n";

	private static Path write(Path file, String content) throws Exception {
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static String read(Path file) throws Exception {
		return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
	}

	@Test
	void addsAMissingModelFolderKeepingTheExistingEntries(@TempDir Path root) throws Exception {
		Path bp = write(root.resolve("build.properties"), PDE_BUILD_PROPERTIES);

		BuildPropertiesEngine.Result result = BuildPropertiesEngine.ensureBinIncludes(bp,
				Collections.singletonList("model/"));

		assertTrue(result.isPresent() && result.isChanged(), "the PDE build.properties was updated");
		assertEquals(Collections.singletonList("model/"), result.getAdded());
		String out = read(bp);
		assertTrue(out.contains("model/"), "the model folder is now shipped");
		// The prior entries and the other properties survive.
		assertTrue(out.contains("META-INF/") && out.contains("plugin.xml"), "existing bin.includes entries kept");
		assertTrue(out.contains("source.. = src/") && out.contains("output.. = bin/"), "other properties untouched");
	}

	@Test
	void isIdempotentAndNormalisesATrailingSlash(@TempDir Path root) throws Exception {
		// A build.properties that already lists model (no trailing slash) and plugin.xml.
		Path bp = write(root.resolve("build.properties"),
				"bin.includes = META-INF/,\\\n               .,\\\n               plugin.xml,\\\n               model\n");

		BuildPropertiesEngine.Result result = BuildPropertiesEngine.ensureBinIncludes(bp,
				Arrays.asList("model/", "plugin.xml"));

		assertFalse(result.isChanged(), "model (already present, slash-insensitive) and plugin.xml are not re-added");
		assertEquals(1, count(read(bp), "model"), "model is listed exactly once");
	}

	@Test
	void noOpWhenBuildPropertiesIsAbsent(@TempDir Path root) throws Exception {
		BuildPropertiesEngine.Result result = BuildPropertiesEngine.ensureBinIncludes(
				root.resolve("build.properties"), Collections.singletonList("model/"));

		assertFalse(result.isPresent(), "a Maven project (no build.properties) is left alone");
		assertFalse(result.isChanged());
		assertFalse(Files.exists(root.resolve("build.properties")), "no build.properties is created");
	}

	@Test
	void createsBinIncludesWhenTheKeyIsAbsent(@TempDir Path root) throws Exception {
		Path bp = write(root.resolve("build.properties"), "source.. = src/\noutput.. = bin/\n");

		BuildPropertiesEngine.Result result = BuildPropertiesEngine.ensureBinIncludes(bp,
				Arrays.asList("model/", "plugin.xml"));

		assertTrue(result.isChanged(), "a bin.includes was added");
		String out = read(bp);
		assertTrue(out.contains("bin.includes = ") && out.contains("model/") && out.contains("plugin.xml"),
				"bin.includes now lists the entries");
		assertTrue(out.contains("source.. = src/"), "the existing properties are preserved");
	}

	private static int count(String haystack, String needle) {
		int n = 0;
		for (int i = haystack.indexOf(needle); i >= 0; i = haystack.indexOf(needle, i + needle.length())) {
			n++;
		}
		return n;
	}
}
