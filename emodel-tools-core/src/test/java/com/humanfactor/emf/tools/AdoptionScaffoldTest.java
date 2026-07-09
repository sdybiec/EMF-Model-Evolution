package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AdoptionScaffoldTest {

	@Test
	void rendersABaseCopierMatchingTheScaffoldDefault() {
		// The generated per-step copiers extend Base<Model>VersionCopier by default (MigratorSpec).
		assertEquals("BaseFooVersionCopier", new MigratorSpec().setModelName("Foo").getCopierBaseClass());

		String src = AdoptionScaffold.renderBaseCopier("Foo", "com.acme.model");
		assertTrue(src.contains("package com.acme.model.upgrade;"), "in the <basePackage>.upgrade package");
		assertTrue(src.contains("public abstract class BaseFooVersionCopier extends NameMatchingVersionCopier"),
				"the expected base copier class");
		assertTrue(src.contains("public BaseFooVersionCopier(EModel targetEModel)"), "the ctor");
		assertTrue(src.contains("protected MetadataExtractor getMetadataExtractor()"), "the metadata hook");
	}

	@Test
	void writesTheBaseCopierIdempotently(@TempDir Path root) throws Exception {
		Path out = root.resolve("java");
		Path written = AdoptionScaffold.generateBaseCopier("Foo", "com.acme.model", out, false);
		assertTrue(written != null && Files.isRegularFile(written), "base copier written");
		assertTrue(written.toString().endsWith("com/acme/model/upgrade/BaseFooVersionCopier.java"),
				"at the conventional path");

		// Non-destructive: a second run does not clobber it.
		String before = new String(Files.readAllBytes(written), StandardCharsets.UTF_8);
		assertNull(AdoptionScaffold.generateBaseCopier("Foo", "com.acme.model", out, false),
				"existing file is skipped");
		assertEquals(before, new String(Files.readAllBytes(written), StandardCharsets.UTF_8));
	}
}
