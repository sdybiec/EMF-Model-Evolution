package com.humanfactor.emf.tools;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;

/**
 * Checks whether a committed {@code <model>.evolution} resource is <b>current</b> with the model's
 * authored lineage. Read-mode ({@code ResourceEvolutionSource}) upgrades against whatever the
 * {@code .evolution} snapshot declares, so a snapshot that predates a version bump would silently
 * upgrade against a stale lineage — this catches that at build time.
 * <p>
 * The check is file-based and dependency-free: a version is "known" to the snapshot iff its package
 * nsURI appears in the serialized resource (nsURIs are unique and always present in the XMI). It
 * reports each authored version whose nsURI is absent. An absent {@code .evolution} file is not
 * flagged as stale — read-mode is opt-in, so only a present-but-outdated snapshot is a problem; the
 * caller decides whether absence matters.
 */
public final class EvolutionResourceCheckEngine {

	private EvolutionResourceCheckEngine() {
	}

	/** The result of checking a {@code .evolution} snapshot against the authored versions. */
	public static final class Report {
		private final Path evolutionFile;
		private final boolean present;
		private final List<String> missingVersions;

		Report(Path evolutionFile, boolean present, List<String> missingVersions) {
			this.evolutionFile = evolutionFile;
			this.present = present;
			this.missingVersions = missingVersions;
		}

		/** Whether the {@code .evolution} file exists. */
		public boolean isPresent() {
			return present;
		}

		/** Whether the snapshot is present but missing at least one authored version. */
		public boolean isStale() {
			return present && !missingVersions.isEmpty();
		}

		/** Authored versions absent from the snapshot, as {@code "version (nsURI)"} strings. */
		public List<String> getMissingVersions() {
			return missingVersions;
		}

		public String render() {
			StringBuilder sb = new StringBuilder();
			sb.append("Evolution resource: ").append(evolutionFile).append('\n');
			if (!present) {
				sb.append("  not present (read-mode is opt-in — no snapshot to check).\n");
				return sb.toString();
			}
			if (missingVersions.isEmpty()) {
				sb.append("  current — every authored version is in the snapshot.\n");
				return sb.toString();
			}
			for (String missing : missingVersions) {
				sb.append("  STALE: missing version ").append(missing).append('\n');
			}
			sb.append("Regenerate it (the facade's writeEvolutionResource / emodel:write-evolution) or read-mode\n");
			sb.append("will upgrade against a stale lineage. See docs/EModel-Migration-Memory.md and the SE tutorial.\n");
			return sb.toString();
		}
	}

	/**
	 * Checks {@code evolutionFile} against {@code versionToNsUri} (an authored version → its package
	 * nsURI, iteration order preserved for stable output). A version whose nsURI is not found in the
	 * serialized snapshot is reported as missing.
	 */
	public static Report check(Path evolutionFile, Map<String, String> versionToNsUri) throws IOException {
		if (evolutionFile == null || !Files.isRegularFile(evolutionFile)) {
			return new Report(evolutionFile, false, new ArrayList<String>());
		}
		String text = new String(Files.readAllBytes(evolutionFile), StandardCharsets.UTF_8);
		List<String> missing = new ArrayList<String>();
		for (Map.Entry<String, String> entry : versionToNsUri.entrySet()) {
			String nsUri = entry.getValue();
			if (nsUri != null && !nsUri.trim().isEmpty() && !text.contains(nsUri)) {
				missing.add(entry.getKey() + " (" + nsUri + ")");
			}
		}
		return new Report(evolutionFile, true, missing);
	}

	/** The root package nsURI of an Ecore, for building the authored version → nsURI map. */
	public static String readNsUri(Path ecore) throws ScaffoldException, IOException {
		if (!Files.isRegularFile(ecore)) {
			throw new ScaffoldException("ecore not found: " + ecore);
		}
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(true);
			Element root = factory.newDocumentBuilder()
					.parse(new ByteArrayInputStream(Files.readAllBytes(ecore))).getDocumentElement();
			return root.getAttribute("nsURI");
		} catch (IOException e) {
			throw e;
		} catch (Exception e) {
			throw new ScaffoldException("could not parse ecore " + ecore + ": " + e.getMessage());
		}
	}
}
