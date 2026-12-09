package com.humanfactor.emf.tools.engine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.humanfactor.emf.tools.model.PluginXmlModel.DynamicPackage;
import com.humanfactor.emf.tools.model.PluginXmlModel.GeneratedPackage;
import com.humanfactor.emf.tools.model.PluginXmlModel.Terminal;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.spec.EvolutionWiringSpec;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.model.PluginXmlModel;
import com.humanfactor.emf.tools.model.PluginXmlRenderer;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Wires the framework's registrations into a project's {@code plugin.xml}: the {@code emodel_migrator}
 * steps, the {@code emodel_evolution} terminal, and the {@code dynamic_package} / {@code generated_package}
 * declarations a version's EPackage needs to be discovered.
 *
 * <p>Each operation reads the file into a {@link PluginXmlModel}, transforms that typed model, and writes it
 * back through {@link PluginXmlRenderer#reconcile} — a <b>preservation-aware projection</b>: the
 * framework-managed extensions are re-rendered in canonical form while every unrelated extension, comment,
 * and byte is left in place. This replaces the earlier in-place string surgery; idempotency is now a
 * property of the model transform (re-running yields the same model → the same bytes) rather than of a set
 * of hand-maintained string-match keys. JDK-only, no EMF or Maven dependency.
 */
public final class EvolutionWiringEngine {

	public static final String MIGRATOR_POINT = "com.humanfactor.emf.emodel.emodel_migrator";
	public static final String EVOLUTION_POINT = "com.humanfactor.emf.emodel.emodel_evolution";
	public static final String DYNAMIC_PACKAGE_POINT = "org.eclipse.emf.ecore.dynamic_package";
	public static final String GENERATED_PACKAGE_POINT = "org.eclipse.emf.ecore.generated_package";
	public static final String CONTENT_PARSER_POINT = "org.eclipse.emf.ecore.content_parser";

	private static final PluginXmlModel EMPTY_MODEL = new PluginXmlModel(List.of(), List.of(), List.of(), null);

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

	/**
	 * Registers the step's migrator (idempotent by its {@code source-package-uri}), bumps the {@code
	 * emodel_evolution} terminal to the target when it is newer (or seeds it when absent), and — when the spec
	 * carries a {@code dynamicPackageLocation}/{@code Id} — declares the target's {@code dynamic_package}. The
	 * managed extensions are re-rendered canonically; everything else in the file is preserved.
	 */
	public static Result wire(Path pluginXml, EvolutionWiringSpec spec) throws ScaffoldException, IOException {
		if (isBlank(spec.getMigratorClass())) {
			throw new ScaffoldException("migratorClass is required");
		}
		if (isBlank(spec.getSourcePackageUri()) || isBlank(spec.getTargetPackageUri())) {
			throw new ScaffoldException("sourcePackageUri and targetPackageUri are required");
		}
		String content = readContentOrNull(pluginXml);
		boolean created = content == null;
		PluginXmlModel model = modelOf(content);

		// 1. Migrator — idempotent by its source-package-uri (one step per source version).
		List<PluginXmlModel.Migrator> migrators = new ArrayList<PluginXmlModel.Migrator>(model.migrators());
		MigratorState state;
		if (hasMigrator(migrators, spec.getSourcePackageUri())) {
			state = MigratorState.ALREADY_PRESENT;
		} else {
			migrators.add(new PluginXmlModel.Migrator(spec.getMigratorClass(), spec.getSourcePackageUri(),
					spec.getTargetPackageUri()));
			state = MigratorState.ADDED;
		}

		// 2. Terminal evolution uri — bump to the target when it is the newer version (seed it when absent). A
		//    scan-assembled bundle (every version declared at its versioned corpus path, none flat, no terminal) has
		//    no terminal to seed: its runtime builds the evolution by scanning, as FreezeAndBumpEngine decides for
		//    that layout, and a seeded terminal would name a .evolution file that does not exist.
		boolean seedTerminal = model.terminal() != null || !isScanAssembled(model);
		TerminalBump bump = spec.isBumpTerminalUri() && seedTerminal ? bumpTerminal(model.terminal(), spec)
				: TerminalBump.unchanged(model.terminal());

		// 3. Optionally declare the target's dynamic_package (its content_parser is implied on render).
		List<DynamicPackage> dynamic = new ArrayList<DynamicPackage>(model.dynamicPackages());
		boolean dynamicPackageDeclared = false;
		if (!isBlank(spec.getDynamicPackageLocation()) && !isBlank(spec.getDynamicPackageId())
				&& !hasDynamic(dynamic, spec.getTargetPackageUri())) {
			dynamic.add(new DynamicPackage(spec.getDynamicPackageId(), spec.getDynamicPackageLocation(),
					spec.getTargetPackageUri()));
			dynamicPackageDeclared = true;
		}

		Result result = new Result(created, state, bump.bumped, bump.previous, bump.next, dynamicPackageDeclared);
		if (result.isChanged()) {
			write(pluginXml, PluginXmlRenderer.reconcile(content,
					new PluginXmlModel(model.generatedPackages(), dynamic, migrators, bump.terminal)));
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
		String content = readContentOrNull(pluginXml);
		boolean created = content == null;
		PluginXmlModel model = modelOf(content);
		TerminalBump bump = bumpTerminal(model.terminal(), spec);
		Result result = new Result(created, MigratorState.NONE, bump.bumped, bump.previous, bump.next, false);
		if (result.isChanged()) {
			write(pluginXml, PluginXmlRenderer.reconcile(content, new PluginXmlModel(model.generatedPackages(),
					model.dynamicPackages(), model.migrators(), bump.terminal)));
		}
		return result;
	}

	/**
	 * Idempotently declares a {@code dynamic_package} (+ implied XMI {@code content_parser}) for {@code nsUri} in
	 * {@code pluginXml}, resolving the EPackage at the jar-relative {@code location}. Unlike {@link #wire}, the
	 * declared nsURI is free (not bound to a migrator's target version), so a split's LEGACY bundle can register
	 * each frozen version it ships for the standalone classpath scan. Idempotent by the declared nsURI. Returns
	 * {@code true} if it changed the file.
	 */
	public static boolean declareDynamicPackage(Path pluginXml, String extensionId, String location, String nsUri)
			throws ScaffoldException, IOException {
		String content = readContentOrNull(pluginXml);
		PluginXmlModel model = modelOf(content);
		if (hasDynamic(model.dynamicPackages(), nsUri)) {
			return false;
		}
		List<DynamicPackage> dynamic = new ArrayList<DynamicPackage>(model.dynamicPackages());
		dynamic.add(new DynamicPackage(extensionId, location, nsUri));
		write(pluginXml, PluginXmlRenderer.reconcile(content,
				new PluginXmlModel(model.generatedPackages(), dynamic, model.migrators(), model.terminal())));
		return true;
	}

	/**
	 * Idempotently declares a <b>generated</b> package for {@code nsUri} in {@code pluginXml} — an {@code
	 * org.eclipse.emf.ecore.generated_package} carrying the generated {@code class} (the {@code <Prefix>Package}
	 * interface) and its {@code genModel} location. Used by a split's LEGACY bundle to register a frozen version
	 * that was generated (codegen ran into the legacy project — the {@code frozenGenmodelModelDirectory} choice),
	 * so the scan discovers it as generated rather than dynamic. Idempotent by the declared nsURI. Returns {@code
	 * true} if it changed the file.
	 */
	public static boolean declareGeneratedPackage(Path pluginXml, String nsUri, String className, String genModelLocation)
			throws ScaffoldException, IOException {
		String content = readContentOrNull(pluginXml);
		PluginXmlModel model = modelOf(content);
		if (hasGenerated(model.generatedPackages(), nsUri)) {
			return false;
		}
		List<GeneratedPackage> generated = new ArrayList<GeneratedPackage>(model.generatedPackages());
		generated.add(new GeneratedPackage(nsUri, className, genModelLocation));
		write(pluginXml, PluginXmlRenderer.reconcile(content,
				new PluginXmlModel(generated, model.dynamicPackages(), model.migrators(), model.terminal())));
		return true;
	}

	/**
	 * Retargets a split LIVING bundle's sole tip {@code dynamic_package} from {@code oldNsUri} to {@code
	 * newNsUri} — the live tip advanced one version, so its declaration must follow while the outgoing version
	 * moves to the legacy bundle. Removes the old declaration, adds the new at the flat {@code location}, and
	 * preserves every other extension. Idempotent (no-op when the new declaration is already present and the old
	 * is gone, or when the versions match). Returns {@code true} if it changed the file.
	 */
	public static boolean retargetLivingDynamicPackage(Path pluginXml, String extensionId, String location,
			String oldNsUri, String newNsUri) throws ScaffoldException, IOException {
		if (oldNsUri.equals(newNsUri)) {
			return false;
		}
		String content = readContentOrNull(pluginXml);
		PluginXmlModel model = modelOf(content);
		List<DynamicPackage> dynamic = new ArrayList<DynamicPackage>();
		boolean removed = false;
		for (DynamicPackage d : model.dynamicPackages()) {
			if (oldNsUri.equals(d.nsUri())) {
				removed = true;
			} else {
				dynamic.add(d);
			}
		}
		boolean hasNew = hasDynamic(dynamic, newNsUri);
		if (!hasNew) {
			dynamic.add(new DynamicPackage(extensionId, location, newNsUri));
		}
		if (!removed && hasNew) {
			return false; // the old is already gone and the new already present — nothing to do
		}
		write(pluginXml, PluginXmlRenderer.reconcile(content,
				new PluginXmlModel(model.generatedPackages(), dynamic, model.migrators(), model.terminal())));
		return true;
	}

	/**
	 * Advances a <b>generated</b> model's living {@code generated_package} registration from {@code oldNsUri} to
	 * {@code newNsUri} — the freeze bumped the living tip, so its {@code <package uri>} must follow, keeping its
	 * {@code class} + {@code genModel} (the tip's, unchanged by a version bump). Without this the tip's generated
	 * registration stays pinned to the initial version and the scan reports the tip as a <em>dynamic</em>-only
	 * package. A no-op for a dynamic model (no {@code generated_package}), when the versions match, or when no
	 * {@code <package>} carries {@code oldNsUri}. Returns {@code true} if it changed the file.
	 */
	public static boolean advanceLivingGeneratedPackage(Path pluginXml, String oldNsUri, String newNsUri)
			throws IOException {
		if (oldNsUri == null || oldNsUri.isEmpty() || oldNsUri.equals(newNsUri)
				|| pluginXml == null || !Files.isRegularFile(pluginXml)) {
			return false;
		}
		String content = new String(Files.readAllBytes(pluginXml), StandardCharsets.UTF_8);
		PluginXmlModel model;
		try {
			model = PluginXmlModel.parse(content);
		} catch (ScaffoldException notAPluginXml) {
			return false;
		}
		List<GeneratedPackage> generated = new ArrayList<GeneratedPackage>();
		boolean found = false;
		for (GeneratedPackage g : model.generatedPackages()) {
			if (oldNsUri.equals(g.nsUri())) {
				generated.add(new GeneratedPackage(newNsUri, g.className(), g.genModel()));
				found = true;
			} else {
				generated.add(g);
			}
		}
		if (!found) {
			return false;
		}
		write(pluginXml, PluginXmlRenderer.reconcile(content,
				new PluginXmlModel(generated, model.dynamicPackages(), model.migrators(), model.terminal())));
		return true;
	}

	// --- terminal-bump helper ---------------------------------------------------------------------------

	/** The outcome of a terminal bump: the (possibly new) terminal plus whether/what changed, for the Result. */
	private static final class TerminalBump {
		final Terminal terminal;
		final boolean bumped;
		final String previous;
		final String next;

		TerminalBump(Terminal terminal, boolean bumped, String previous, String next) {
			this.terminal = terminal;
			this.bumped = bumped;
			this.previous = previous;
			this.next = next;
		}

		static TerminalBump unchanged(Terminal terminal) {
			return new TerminalBump(terminal, false, null, null);
		}
	}

	/**
	 * True when {@code model} declares versions and every one sits at a versioned corpus path ({@code
	 * <dir>/<host>/<segment>/<version>/<file>}), none at a flat {@code <dir>/<file>}, with no terminal.
	 */
	private static boolean isScanAssembled(PluginXmlModel model) {
		if (model.terminal() != null || (model.dynamicPackages().isEmpty() && model.generatedPackages().isEmpty())) {
			return false;
		}
		for (DynamicPackage d : model.dynamicPackages()) {
			if (d.location() == null || d.location().split("/").length < 5) {
				return false;
			}
		}
		for (PluginXmlModel.GeneratedPackage g : model.generatedPackages()) {
			if (g.genModel() == null || g.genModel().split("/").length < 5) {
				return false;
			}
		}
		return true;
	}

	private static TerminalBump bumpTerminal(Terminal current, EvolutionWiringSpec spec) {
		if (current == null) {
			return new TerminalBump(new Terminal(spec.getEvolutionLocation(), spec.getTargetPackageUri()),
					true, null, spec.getTargetPackageUri());
		}
		if (isNsUriNewer(spec.getTargetPackageUri(), current.nsUri())) {
			return new TerminalBump(new Terminal(current.location(), spec.getTargetPackageUri()),
					true, current.nsUri(), spec.getTargetPackageUri());
		}
		return TerminalBump.unchanged(current);
	}

	// --- IO + model helpers -----------------------------------------------------------------------------

	/** Reads {@code pluginXml}, or {@code null} when it is absent; throws when present but not a plugin.xml. */
	private static String readContentOrNull(Path pluginXml) throws ScaffoldException, IOException {
		if (!Files.exists(pluginXml)) {
			return null;
		}
		String content = new String(Files.readAllBytes(pluginXml), StandardCharsets.UTF_8);
		if (content.indexOf("</plugin>") < 0) {
			throw new ScaffoldException("not a plugin.xml (no </plugin>): " + pluginXml);
		}
		return content;
	}

	private static PluginXmlModel modelOf(String content) throws ScaffoldException {
		return content == null ? EMPTY_MODEL : PluginXmlModel.parse(content);
	}

	private static void write(Path pluginXml, String content) throws IOException {
		if (pluginXml.getParent() != null) {
			Files.createDirectories(pluginXml.getParent());
		}
		Files.write(pluginXml, content.getBytes(StandardCharsets.UTF_8));
	}

	private static boolean hasMigrator(List<PluginXmlModel.Migrator> migrators, String sourceUri) {
		for (PluginXmlModel.Migrator m : migrators) {
			if (sourceUri.equals(m.sourcePackageUri())) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasDynamic(List<DynamicPackage> dynamic, String nsUri) {
		for (DynamicPackage d : dynamic) {
			if (nsUri.equals(d.nsUri())) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasGenerated(List<GeneratedPackage> generated, String nsUri) {
		for (GeneratedPackage g : generated) {
			if (nsUri.equals(g.nsUri())) {
				return true;
			}
		}
		return false;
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
