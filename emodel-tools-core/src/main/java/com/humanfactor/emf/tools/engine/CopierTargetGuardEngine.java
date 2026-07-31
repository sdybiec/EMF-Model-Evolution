package com.humanfactor.emf.tools.engine;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Guards the type-safe-copier invariant of a live-model evolution: <b>only the terminal copier may
 * be type-safe against the version-free living package; every earlier copier must target its own
 * frozen snapshot</b>. A non-terminal copier still pinned to the living package is a latent
 * {@code ClassCastException} at runtime — the living package has advanced past the version that step
 * produces, so its target cast names the wrong (moved) type. This turns that into a build-time
 * failure.
 *
 * <p>It complements {@link FreezeAndBumpEngine}'s automatic re-point: that keeps tool-scaffolded
 * copiers correct on every bump; this catches a hand-authored or hand-edited copier, or one left
 * stale under {@code -Demf.repointPrevious=false}.
 *
 * <p>Given the living {@code .ecore} (its root nsURI is the terminal version, its root {@code name}
 * the version-free package name) and the migrator package, it walks each migrator, resolves its
 * copier via {@link MigratorFileRefs}, and flags any copier that references the living package while
 * its migrator's target nsURI is <em>not</em> the terminal one. Purely textual and JDK-only.
 */
public final class CopierTargetGuardEngine {

	private CopierTargetGuardEngine() {
	}

	/** A non-terminal copier still type-safe against the (moving) living package. */
	public static final class Violation {
		private final Path copier;
		private final String stepTargetNsUri;

		Violation(Path copier, String stepTargetNsUri) {
			this.copier = copier;
			this.stepTargetNsUri = stepTargetNsUri;
		}

		/** The offending copier source file. */
		public Path getCopier() {
			return copier;
		}

		/** The nsURI that step produces (its migrator's target) — not the terminal version. */
		public String getStepTargetNsUri() {
			return stepTargetNsUri;
		}
	}

	/** The audit outcome: the terminal it identified, the living package, and any violations. */
	public static final class Result {
		private final String terminalNsUri;
		private final String livingPackage;
		private final List<Violation> violations;

		Result(String terminalNsUri, String livingPackage, List<Violation> violations) {
			this.terminalNsUri = terminalNsUri;
			this.livingPackage = livingPackage;
			this.violations = violations;
		}

		/** The living model's nsURI (the version the terminal copier legitimately targets). */
		public String getTerminalNsUri() {
			return terminalNsUri;
		}

		/** The version-free living Java package (e.g. {@code com.acme.model.widget}). */
		public String getLivingPackage() {
			return livingPackage;
		}

		/** Non-terminal copiers still pinned to the living package, sorted by path (empty if clean). */
		public List<Violation> getViolations() {
			return violations;
		}

		public boolean isClean() {
			return violations.isEmpty();
		}
	}

	/**
	 * @param livingEcore     the version-free living model's {@code .ecore}
	 * @param basePackage     the Java base package shared by the living package and the snapshots
	 * @param outputDirectory the Java source root the copier/migrator pairs live under
	 */
	public static Result audit(Path livingEcore, String basePackage, Path outputDirectory)
			throws ScaffoldException, IOException {
		if (livingEcore == null || !Files.isRegularFile(livingEcore)) {
			throw new ScaffoldException("livingEcore not found: " + livingEcore);
		}
		Element root = parseRoot(new String(Files.readAllBytes(livingEcore), StandardCharsets.UTF_8), livingEcore);
		String terminalNsUri = root.getAttribute("nsURI");
		String livingName = root.getAttribute("name");
		if (terminalNsUri.isEmpty() || livingName.isEmpty()) {
			throw new ScaffoldException("living Ecore root EPackage is missing nsURI/name: " + livingEcore);
		}
		String livingPackage = basePackage + "." + livingName;
		String livingRef = livingPackage + ".";

		List<Violation> violations = new ArrayList<Violation>();
		Path migratorDir = outputDirectory.resolve((basePackage + ".migrator").replace('.', '/'));
		if (Files.isDirectory(migratorDir)) {
			try (DirectoryStream<Path> migrators = Files.newDirectoryStream(migratorDir, "*.java")) {
				for (Path migrator : migrators) {
					String migratorSrc = new String(Files.readAllBytes(migrator), StandardCharsets.UTF_8);
					String stepTarget = MigratorFileRefs.targetNsUri(migratorSrc);
					if (stepTarget == null || stepTarget.equals(terminalNsUri)) {
						continue; // the terminal step legitimately targets the living package
					}
					Path copier = MigratorFileRefs.copierFile(migratorSrc, outputDirectory);
					if (copier == null || !Files.isRegularFile(copier)) {
						continue;
					}
					String copierSrc = new String(Files.readAllBytes(copier), StandardCharsets.UTF_8);
					if (copierSrc.contains(livingRef)) {
						violations.add(new Violation(copier.toAbsolutePath(), stepTarget));
					}
				}
			}
		}
		Collections.sort(violations, Comparator.comparing(v -> v.getCopier().toString()));
		return new Result(terminalNsUri, livingPackage, violations);
	}

	private static Element parseRoot(String xml, Path file) throws ScaffoldException {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(true);
			return factory.newDocumentBuilder()
					.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)))
					.getDocumentElement();
		} catch (Exception e) {
			throw new ScaffoldException("could not parse Ecore XML " + file + ": " + e.getMessage());
		}
	}
}
