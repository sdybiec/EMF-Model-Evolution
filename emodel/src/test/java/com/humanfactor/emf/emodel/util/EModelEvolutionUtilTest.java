package com.humanfactor.emf.emodel.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.emf.common.util.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.DynamicResourceDescriptor;

/**
 * {@link EModelEvolutionUtil#toPortableURI(URI, String)} — the URI-rewrite behind the portable
 * re-emit of a {@code <model>.evolution} resource.
 */
class EModelEvolutionUtilTest {

	private static final String PROJECT = "com.acme.model";

	@Test
	void rewritesAJarArchiveUriToPlatformPlugin() {
		URI in = URI.createURI("archive:file:/home/scott/.m2/repository/com/acme/model-1.0.0.jar!/model/foo/1.0.0/foo.ecore");
		assertEquals("platform:/plugin/com.acme.model/model/foo/1.0.0/foo.ecore",
				EModelEvolutionUtil.toPortableURI(in, PROJECT).toString());
	}

	@Test
	void rewritesAnExplodedFileUriByItsModelTail() {
		URI in = URI.createURI("file:/home/scott/git/proj/target/classes/model/foo/1.0.0/foo.ecore");
		assertEquals("platform:/plugin/com.acme.model/model/foo/1.0.0/foo.ecore",
				EModelEvolutionUtil.toPortableURI(in, PROJECT).toString());
	}

	@Test
	void resourceUriDoesNotMistakeAWindowsDriveLetterForAScheme() {
		// The bug: URI.createURI("C:\\...") reads the drive letter as a one-character scheme, so the save
		// builds a java.net.URL with an unknown protocol ("c") and fails on Windows.
		assertEquals(1, URI.createURI("C:\\Users\\scott\\widget.evolution").scheme().length(),
				"createURI misreads the drive letter as a one-character scheme");
		// toResourceURI routes it to createFileURI instead. The exact result is OS-dependent (file:/C:/...
		// on Windows, a relative file URI on this POSIX test host), but the drive letter is never the scheme.
		URI fixed = EModelEvolutionUtil.toResourceURI("C:\\Users\\scott\\widget.evolution");
		assertTrue(fixed.scheme() == null || fixed.scheme().length() > 1, "the drive letter is no longer the scheme");
	}

	@Test
	void resourceUriRoutesAnAbsoluteFilePathThroughFileAndLeavesGenuineUrisAlone() {
		// An OS-absolute path — POSIX (/home/...) or Windows (C:\...), whichever this host produces —
		// becomes a proper file: URI, never a bogus one-char-scheme URI. (createFileURI's absolute/relative
		// determination is OS-dependent, so derive the path from the running OS rather than hard-coding one.)
		String osAbsolute = new java.io.File("widget.evolution").getAbsolutePath();
		assertEquals("file", EModelEvolutionUtil.toResourceURI(osAbsolute).scheme(),
				"an absolute filesystem path becomes a file: URI on any OS");
		// A relative path (no separator/drive) is relative on any OS — the scan-time save target.
		assertNull(EModelEvolutionUtil.toResourceURI("library.evolution").scheme(), "a relative path stays relative");
		// Genuine multi-character-scheme URIs (what ResourceEvolutionSource loads) pass through unchanged.
		for (String genuine : new String[] {
				"platform:/plugin/com.acme.model/model/widget.evolution",
				"file:/home/scott/model/widget.evolution",
				"archive:file:/home/scott/.m2/x.jar!/model/widget.evolution",
				"jar:file:/home/scott/x.jar!/model/widget.evolution" }) {
			assertEquals(genuine, EModelEvolutionUtil.toResourceURI(genuine).toString(),
					"a genuine resource URI is used as-is");
		}
	}

	@Test
	void leavesAnAlreadyPortablePlatformUriUntouched() {
		URI in = URI.createURI("platform:/plugin/com.acme.model/model/library.genmodel");
		assertSame(in, EModelEvolutionUtil.toPortableURI(in, PROJECT));
	}

	@Test
	void leavesAnUnrecognizedUriUntouched() {
		URI in = URI.createURI("http://example.com/whatever");
		assertSame(in, EModelEvolutionUtil.toPortableURI(in, PROJECT));
	}

	@Test
	void fallsBackToAProjectRelativeUriWhenProjectNameIsMissing() {
		URI in = URI.createURI("archive:file:/x/y.jar!/model/foo/1.0.0/foo.ecore");
		assertEquals("model/foo/1.0.0/foo.ecore", EModelEvolutionUtil.toPortableURI(in, null).toString());
		assertEquals("model/foo/1.0.0/foo.ecore", EModelEvolutionUtil.toPortableURI(in, "  ").toString());
	}

	@Test
	void nullUriIsNull() {
		assertNull(EModelEvolutionUtil.toPortableURI(null, PROJECT));
	}

	@Test
	void savesTheEvolutionAsUtf8NotAscii(@TempDir Path dir) throws Exception {
		EModelFactory factory = EModelFactory.eINSTANCE;
		EModelEvolution evolution = factory.createEModelEvolution();
		EModel model = factory.createEModel();
		DynamicResourceDescriptor descriptor = factory.createDynamicResourceDescriptor();
		// A non-ASCII value proves the encoding: under ASCII EMF escapes it to a &#…; character reference and
		// declares encoding="ASCII"; under UTF-8 it is written as literal UTF-8 bytes.
		descriptor.setContentType("café");
		model.setResourceDescriptor(descriptor);
		evolution.getModels().add(model);
		evolution.getResourceDescriptors().add(descriptor);

		File file = dir.resolve("model.evolution").toFile();
		EModelEvolutionUtil.saveEModelEvolution(evolution, file.getAbsolutePath());

		String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
		assertTrue(text.contains("encoding=\"UTF-8\""), "the XMI declaration is UTF-8:\n" + text);
		assertFalse(text.contains("encoding=\"ASCII\""), "not ASCII");
		assertTrue(text.contains("café"), "the non-ASCII value is a literal UTF-8 character, not an escape");
		assertFalse(text.contains("caf&#233;") || text.contains("caf&#xe9;"),
				"the non-ASCII value is not escaped to a numeric character reference");
	}
}
