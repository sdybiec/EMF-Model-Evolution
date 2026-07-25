package com.humanfactor.emf.tools;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Checks a committed {@code <model>.evolution} snapshot against the model's authored reality, in
 * <b>both</b> directions (the drift semantics of {@code docs/EModel-Evolution-Authority-Design.md} §6).
 * Read-mode ({@code ResourceEvolutionSource}) upgrades against whatever the snapshot declares, so a
 * snapshot that disagrees with the on-disk lineage silently upgrades against the wrong graph — this
 * catches that at build time. It is file-based and dependency-free (no runtime, no EMF): it reasons
 * about the serialized XMI text plus the versioned Ecores on disk.
 *
 * <p>Three kinds of drift are reported:
 * <ul>
 * <li><b>Structural — missing</b>: an on-disk authored version whose package nsURI is absent from the
 * snapshot (the snapshot is stale — it predates a version). <em>Metadata wins: regenerate.</em></li>
 * <li><b>Structural — orphan</b>: a versioned package nsURI the snapshot declares for this model that
 * has no corresponding on-disk Ecore (the snapshot references a removed version). <em>Metadata wins:
 * regenerate.</em></li>
 * <li><b>Overlay — dangling handler</b>: an authored content-handler nsURI pattern that matches none of
 * the nsURIs the snapshot declares (an authored fact pointing at nonexistent reality). <em>The overlay
 * is intent, but a dangling reference is an error.</em></li>
 * </ul>
 * An absent snapshot is not drift — read-mode is opt-in; the caller decides whether absence matters.
 */
public final class EvolutionResourceCheckEngine {

	private static final Pattern VERSION_TAIL = Pattern.compile("\\d+\\.\\d+\\.\\d+");

	private EvolutionResourceCheckEngine() {
	}

	/** The result of checking a {@code .evolution} snapshot against the authored reality. */
	public static final class Report {
		private final Path evolutionFile;
		private final boolean present;
		private final List<String> missingVersions;
		private final List<String> orphanVersions;
		private final List<String> danglingHandlers;

		Report(Path evolutionFile, boolean present, List<String> missingVersions, List<String> orphanVersions,
				List<String> danglingHandlers) {
			this.evolutionFile = evolutionFile;
			this.present = present;
			this.missingVersions = missingVersions;
			this.orphanVersions = orphanVersions;
			this.danglingHandlers = danglingHandlers;
		}

		/** Whether the {@code .evolution} file exists. */
		public boolean isPresent() {
			return present;
		}

		/** Whether the snapshot is present but missing at least one authored version (the classic stale). */
		public boolean isStale() {
			return present && !missingVersions.isEmpty();
		}

		/** Whether the snapshot disagrees structurally with the on-disk lineage (missing or orphan). */
		public boolean hasStructuralDrift() {
			return present && (!missingVersions.isEmpty() || !orphanVersions.isEmpty());
		}

		/** Whether an authored overlay fact references nonexistent reality (a dangling content handler). */
		public boolean hasOverlayDrift() {
			return present && !danglingHandlers.isEmpty();
		}

		/** Authored versions absent from the snapshot, as {@code "version (nsURI)"} strings. */
		public List<String> getMissingVersions() {
			return missingVersions;
		}

		/** Versions the snapshot declares (for this model) that have no on-disk Ecore, as {@code "version (nsURI)"}. */
		public List<String> getOrphanVersions() {
			return orphanVersions;
		}

		/** Content-handler nsURI patterns in the snapshot that match none of its declared nsURIs. */
		public List<String> getDanglingHandlers() {
			return danglingHandlers;
		}

		public String render() {
			StringBuilder sb = new StringBuilder();
			sb.append("Evolution resource: ").append(evolutionFile).append('\n');
			if (!present) {
				sb.append("  not present (read-mode is opt-in — no snapshot to check).\n");
				return sb.toString();
			}
			if (!hasStructuralDrift() && !hasOverlayDrift()) {
				sb.append("  current — the snapshot agrees with the on-disk lineage and its overlay resolves.\n");
				return sb.toString();
			}
			for (String missing : missingVersions) {
				sb.append("  STALE: missing version ").append(missing).append('\n');
			}
			for (String orphan : orphanVersions) {
				sb.append("  ORPHAN: snapshot declares version ").append(orphan)
						.append(" but no Ecore exists on disk\n");
			}
			for (String handler : danglingHandlers) {
				sb.append("  DANGLING: content handler pattern ").append(handler)
						.append(" matches no nsURI in the snapshot\n");
			}
			if (hasStructuralDrift()) {
				sb.append("Structural drift — regenerate the snapshot (the facade's writeEvolutionResource /\n");
				sb.append("emodel:write-evolution) so read-mode upgrades against the current lineage.\n");
			}
			if (hasOverlayDrift()) {
				sb.append("Overlay drift — an authored content handler points at nsURIs that no longer exist;\n");
				sb.append("fix the <Model>EvolutionOverlay (or remove the stale handler). See\n");
				sb.append("docs/EModel-Evolution-Authority-Design.md.\n");
			}
			return sb.toString();
		}
	}

	/**
	 * Checks {@code evolutionFile} against {@code versionToNsUri} (an authored version → its package
	 * nsURI, iteration order preserved for stable output). Reports missing versions (authored nsURI not
	 * in the snapshot), orphan versions (a versioned nsURI the snapshot declares for this model with no
	 * authored entry), and dangling content handlers (a pattern matching none of the snapshot's nsURIs).
	 */
	public static Report check(Path evolutionFile, Map<String, String> versionToNsUri) throws IOException {
		if (evolutionFile == null || !Files.isRegularFile(evolutionFile)) {
			return new Report(evolutionFile, false, empty(), empty(), empty());
		}
		byte[] bytes = Files.readAllBytes(evolutionFile);
		String text = new String(bytes, StandardCharsets.UTF_8);

		List<String> missing = new ArrayList<String>();
		for (Map.Entry<String, String> entry : versionToNsUri.entrySet()) {
			String nsUri = entry.getValue();
			if (nsUri != null && !nsUri.trim().isEmpty() && !text.contains(nsUri)) {
				missing.add(entry.getKey() + " (" + nsUri + ")");
			}
		}

		Set<String> snapshotNsUris = new LinkedHashSet<String>();
		Set<String> handlerPatterns = new LinkedHashSet<String>();
		collectFromSnapshot(bytes, snapshotNsUris, handlerPatterns);

		List<String> orphans = findOrphans(versionToNsUri, snapshotNsUris);
		List<String> dangling = findDanglingHandlers(handlerPatterns, snapshotNsUris);

		return new Report(evolutionFile, true, missing, orphans, dangling);
	}

	/** Every {@code nsURI} and {@code nsURIPattern} attribute in the serialized snapshot. */
	private static void collectFromSnapshot(byte[] bytes, Set<String> nsUris, Set<String> patterns) {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(true);
			Element root = factory.newDocumentBuilder().parse(new ByteArrayInputStream(bytes)).getDocumentElement();
			List<Element> all = new ArrayList<Element>();
			all.add(root);
			NodeList descendants = root.getElementsByTagName("*");
			for (int i = 0; i < descendants.getLength(); i++) {
				all.add((Element) descendants.item(i));
			}
			for (Element el : all) {
				String nsUri = el.getAttribute("nsURI");
				if (nsUri != null && !nsUri.isEmpty()) {
					nsUris.add(nsUri);
				}
				String pattern = el.getAttribute("nsURIPattern");
				if (pattern != null && !pattern.isEmpty()) {
					patterns.add(pattern);
				}
			}
		} catch (Exception e) {
			// A snapshot we cannot parse yields no orphan/dangling findings; the text-based missing
			// check above still runs. (Structural staleness is the higher-signal, always-available check.)
		}
	}

	/**
	 * Versions the snapshot declares under this model's nsURI prefix that are not in {@code
	 * versionToNsUri}. The prefix is derived from an authored entry ({@code nsURI} minus its {@code
	 * /version} tail), so referenced packages and a version-free tip are not mistaken for orphans.
	 */
	private static List<String> findOrphans(Map<String, String> versionToNsUri, Set<String> snapshotNsUris) {
		List<String> orphans = new ArrayList<String>();
		String prefix = modelPrefix(versionToNsUri);
		if (prefix == null) {
			return orphans; // no versioned reference frame — cannot distinguish orphans from other packages.
		}
		Set<String> seen = new LinkedHashSet<String>();
		for (String nsUri : snapshotNsUris) {
			if (nsUri.startsWith(prefix + "/")) {
				String tail = nsUri.substring(prefix.length() + 1);
				if (VERSION_TAIL.matcher(tail).matches() && !versionToNsUri.containsKey(tail) && seen.add(tail)) {
					orphans.add(tail + " (" + nsUri + ")");
				}
			}
		}
		return orphans;
	}

	/** The shared {@code <base>} of {@code <base>/<version>} nsURIs, from the first authored entry that fits. */
	private static String modelPrefix(Map<String, String> versionToNsUri) {
		for (Map.Entry<String, String> entry : versionToNsUri.entrySet()) {
			String version = entry.getKey();
			String nsUri = entry.getValue();
			if (nsUri != null && nsUri.endsWith("/" + version)) {
				return nsUri.substring(0, nsUri.length() - version.length() - 1);
			}
		}
		return null;
	}

	/** Handler patterns that match none of the snapshot's declared nsURIs (or do not compile). */
	private static List<String> findDanglingHandlers(Set<String> patterns, Set<String> snapshotNsUris) {
		List<String> dangling = new ArrayList<String>();
		for (String pattern : patterns) {
			Pattern compiled;
			try {
				compiled = Pattern.compile(pattern);
			} catch (PatternSyntaxException e) {
				dangling.add(pattern + " (invalid regex)");
				continue;
			}
			boolean matchesAny = false;
			for (String nsUri : snapshotNsUris) {
				if (compiled.matcher(nsUri).find()) {
					matchesAny = true;
					break;
				}
			}
			if (!matchesAny) {
				dangling.add(pattern);
			}
		}
		return dangling;
	}

	private static List<String> empty() {
		return new ArrayList<String>();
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
