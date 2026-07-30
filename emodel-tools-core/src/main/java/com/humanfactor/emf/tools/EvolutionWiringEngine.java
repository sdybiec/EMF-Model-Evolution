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
	static final String DYNAMIC_PACKAGE_POINT = "org.eclipse.emf.ecore.dynamic_package";
	static final String GENERATED_PACKAGE_POINT = "org.eclipse.emf.ecore.generated_package";
	static final String CONTENT_PARSER_POINT = "org.eclipse.emf.ecore.content_parser";

	private static final String SKELETON = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<?eclipse version=\"3.0\"?>\n\n<plugin>\n</plugin>\n";

	private EvolutionWiringEngine() {
	}

	/** How wiring the migrator resolved ({@code NONE} = a terminal-only wire that did not touch the migrator list). */
	public enum MigratorState { ADDED, ALREADY_PRESENT, NONE }

	/** What {@link #wire} did — for reporting. */
	public static final class Result {
		private final boolean fileCreated;
		private final MigratorState migratorState;
		private final boolean terminalBumped;
		private final String previousTerminalUri;
		private final String newTerminalUri;
		private final boolean dynamicPackageDeclared;

		Result(boolean fileCreated, MigratorState migratorState, boolean terminalBumped,
				String previousTerminalUri, String newTerminalUri, boolean dynamicPackageDeclared) {
			this.fileCreated = fileCreated;
			this.migratorState = migratorState;
			this.terminalBumped = terminalBumped;
			this.previousTerminalUri = previousTerminalUri;
			this.newTerminalUri = newTerminalUri;
			this.dynamicPackageDeclared = dynamicPackageDeclared;
		}

		/** True when a {@code dynamic_package} + {@code content_parser} were declared for the target version. */
		public boolean isDynamicPackageDeclared() {
			return dynamicPackageDeclared;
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
			return fileCreated || migratorState == MigratorState.ADDED || terminalBumped || dynamicPackageDeclared;
		}

		public String render() {
			StringBuilder sb = new StringBuilder();
			sb.append(fileCreated ? "created plugin.xml; " : "");
			if (migratorState == MigratorState.ADDED) {
				sb.append("migrator added");
			} else if (migratorState == MigratorState.ALREADY_PRESENT) {
				sb.append("migrator already present");
			} else {
				sb.append("terminal wiring");
			}
			if (terminalBumped) {
				sb.append("; terminal uri bumped ").append(previousTerminalUri).append(" -> ").append(newTerminalUri);
			}
			if (dynamicPackageDeclared) {
				sb.append("; dynamic_package declared for ").append(newTerminalUri);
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
		return new EvolutionWiringSpec()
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
	 * Whether this {@code plugin.xml} registers {@code nsUri} as a <b>generated</b> package — an {@code
	 * org.eclipse.emf.ecore.generated_package} extension whose {@code <package uri="…">} equals {@code nsUri}. A
	 * generated tip carries its own {@code generated_package} (which the bump advances in place), so it must NOT
	 * also be declared as a {@code dynamic_package}; the two descriptors would resolve the same version twice and
	 * the {@code .evolution} would carry a spurious dynamic descriptor for the generated tip. Matched on {@code
	 * <package>} (generated) specifically, so a {@code <resource uri="…">} (a dynamic_package) does not count.
	 */
	public static boolean registersGeneratedPackage(String pluginXmlContent, String nsUri) {
		if (pluginXmlContent == null || nsUri == null || nsUri.isEmpty()
				|| pluginXmlContent.indexOf(GENERATED_PACKAGE_POINT) < 0) {
			return false;
		}
		return java.util.regex.Pattern
				.compile("<package\\b[^>]*\\buri=\"" + java.util.regex.Pattern.quote(nsUri) + "\"")
				.matcher(pluginXmlContent).find();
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

		// 3. Optionally declare the target version's package for the runtime scan — a dynamic_package
		//    (so its EPackage is discovered) plus an XMI content_parser (so its instances parse). Keyed
		//    by the parser's contentTypeIdentifier, which is unique to this declaration (the terminal uri
		//    bump above also writes uri="<target>", so we cannot key on that).
		boolean dynamicPackageDeclared = false;
		if (!isBlank(spec.getDynamicPackageLocation()) && !isBlank(spec.getDynamicPackageId())
				&& !content.contains("contentTypeIdentifier=\"" + spec.getTargetPackageUri() + "\"")) {
			content = insertBeforePluginClose(content, dynamicPackageExtensions(spec));
			dynamicPackageDeclared = true;
		}

		Result result = new Result(created, state, bumped, previous, next, dynamicPackageDeclared);
		if (result.isChanged()) {
			if (pluginXml.getParent() != null) {
				Files.createDirectories(pluginXml.getParent());
			}
			Files.write(pluginXml, content.getBytes(StandardCharsets.UTF_8));
		}
		return result;
	}

	/**
	 * Bumps ONLY the {@code emodel_evolution} terminal {@code uri} in {@code pluginXml} to the target version
	 * (creating the extension if absent), <b>without</b> touching the migrator list. For a living/legacy/
	 * migration split the terminal wiring lives in the LIVING bundle while the migrators live in the MIGRATION
	 * bundle (an extension can only load classes from its own bundle), so the two are wired into different
	 * {@code plugin.xml} files. Returns a {@link Result} whose migrator state is {@link MigratorState#NONE}.
	 */
	public static Result wireTerminalUri(Path pluginXml, EvolutionWiringSpec spec)
			throws ScaffoldException, IOException {
		if (isBlank(spec.getTargetPackageUri())) {
			throw new ScaffoldException("targetPackageUri is required");
		}
		boolean created = !Files.exists(pluginXml);
		String content = created ? SKELETON : new String(Files.readAllBytes(pluginXml), StandardCharsets.UTF_8);
		if (content.indexOf("</plugin>") < 0) {
			throw new ScaffoldException("not a plugin.xml (no </plugin>): " + pluginXml);
		}
		boolean bumped = false;
		String previous = null;
		String next = null;
		String[] bump = bumpTerminalUri(content, spec);
		if (bump != null) {
			content = bump[0];
			previous = bump[1];
			next = bump[2];
			bumped = true;
		}
		Result result = new Result(created, MigratorState.NONE, bumped, previous, next, false);
		if (result.isChanged()) {
			if (pluginXml.getParent() != null) {
				Files.createDirectories(pluginXml.getParent());
			}
			Files.write(pluginXml, content.getBytes(StandardCharsets.UTF_8));
		}
		return result;
	}

	/**
	 * The {@code dynamic_package} + {@code content_parser} extensions for the target version, in the same
	 * shape {@code ProjectScaffold} writes for the example's earlier versions, so the runtime scan (or the
	 * platform, in Eclipse) discovers the new version's EPackage and can parse its instances.
	 */
	private static String dynamicPackageExtensions(EvolutionWiringSpec spec) {
		return dynamicPackageBlock(spec.getDynamicPackageId(), spec.getDynamicPackageLocation(),
				spec.getTargetPackageUri());
	}

	/** The {@code dynamic_package} + XMI {@code content_parser} block for {@code nsUri} at {@code location}. */
	private static String dynamicPackageBlock(String extensionId, String location, String nsUri) {
		return "   <extension\n"
				+ "         id=\"" + extensionId + "\"\n"
				+ "         point=\"" + DYNAMIC_PACKAGE_POINT + "\">\n"
				+ "      <resource location=\"" + location + "\" uri=\"" + nsUri + "\"/>\n"
				+ "   </extension>\n"
				+ "   <extension\n"
				+ "         point=\"" + CONTENT_PARSER_POINT + "\">\n"
				+ "      <parser class=\"org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl\" "
				+ "contentTypeIdentifier=\"" + nsUri + "\"/>\n"
				+ "   </extension>\n";
	}

	/**
	 * Idempotently declares a {@code dynamic_package} + XMI {@code content_parser} for {@code nsUri} in {@code
	 * pluginXml}, resolving the EPackage at the jar-relative {@code location}. Unlike {@link #wire}, the
	 * declared nsURI is free (not bound to a migrator's target version), so a split's LEGACY bundle can
	 * register each frozen version it ships for the standalone classpath scan. Idempotent by the parser's
	 * {@code contentTypeIdentifier}. Returns {@code true} if it changed the file.
	 */
	public static boolean declareDynamicPackage(Path pluginXml, String extensionId, String location, String nsUri)
			throws ScaffoldException, IOException {
		String content = readForWiring(pluginXml);
		if (content.contains("contentTypeIdentifier=\"" + nsUri + "\"")) {
			return false;
		}
		writePluginXml(pluginXml, insertBeforePluginClose(content, dynamicPackageBlock(extensionId, location, nsUri)));
		return true;
	}

	/**
	 * Idempotently declares a <b>generated</b> package for {@code nsUri} in {@code pluginXml} — an {@code
	 * org.eclipse.emf.ecore.generated_package} extension whose {@code <package>} carries the generated {@code
	 * class} (the {@code <Prefix>Package} interface) and its {@code genModel} location. Used by a split's LEGACY
	 * bundle to register a frozen version that was generated (codegen ran into the legacy project — the {@code
	 * frozenGenmodelModelDirectory} choice), so the scan discovers it as generated rather than dynamic. Idempotent
	 * by the {@code generated_package}'s {@code <package uri>}. Returns {@code true} if it changed the file.
	 */
	public static boolean declareGeneratedPackage(Path pluginXml, String nsUri, String className, String genModelLocation)
			throws ScaffoldException, IOException {
		String content = readForWiring(pluginXml);
		if (registersGeneratedPackage(content, nsUri)) {
			return false;
		}
		String block = "   <extension\n"
				+ "         point=\"" + GENERATED_PACKAGE_POINT + "\">\n"
				+ "      <package uri=\"" + nsUri + "\" class=\"" + className + "\" genModel=\"" + genModelLocation + "\"/>\n"
				+ "   </extension>\n";
		writePluginXml(pluginXml, insertBeforePluginClose(content, block));
		return true;
	}

	/**
	 * Retargets a split LIVING bundle's sole tip {@code dynamic_package}/{@code content_parser} from {@code
	 * oldNsUri} to {@code newNsUri} — the live tip advanced one version, so its declaration must follow while
	 * the outgoing version moves to the legacy bundle. Removes the old pair, then declares the new at the flat
	 * {@code location}, preserving every other extension (e.g. the terminal {@code emodel_evolution}).
	 * Idempotent (no-op when the new declaration is already present or the versions match). Returns {@code
	 * true} if it changed the file.
	 */
	public static boolean retargetLivingDynamicPackage(Path pluginXml, String extensionId, String location,
			String oldNsUri, String newNsUri) throws ScaffoldException, IOException {
		if (oldNsUri.equals(newNsUri)) {
			return false;
		}
		String content = readForWiring(pluginXml);
		String pruned = removeExtensionsReferencing(content, oldNsUri);
		String updated = pruned.contains("contentTypeIdentifier=\"" + newNsUri + "\"") ? pruned
				: insertBeforePluginClose(pruned, dynamicPackageBlock(extensionId, location, newNsUri));
		if (updated.equals(content)) {
			return false;
		}
		writePluginXml(pluginXml, updated);
		return true;
	}

	/**
	 * Advances a <b>generated</b> model's living {@code org.eclipse.emf.ecore.generated_package} registration
	 * from {@code oldNsUri} to {@code newNsUri} — the freeze bumped the living tip, so its {@code <package uri>}
	 * (the generated {@code EPackage}'s namespace) must follow, keeping its {@code class} + {@code genModel}
	 * (which point at the tip's generated types + genmodel, unchanged by a version bump). Without this the tip's
	 * generated registration stays pinned to the initial version forever, so the runtime scan reports the tip as
	 * a <em>dynamic</em>-only package and the {@code .evolution} carries no generated descriptor for it. A no-op
	 * for a dynamic model (no {@code generated_package}), when the versions match, or when no {@code <package>}
	 * carries {@code oldNsUri}. Returns {@code true} if it changed the file.
	 */
	public static boolean advanceLivingGeneratedPackage(Path pluginXml, String oldNsUri, String newNsUri)
			throws IOException {
		if (oldNsUri == null || oldNsUri.isEmpty() || oldNsUri.equals(newNsUri)
				|| pluginXml == null || !Files.isRegularFile(pluginXml)) {
			return false;
		}
		String content = new String(Files.readAllBytes(pluginXml), StandardCharsets.UTF_8);
		// A generated_package's <package uri="…" class="…" genModel="…"/> — advance only the uri, leaving class
		// and genModel (they are the tip's, still current). Matched on a <package> element specifically, so a
		// <resource uri="…"> (dynamic_package / emodel_evolution) is left to its own wiring.
		java.util.regex.Pattern p = java.util.regex.Pattern.compile(
				"(<package\\b[^>]*\\buri=\")" + java.util.regex.Pattern.quote(oldNsUri) + "(\"[^>]*>)");
		java.util.regex.Matcher m = p.matcher(content);
		if (!m.find()) {
			return false;
		}
		String updated = m.replaceAll("$1" + java.util.regex.Matcher.quoteReplacement(newNsUri) + "$2");
		if (updated.equals(content)) {
			return false;
		}
		Files.write(pluginXml, updated.getBytes(StandardCharsets.UTF_8));
		return true;
	}

	private static String readForWiring(Path pluginXml) throws ScaffoldException, IOException {
		String content = !Files.exists(pluginXml) ? SKELETON
				: new String(Files.readAllBytes(pluginXml), StandardCharsets.UTF_8);
		if (content.indexOf("</plugin>") < 0) {
			throw new ScaffoldException("not a plugin.xml (no </plugin>): " + pluginXml);
		}
		return content;
	}

	private static void writePluginXml(Path pluginXml, String content) throws IOException {
		if (pluginXml.getParent() != null) {
			Files.createDirectories(pluginXml.getParent());
		}
		Files.write(pluginXml, content.getBytes(StandardCharsets.UTF_8));
	}

	/**
	 * Removes the {@code dynamic_package} and {@code content_parser} {@code <extension>…</extension>} blocks
	 * that quote {@code nsUri} — and only those: a block must declare one of those two points (lookahead) AND
	 * quote {@code nsUri}, so a {@code <migrator>} whose {@code source-package-uri} happens to equal {@code
	 * nsUri} is left untouched. Never spans past an intervening {@code </extension>}.
	 */
	private static String removeExtensionsReferencing(String content, String nsUri) {
		String notClose = "(?:(?!</extension>).)*?";
		String point = "(?:" + java.util.regex.Pattern.quote(DYNAMIC_PACKAGE_POINT) + "|"
				+ java.util.regex.Pattern.quote(CONTENT_PARSER_POINT) + ")";
		java.util.regex.Pattern p = java.util.regex.Pattern.compile("(?s)[ \\t]*<extension\\b"
				+ "(?=" + notClose + point + ")"
				+ notClose + "\"" + java.util.regex.Pattern.quote(nsUri) + "\""
				+ notClose + "</extension>\\n?");
		return p.matcher(content).replaceAll("");
	}

	private static String migratorElement(EvolutionWiringSpec spec) {
		return "      <migrator\n"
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
