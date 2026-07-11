package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.EvolutionResourceCheckEngine.Report;

class EvolutionResourceCheckEngineTest {

	private static final String NS = "http://acme.com/Library/";

	/** A stand-in .evolution snapshot: it declares 1.0.0 and 2.0.0 (by their nsURIs) but not 3.0.0. */
	private static Path snapshot(Path dir) throws IOException {
		String text = "<emodel:EModelEvolution xmlns:emodel=\"http://humanfactor.com/eModel/1.0.0\">\n"
				+ "  <descriptor nsURI=\"" + NS + "1.0.0\"/>\n"
				+ "  <descriptor nsURI=\"" + NS + "2.0.0\"/>\n"
				+ "</emodel:EModelEvolution>\n";
		Path file = dir.resolve("library.evolution");
		Files.write(file, text.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static Map<String, String> versions(String... versionList) {
		Map<String, String> map = new LinkedHashMap<String, String>();
		for (String v : versionList) {
			map.put(v, NS + v);
		}
		return map;
	}

	@Test
	void currentSnapshotIsNotStale(@TempDir Path dir) throws Exception {
		Report report = EvolutionResourceCheckEngine.check(snapshot(dir), versions("1.0.0", "2.0.0"));
		assertTrue(report.isPresent());
		assertFalse(report.isStale());
		assertTrue(report.getMissingVersions().isEmpty());
	}

	@Test
	void staleSnapshotReportsTheMissingVersion(@TempDir Path dir) throws Exception {
		Report report = EvolutionResourceCheckEngine.check(snapshot(dir), versions("1.0.0", "2.0.0", "3.0.0"));
		assertTrue(report.isStale());
		assertEquals(1, report.getMissingVersions().size());
		assertTrue(report.getMissingVersions().get(0).startsWith("3.0.0 "));
		assertTrue(report.render().contains("STALE: missing version 3.0.0"));
	}

	@Test
	void absentSnapshotIsNotStale(@TempDir Path dir) throws Exception {
		Report report = EvolutionResourceCheckEngine.check(dir.resolve("none.evolution"), versions("1.0.0"));
		assertFalse(report.isPresent());
		assertFalse(report.isStale(), "an absent snapshot is opt-out, not stale");
		assertTrue(report.render().contains("not present"));
	}

	@Test
	void readsNsUriFromEcore(@TempDir Path dir) throws Exception {
		String ecore = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\"\n"
				+ "    name=\"library\" nsURI=\"" + NS + "2.4.0\" nsPrefix=\"library\"/>\n";
		Path file = dir.resolve("library.ecore");
		Files.write(file, ecore.getBytes(StandardCharsets.UTF_8));
		assertEquals(NS + "2.4.0", EvolutionResourceCheckEngine.readNsUri(file));
	}
}
