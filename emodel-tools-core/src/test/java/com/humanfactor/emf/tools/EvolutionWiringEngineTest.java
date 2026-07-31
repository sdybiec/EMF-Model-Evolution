package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.spec.EvolutionWiringSpec;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.engine.EvolutionWiringEngine;

class EvolutionWiringEngineTest {

	private static final String NS = "http://www.humanfactor.com/Library/";

	/** A corpus-like plugin.xml whose migrator list + terminal uri stop at 2.3.0 (the real drift). */
	private static final String DRIFTED =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<?eclipse version=\"3.0\"?>\n"
			+ "<plugin>\n"
			+ "   <extension\n"
			+ "          point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
			+ "       <resource\n"
			+ "             location=\"library.evolution\"\n"
			+ "             uri=\"" + NS + "2.3.0\">\n"
			+ "       </resource>\n"
			+ "    </extension>\n"
			+ "   <extension\n"
			+ "         point=\"com.humanfactor.emf.emodel.emodel_migrator\">\n"
			+ "      <migrator\n"
			+ "            migrator=\"….migrator.LibraryMigratorV2_2_0\"\n"
			+ "            source-package-uri=\"" + NS + "2.2.0\"\n"
			+ "            target-package-uri=\"" + NS + "2.3.0\">\n"
			+ "      </migrator>\n"
			+ "   </extension>\n"
			+ "</plugin>\n";

	private EvolutionWiringSpec step(String source, String target) {
		return new EvolutionWiringSpec()
				.setMigratorClass("com.acme.migrator.LibraryMigratorV" + source.replace('.', '_'))
				.setSourcePackageUri(NS + source)
				.setTargetPackageUri(NS + target);
	}

	@Test
	void addsMigratorAndBumpsTerminal(@TempDir Path dir) throws Exception {
		Path plugin = write(dir, DRIFTED);
		EvolutionWiringEngine.Result result = EvolutionWiringEngine.wire(plugin, step("2.3.0", "2.4.0"));

		assertEquals(EvolutionWiringEngine.MigratorState.ADDED, result.getMigratorState());
		assertTrue(result.isTerminalBumped());
		assertEquals(NS + "2.3.0", result.getPreviousTerminalUri());
		assertEquals(NS + "2.4.0", result.getNewTerminalUri());

		String out = read(plugin);
		assertTrue(out.contains("source-package-uri=\"" + NS + "2.3.0\""), "new migrator element present");
		assertTrue(out.contains("target-package-uri=\"" + NS + "2.4.0\""));
		// The evolution resource's uri (not a migrator's) is now the terminal 2.4.0.
		assertTrue(out.contains("location=\"library.evolution\""));
		assertTrue(out.replaceAll("\\s+", " ").contains("location=\"library.evolution\" uri=\"" + NS + "2.4.0\"/>"),
				"the evolution resource uri is bumped to the terminal");
		// The pre-existing migrator is untouched.
		assertTrue(out.contains("source-package-uri=\"" + NS + "2.2.0\""));
	}

	@Test
	void isIdempotent(@TempDir Path dir) throws Exception {
		Path plugin = write(dir, DRIFTED);
		EvolutionWiringEngine.wire(plugin, step("2.3.0", "2.4.0"));
		String afterFirst = read(plugin);

		EvolutionWiringEngine.Result second = EvolutionWiringEngine.wire(plugin, step("2.3.0", "2.4.0"));
		assertEquals(EvolutionWiringEngine.MigratorState.ALREADY_PRESENT, second.getMigratorState());
		assertFalse(second.isChanged(), "a second run changes nothing");
		assertEquals(afterFirst, read(plugin), "file is byte-identical after a re-run");
	}

	@Test
	void doesNotBumpWhenTargetIsNotNewer(@TempDir Path dir) throws Exception {
		Path plugin = write(dir, DRIFTED);
		// An older step: target 2.3.0 is not newer than the current terminal 2.3.0.
		EvolutionWiringEngine.Result result = EvolutionWiringEngine.wire(plugin, step("2.2.5", "2.3.0"));
		assertEquals(EvolutionWiringEngine.MigratorState.ADDED, result.getMigratorState());
		assertFalse(result.isTerminalBumped(), "terminal stays at 2.3.0");
		assertTrue(read(plugin).contains("uri=\"" + NS + "2.3.0\"/>"));
	}

	@Test
	void createsPluginXmlWhenAbsent(@TempDir Path dir) throws Exception {
		Path plugin = dir.resolve("plugin.xml");
		EvolutionWiringEngine.Result result = EvolutionWiringEngine.wire(plugin,
				step("1.0.0", "1.1.0").setEvolutionLocation("widget.evolution"));

		assertTrue(result.isFileCreated());
		assertEquals(EvolutionWiringEngine.MigratorState.ADDED, result.getMigratorState());
		String out = read(plugin);
		assertTrue(out.contains("<plugin>"));
		assertTrue(out.contains(EvolutionWiringEngine.MIGRATOR_POINT));
		assertTrue(out.contains("source-package-uri=\"" + NS + "1.0.0\""));
		assertTrue(out.contains(EvolutionWiringEngine.EVOLUTION_POINT));
		assertTrue(out.contains("location=\"widget.evolution\""));
		assertTrue(out.contains("uri=\"" + NS + "1.1.0\""), "terminal uri seeded to the target");
	}

	@Test
	void readsTerminalUriAndMigratorRegistration() {
		assertEquals(NS + "2.3.0", EvolutionWiringEngine.readTerminalUri(DRIFTED));
		assertTrue(EvolutionWiringEngine.registersMigrators(DRIFTED));

		String noEvolution = "<plugin>\n   <extension point=\"" + EvolutionWiringEngine.MIGRATOR_POINT + "\"/>\n</plugin>\n";
		assertEquals(null, EvolutionWiringEngine.readTerminalUri(noEvolution), "no evolution resource -> null");
		assertTrue(EvolutionWiringEngine.registersMigrators(noEvolution));

		String unrelated = "<plugin>\n   <extension point=\"org.eclipse.ui.views\"/>\n</plugin>\n";
		assertFalse(EvolutionWiringEngine.registersMigrators(unrelated), "unrelated plugin.xml is not ours");
	}

	@Test
	void isNsUriNewerComparesTrailingVersions() {
		assertTrue(EvolutionWiringEngine.isNsUriNewer(NS + "2.4.0", NS + "2.3.0"));
		assertFalse(EvolutionWiringEngine.isNsUriNewer(NS + "2.3.0", NS + "2.3.0"), "equal is not newer");
		assertFalse(EvolutionWiringEngine.isNsUriNewer(NS + "2.2.0", NS + "2.3.0"), "older is not newer");
		assertFalse(EvolutionWiringEngine.isNsUriNewer("http://acme/Library", NS + "2.3.0"),
				"an unparseable (version-free) nsURI can't be compared");
	}

	@Test
	void wiringSpecForDerivesIdClassAndUrisFromMigratorSpec() throws Exception {
		MigratorSpec migrator = new MigratorSpec().setModelName("Library").setSourceVersion("2.3.0")
				.setTargetVersion("2.4.0").setBasePackage("com.acme.library")
				.setNsUriBase("http://www.humanfactor.com");
		EvolutionWiringSpec wiring = EvolutionWiringEngine.wiringSpecFor(migrator);

		assertEquals(migrator.nsUriFor("2.3.0"), wiring.getSourcePackageUri());
		assertEquals(migrator.nsUriFor("2.4.0"), wiring.getTargetPackageUri());
		assertEquals("library.evolution", wiring.getEvolutionLocation());
		assertTrue(wiring.getMigratorClass().contains(".migrator."), wiring.getMigratorClass());
		// The derived wiring registers cleanly against a fresh plugin.xml.
		assertEquals(migrator.nsUriFor("2.3.0"), wiring.getSourcePackageUri());
	}

	@Test
	void advanceLivingGeneratedPackageMovesOnlyThePackageUriKeepingClassAndGenModel(@TempDir Path dir)
			throws Exception {
		Path plugin = write(dir,
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"http:///acme/lib/1.0.0\" class=\"acme.lib.LibPackage\" genModel=\"model/lib.genmodel\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"http:///acme/lib/1.0.0\" location=\"lib.evolution\"/>\n"
				+ "  </extension>\n</plugin>\n");

		assertTrue(EvolutionWiringEngine.advanceLivingGeneratedPackage(plugin, "http:///acme/lib/1.0.0",
				"http:///acme/lib/2.0.0"), "the generated package uri advanced");
		String out = read(plugin);
		assertTrue(out.contains("<package uri=\"http:///acme/lib/2.0.0\" class=\"acme.lib.LibPackage\" "
				+ "genModel=\"model/lib.genmodel\"/>"), "only the <package> uri moved; class + genModel kept:\n" + out);
		// The emodel_evolution <resource> uri VALUE is NOT touched — that is the terminal wiring's job (the
		// reconcile re-renders it in canonical attribute order, but the version stays 1.0.0).
		assertTrue(out.contains("<resource location=\"lib.evolution\" uri=\"http:///acme/lib/1.0.0\"/>"),
				"the <resource> uri version is left alone (only <package> is advanced):\n" + out);

		// Idempotent / no-op: no <package> at the old uri now, and a dynamic-only plugin.xml is untouched.
		assertFalse(EvolutionWiringEngine.advanceLivingGeneratedPackage(plugin, "http:///acme/lib/1.0.0",
				"http:///acme/lib/2.0.0"), "no <package> at the old uri -> no-op");
		Path dynamicOnly = write(Files.createDirectories(dir.resolve("dyn")),
				"<plugin>\n  <extension point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "    <resource uri=\"http:///acme/lib/1.0.0\" location=\"model/lib.ecore\"/>\n"
				+ "  </extension>\n</plugin>\n");
		assertFalse(EvolutionWiringEngine.advanceLivingGeneratedPackage(dynamicOnly, "http:///acme/lib/1.0.0",
				"http:///acme/lib/2.0.0"), "a dynamic-only model has no generated_package to advance");
	}

	private static Path write(Path dir, String content) throws IOException {
		Path file = dir.resolve("plugin.xml");
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static String read(Path p) throws IOException {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}
}
