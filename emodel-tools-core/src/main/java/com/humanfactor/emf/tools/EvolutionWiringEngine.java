package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Wires one migrator step into a project's {@code plugin.xml}: adds a {@code <migrator>} element
 * under the {@code com.humanfactor.emf.emodel.emodel_migrator} extension and bumps the
 * {@code emodel_evolution} resource {@code uri} to the new terminal version. This is the
 * registration the scaffolding goals leave to the developer, and the reason the migrator list and
 * the code-side evolution builder drift apart (the corpus {@code plugin.xml} is a live example —
 * its list stops a version behind the builder).
 *
 * <p>Edits are <b>textual and idempotent</b> (matched by {@code source-package-uri}), so re-running
 * is safe and the rest of the file — comments, formatting, unrelated extensions — is preserved
 * byte-for-byte rather than reformatted by a DOM round-trip. JDK-only, no EMF or Maven dependency.
 */
public final class EvolutionWiringEngine {

	static final String MIGRATOR_POINT = "com.humanfactor.emf.emodel.emodel_migrator";
	static final String EVOLUTION_POINT = "com.humanfactor.emf.emodel.emodel_evolution";

	private static final String SKELETON = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<?eclipse version=\"3.0\"?>\n\n<plugin>\n</plugin>\n";

	private EvolutionWiringEngine() {
	}

	/** How wiring the migrator resolved. */
	public enum MigratorState { ADDED, ALREADY_PRESENT }

	/** What {@link #wire} did — for reporting. */
	public static final class Result {
		private final boolean fileCreated;
		private final MigratorState migratorState;
		private final boolean terminalBumped;
		private final String previousTerminalUri;
		private final String newTerminalUri;

		Result(boolean fileCreated, MigratorState migratorState, boolean terminalBumped,
				String previousTerminalUri, String newTerminalUri) {
			this.fileCreated = fileCreated;
			this.migratorState = migratorState;
			this.terminalBumped = terminalBumped;
			this.previousTerminalUri = previousTerminalUri;
			this.newTerminalUri = newTerminalUri;
		}

		public boolean isFileCreated() {
			return fileCreated;
		}

		public MigratorState getMigratorState() {
			return migratorState;
		}

		public boolean isTerminalBumped() {
			return terminalBumped;
		}

		public String getPreviousTerminalUri() {
			return previousTerminalUri;
		}

		public String getNewTerminalUri() {
			return newTerminalUri;
		}

		/** True when the file was actually changed. */
		public boolean isChanged() {
			return fileCreated || migratorState == MigratorState.ADDED || terminalBumped;
		}

		public String render() {
			StringBuilder sb = new StringBuilder();
			sb.append(fileCreated ? "created plugin.xml; " : "");
			sb.append(migratorState == MigratorState.ADDED ? "migrator added" : "migrator already present");
			if (terminalBumped) {
				sb.append("; terminal uri bumped ").append(previousTerminalUri).append(" -> ").append(newTerminalUri);
			}
			return sb.toString();
		}
	}

	/**
	 * Derives the {@link EvolutionWiringSpec} for a migrator step from its {@link MigratorSpec}, by the
	 * same id / class / nsURI / evolution-location conventions the scaffold uses. Shared by the Maven
	 * goals and the Eclipse wizards so both register a step identically.
	 */
	public static EvolutionWiringSpec wiringSpecFor(MigratorSpec spec) throws ScaffoldException {
		String suffix = Version.parse(spec.getSourceVersion()).classSuffix();
		String migratorClass = spec.getMigratorPackage() + "." + spec.getMigratorClassPrefix() + suffix;
		String migratorId = spec.getBasePackage() + "." + spec.getModelName().toLowerCase() + "_migrator" + suffix;
		return new EvolutionWiringSpec()
				.setMigratorId(migratorId)
				.setMigratorClass(migratorClass)
				.setSourcePackageUri(spec.nsUriFor(spec.getSourceVersion()))
				.setTargetPackageUri(spec.nsUriFor(spec.getTargetVersion()))
				.setEvolutionLocation(spec.getModelName().toLowerCase() + ".evolution");
	}

	/**
	 * The {@code uri} of the {@code emodel_evolution} resource declared in this {@code plugin.xml}
	 * content — the registered terminal version — or {@code null} if the extension or attribute is
	 * absent. A read-only companion to {@link #wire}, used by the project checks.
	 */
	public static String readTerminalUri(String pluginXmlContent) {
		int evo = pluginXmlContent.indexOf(EVOLUTION_POINT);
		if (evo < 0) {
			return null;
		}
		int u = pluginXmlContent.indexOf("uri=\"", evo);
		if (u < 0) {
			return null;
		}
		int start = u + "uri=\"".length();
		int end = pluginXmlContent.indexOf('"', start);
		return end < 0 ? null : pluginXmlContent.substring(start, end);
	}

	/** Whether this {@code plugin.xml} registers migrators via the {@code emodel_migrator} extension. */
	public static boolean registersMigrators(String pluginXmlContent) {
		return pluginXmlContent.indexOf(MIGRATOR_POINT) >= 0;
	}

	/**
	 * Whether {@code candidateNsUri}'s trailing version is strictly newer than {@code currentNsUri}'s.
	 * {@code false} when either nsURI has no parseable trailing version (they cannot be compared).
	 */
	public static boolean isNsUriNewer(String candidateNsUri, String currentNsUri) {
		Version candidate = versionOf(candidateNsUri);
		Version current = versionOf(currentNsUri);
		return candidate != null && current != null && candidate.compareTo(current) > 0;
	}

	public static Result wire(Path pluginXml, EvolutionWiringSpec spec) throws ScaffoldException, IOException {
		if (isBlank(spec.getMigratorClass())) {
			throw new ScaffoldException("migratorClass is required");
		}
		if (isBlank(spec.getSourcePackageUri()) || isBlank(spec.getTargetPackageUri())) {
			throw new ScaffoldException("sourcePackageUri and targetPackageUri are required");
		}
		if (isBlank(spec.getMigratorId())) {
			throw new ScaffoldException("migratorId is required");
		}

		boolean created = !Files.exists(pluginXml);
		String content = created ? SKELETON
				: new String(Files.readAllBytes(pluginXml), StandardCharsets.UTF_8);
		if (content.indexOf("</plugin>") < 0) {
			throw new ScaffoldException("not a plugin.xml (no </plugin>): " + pluginXml);
		}

		// 1. Migrator — idempotent by its source-package-uri (one step per source version).
		MigratorState state;
		if (content.contains("source-package-uri=\"" + spec.getSourcePackageUri() + "\"")) {
			state = MigratorState.ALREADY_PRESENT;
		} else {
			content = insertMigrator(content, spec);
			state = MigratorState.ADDED;
		}

		// 2. Terminal evolution uri — bump to the target when it is the newer version.
		boolean bumped = false;
		String previous = null;
		String next = null;
		if (spec.isBumpTerminalUri()) {
			String[] bump = bumpTerminalUri(content, spec);
			if (bump != null) {
				content = bump[0];
				previous = bump[1];
				next = bump[2];
				bumped = true;
			}
		}

		Result result = new Result(created, state, bumped, previous, next);
		if (result.isChanged()) {
			if (pluginXml.getParent() != null) {
				Files.createDirectories(pluginXml.getParent());
			}
			Files.write(pluginXml, content.getBytes(StandardCharsets.UTF_8));
		}
		return result;
	}

	private static String migratorElement(EvolutionWiringSpec spec) {
		return "      <migrator\n"
				+ "            id=\"" + spec.getMigratorId() + "\"\n"
				+ "            migrator=\"" + spec.getMigratorClass() + "\"\n"
				+ "            source-package-uri=\"" + spec.getSourcePackageUri() + "\"\n"
				+ "            target-package-uri=\"" + spec.getTargetPackageUri() + "\">\n"
				+ "      </migrator>\n";
	}

	/** Inserts the migrator element into the existing migrator extension, or a new one before {@code </plugin>}. */
	private static String insertMigrator(String content, EvolutionWiringSpec spec) {
		String element = migratorElement(spec);
		int point = content.indexOf(MIGRATOR_POINT);
		if (point >= 0) {
			int close = content.indexOf("</extension>", point);
			if (close >= 0) {
				int lineStart = content.lastIndexOf('\n', close) + 1;
				return content.substring(0, lineStart) + element + content.substring(lineStart);
			}
		}
		String extension = "   <extension\n"
				+ "         point=\"" + MIGRATOR_POINT + "\">\n"
				+ element
				+ "   </extension>\n";
		return insertBeforePluginClose(content, extension);
	}

	/**
	 * Bumps the {@code emodel_evolution} resource {@code uri} to the target when it parses as the
	 * newer version, or creates the evolution extension if absent. Returns
	 * {@code [newContent, previousUri, newUri]} when it changed anything, else null.
	 */
	private static String[] bumpTerminalUri(String content, EvolutionWiringSpec spec) {
		int evo = content.indexOf(EVOLUTION_POINT);
		if (evo < 0) {
			String extension = "   <extension\n"
					+ "         point=\"" + EVOLUTION_POINT + "\">\n"
					+ "      <resource\n"
					+ "            location=\"" + spec.getEvolutionLocation() + "\"\n"
					+ "            uri=\"" + spec.getTargetPackageUri() + "\">\n"
					+ "      </resource>\n"
					+ "   </extension>\n";
			return new String[] { insertBeforePluginClose(content, extension), null, spec.getTargetPackageUri() };
		}
		int u = content.indexOf("uri=\"", evo);
		if (u < 0) {
			return null;
		}
		int valueStart = u + "uri=\"".length();
		int valueEnd = content.indexOf('"', valueStart);
		if (valueEnd < 0) {
			return null;
		}
		String current = content.substring(valueStart, valueEnd);
		if (!isNsUriNewer(spec.getTargetPackageUri(), current)) {
			return null;
		}
		String bumped = content.substring(0, valueStart) + spec.getTargetPackageUri() + content.substring(valueEnd);
		return new String[] { bumped, current, spec.getTargetPackageUri() };
	}

	private static String insertBeforePluginClose(String content, String block) {
		int close = content.lastIndexOf("</plugin>");
		int lineStart = content.lastIndexOf('\n', close) + 1;
		return content.substring(0, lineStart) + block + content.substring(lineStart);
	}

	private static Version versionOf(String nsUri) {
		String trimmed = nsUri.endsWith("/") ? nsUri.substring(0, nsUri.length() - 1) : nsUri;
		int slash = trimmed.lastIndexOf('/');
		if (slash < 0) {
			return null;
		}
		try {
			return Version.parse(trimmed.substring(slash + 1));
		} catch (ScaffoldException e) {
			return null;
		}
	}

	private static boolean isBlank(String value) {
		return value == null || value.trim().isEmpty();
	}
}
