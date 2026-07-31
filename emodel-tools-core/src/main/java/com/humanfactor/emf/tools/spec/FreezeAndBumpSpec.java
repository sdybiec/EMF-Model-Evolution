package com.humanfactor.emf.tools.spec;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Inputs for a composite <b>freeze-and-bump</b> version add (see
 * {@link FreezeAndBumpEngine}). This is the "live application" version workflow: the
 * newest schema is the <i>living</i> model your code compiles against — always the current
 * version, kept version-free in its path and package name (its version carried by its
 * nsURI, which the bump advances) — and each older version is preserved as a frozen,
 * version-suffixed snapshot a migrator can still read.
 *
 * <p>Only {@link #modelName}, {@link #newVersion}, {@link #basePackage} and
 * {@link #livingEcore} are required; the outgoing version, nsURI base and living package
 * name are read from the living Ecore, and everything else has a convention default.
 */
public final class FreezeAndBumpSpec {

	private String modelName;
	private String newVersion;
	private String basePackage;
	private String migrationBasePackage;
	private Path livingEcore;

	// Optional.
	private Path livingGenmodel;
	private final List<Path> additionalEcores = new ArrayList<Path>();
	private Path modelDirectory;   // corpus root the frozen snapshot is written under
	private Path outputDirectory;  // Java source root the migrator pair is written under
	private String frozenGenmodelModelDirectory; // Eclipse modelDirectory to stamp into frozen genmodels
	private String frozenGenmodelComplianceLevel; // EMF complianceLevel to stamp into frozen genmodels
	private MigrationScenario scenario = MigrationScenario.UNSPECIFIED;
	private boolean overwrite;
	private boolean repointPrevious = true;
	private CopierStyle copierStyle = CopierStyle.TYPESAFE;
	private boolean freezeOnly;
	private Path pluginXml;   // optional: register the migrator + bump terminal uri here
	private Path migrationPluginXml;   // optional (split): the migrator goes here; pluginXml gets only the terminal bump
	private Path legacyPluginXml;   // optional (split): the just-frozen version's dynamic_package is declared here
	private EModelProjectSpec.PackagingStyle packaging;   // optional: how a wired plugin.xml ships (else a layout heuristic)

	public String getModelName() {
		return modelName;
	}

	public FreezeAndBumpSpec setModelName(String modelName) {
		this.modelName = modelName;
		return this;
	}

	/** The new version the living model is bumped to (must exceed the outgoing version). */
	public String getNewVersion() {
		return newVersion;
	}

	public FreezeAndBumpSpec setNewVersion(String newVersion) {
		this.newVersion = newVersion;
		return this;
	}

	/** The Java base package shared by the living package and the frozen snapshots. */
	public String getBasePackage() {
		return basePackage;
	}

	public FreezeAndBumpSpec setBasePackage(String basePackage) {
		this.basePackage = basePackage;
		return this;
	}

	/**
	 * The Java base package the <b>migration code</b> (the scaffolded copier/migrator pair) is written under —
	 * distinct from {@link #basePackage} (the generated model <i>types</i> the copiers cast to and import) when
	 * a native-PDE split gives the migration project its own package (= its Bundle-SymbolicName, e.g. {@code
	 * org.eclipse.emf.examples.library.migration}). Defaults to {@link #basePackage} — the single-project and
	 * Maven/Tycho-split behaviour, where the migration code shares the model's package. The re-point and
	 * migrator-lookup use this to locate the copier/migrator classes, while the type-safe copier's imports and
	 * casts keep resolving against {@link #basePackage}.
	 */
	public String getMigrationBasePackage() {
		return migrationBasePackage != null && !migrationBasePackage.trim().isEmpty()
				? migrationBasePackage.trim() : basePackage;
	}

	public FreezeAndBumpSpec setMigrationBasePackage(String migrationBasePackage) {
		this.migrationBasePackage = migrationBasePackage;
		return this;
	}

	/** The living model's {@code .ecore}: it is snapshotted, then its nsURI is bumped in place. */
	public Path getLivingEcore() {
		return livingEcore;
	}

	public FreezeAndBumpSpec setLivingEcore(Path livingEcore) {
		this.livingEcore = livingEcore;
		return this;
	}

	/** The living model's {@code .genmodel}; copied alongside the frozen Ecore when present. */
	public Path getLivingGenmodel() {
		return livingGenmodel;
	}

	public FreezeAndBumpSpec setLivingGenmodel(Path livingGenmodel) {
		this.livingGenmodel = livingGenmodel;
		return this;
	}

	/**
	 * Dependent-package Ecores of a multi-package model (e.g. a {@code person.ecore}
	 * referenced by the primary {@code library.ecore}). Each is frozen at its own current
	 * version into its own {@code <host>/<Package>/<version>/} snapshot and is <b>not</b>
	 * bumped; the shared genmodel's references to them are retargeted to the frozen dirs.
	 * A dependent that itself changes gets its own {@code freeze-and-bump} run.
	 */
	public List<Path> getAdditionalEcores() {
		return additionalEcores;
	}

	public FreezeAndBumpSpec setAdditionalEcores(List<Path> ecores) {
		additionalEcores.clear();
		if (ecores != null) {
			additionalEcores.addAll(ecores);
		}
		return this;
	}

	public FreezeAndBumpSpec addAdditionalEcore(Path ecore) {
		if (ecore != null) {
			additionalEcores.add(ecore);
		}
		return this;
	}

	/** Corpus model root the frozen {@code <host>/<Model>/<oldVersion>/} snapshot goes under. */
	public Path getModelDirectory() {
		return modelDirectory;
	}

	public FreezeAndBumpSpec setModelDirectory(Path modelDirectory) {
		this.modelDirectory = modelDirectory;
		return this;
	}

	/** Java source root the copier/migrator pair is written under. */
	public Path getOutputDirectory() {
		return outputDirectory;
	}

	public FreezeAndBumpSpec setOutputDirectory(Path outputDirectory) {
		this.outputDirectory = outputDirectory;
		return this;
	}

	/**
	 * Option B (living/legacy split, {@code docs/EModel-Living-Legacy-Split-Design.md}): the Eclipse
	 * {@code modelDirectory} to stamp into each frozen snapshot's {@code .genmodel} — e.g. {@code
	 * /widget-legacy/src/main/java} — so running codegen on the frozen genmodel emits the version-stamped
	 * generated types into the <b>legacy</b> project rather than the living project the genmodel was
	 * copied from. Combine with a {@link #setModelDirectory(Path) modelDirectory} under the legacy
	 * project and an {@link #setOutputDirectory(Path) outputDirectory} under the migration project to
	 * route a freeze-and-bump across the three-project split. {@code null}/blank (default) keeps the
	 * copied genmodel's {@code modelDirectory} — the single-project behaviour, where the frozen types
	 * land beside the living ones. Ignored for a dynamic freeze (no genmodel supplied).
	 */
	public String getFrozenGenmodelModelDirectory() {
		return frozenGenmodelModelDirectory;
	}

	public FreezeAndBumpSpec setFrozenGenmodelModelDirectory(String frozenGenmodelModelDirectory) {
		this.frozenGenmodelModelDirectory = frozenGenmodelModelDirectory;
		return this;
	}

	/**
	 * Option B: the EMF {@code complianceLevel} to stamp into the frozen snapshot's {@code .genmodel} (e.g.
	 * {@code 17.0}) — so running codegen on it emits a bundle whose {@code Bundle-RequiredExecutionEnvironment}
	 * matches (e.g. {@code JavaSE-17}), instead of inheriting the living genmodel's (an old EMF sample can be
	 * {@code 5.0} → {@code J2SE-1.5}). Paired with {@link #getFrozenGenmodelModelDirectory()}, which also
	 * re-identifies the frozen genmodel's {@code modelPluginID} as the legacy bundle so codegen writes the
	 * legacy {@code Bundle-SymbolicName}. {@code null}/blank (default) keeps the copied genmodel's compliance.
	 * Ignored for a dynamic freeze (no genmodel).
	 */
	public String getFrozenGenmodelComplianceLevel() {
		return frozenGenmodelComplianceLevel;
	}

	public FreezeAndBumpSpec setFrozenGenmodelComplianceLevel(String frozenGenmodelComplianceLevel) {
		this.frozenGenmodelComplianceLevel = frozenGenmodelComplianceLevel;
		return this;
	}

	/** Scenario passed through to the scaffolded migrator's copier; never null. */
	public MigrationScenario getScenario() {
		return scenario == null ? MigrationScenario.UNSPECIFIED : scenario;
	}

	public FreezeAndBumpSpec setScenario(MigrationScenario scenario) {
		this.scenario = scenario;
		return this;
	}

	public boolean isOverwrite() {
		return overwrite;
	}

	public FreezeAndBumpSpec setOverwrite(boolean overwrite) {
		this.overwrite = overwrite;
		return this;
	}

	/**
	 * Whether to re-point the previous terminal copier to the just-frozen snapshot as part of the
	 * bump (default {@code true}). A type-safe copier targets the version-free living package; once
	 * this bump advances that package to the new version, the previous step's copier — which must
	 * still produce the <i>outgoing</i> version — would cast to the wrong (moved) type. Re-pointing
	 * rewrites its living-package references to the frozen snapshot package so it stays type-safe
	 * against a name that no longer moves. Set {@code false} to leave it (e.g. if you keep earlier
	 * steps reflective by hand).
	 */
	public boolean isRepointPrevious() {
		return repointPrevious;
	}

	public FreezeAndBumpSpec setRepointPrevious(boolean repointPrevious) {
		this.repointPrevious = repointPrevious;
		return this;
	}

	/**
	 * The style of the scaffolded copier: {@link CopierStyle#TYPESAFE} (default — cast to the
	 * generated classes for compiler-checked accessors) or {@link CopierStyle#REFLECTIVE} (read/write
	 * via {@code ReflectiveEMFUtils}, no generated imports). Reflective copiers are not pinned to a
	 * package name, so they never need re-pointing on a later bump; choose them for steps you intend
	 * to hand-maintain across a long lineage. Never null.
	 */
	public CopierStyle getCopierStyle() {
		return copierStyle == null ? CopierStyle.TYPESAFE : copierStyle;
	}

	public FreezeAndBumpSpec setCopierStyle(CopierStyle copierStyle) {
		this.copierStyle = copierStyle;
		return this;
	}

	/**
	 * Freeze-only: snapshot the living model at its <i>current</i> version and stop — no nsURI bump,
	 * no migrator, no re-point (there is no predecessor). Used to materialize a brown-field
	 * <b>baseline</b> snapshot (and, with codegen, its generated types) up front; {@code newVersion}
	 * is not required in this mode. Idempotent with a later {@code freeze-and-bump}, which finds the
	 * snapshot already present. Default {@code false}.
	 */
	public boolean isFreezeOnly() {
		return freezeOnly;
	}

	public FreezeAndBumpSpec setFreezeOnly(boolean freezeOnly) {
		this.freezeOnly = freezeOnly;
		return this;
	}

	/**
	 * Optional {@code plugin.xml} to register the freeze-and-bump's migrator in: when set (and not
	 * freeze-only), the engine adds the {@code <migrator>} element and bumps the {@code emodel_evolution}
	 * terminal {@code uri} to the new version via {@link EvolutionWiringEngine}. {@code null} (default)
	 * leaves {@code plugin.xml} untouched.
	 */
	public Path getPluginXml() {
		return pluginXml;
	}

	public FreezeAndBumpSpec setPluginXml(Path pluginXml) {
		this.pluginXml = pluginXml;
		return this;
	}

	/**
	 * Optional (living/legacy/migration split): the <b>migration</b> bundle's {@code plugin.xml} to register
	 * the {@code <migrator>} in — because the migrator class lives in the migration bundle, and an extension
	 * can only load a class from its own bundle. When set (and not freeze-only), the migrator declaration goes
	 * here and {@link #getPluginXml()} (the living bundle) receives only the terminal {@code emodel_evolution}
	 * uri bump. {@code null} (default, single-project): the migrator + terminal both go to {@link #getPluginXml()}.
	 */
	public Path getMigrationPluginXml() {
		return migrationPluginXml;
	}

	public FreezeAndBumpSpec setMigrationPluginXml(Path migrationPluginXml) {
		this.migrationPluginXml = migrationPluginXml;
		return this;
	}

	/**
	 * Optional (living/legacy/migration split): the <b>legacy</b> bundle's {@code plugin.xml} to declare the
	 * just-frozen outgoing version's {@code dynamic_package} + {@code content_parser} in — the frozen ecore
	 * ships in the legacy bundle, so that is where its EPackage must be registered for the standalone classpath
	 * scan. When set (and not freeze-only), freeze-and-bump appends the outgoing version here and retargets
	 * {@link #getPluginXml()} (the living bundle) to the new tip version. {@code null} (default): no legacy
	 * package registration (single project, or a caller that manages plugin.xml itself).
	 */
	public Path getLegacyPluginXml() {
		return legacyPluginXml;
	}

	public FreezeAndBumpSpec setLegacyPluginXml(Path legacyPluginXml) {
		this.legacyPluginXml = legacyPluginXml;
		return this;
	}

	/**
	 * The bundle packaging, used to decide how a wired {@code plugin.xml} ships (native PDE lists it in {@code
	 * bin.includes}; Maven/Tycho ship it via the resources copy) — see {@link BundleLayout}. Optional: when {@code
	 * null} the engine falls back to a layout heuristic (a {@code build.properties} sitting beside the {@code
	 * plugin.xml} marks a native-PDE bundle).
	 */
	public EModelProjectSpec.PackagingStyle getPackaging() {
		return packaging;
	}

	public FreezeAndBumpSpec setPackaging(EModelProjectSpec.PackagingStyle packaging) {
		this.packaging = packaging;
		return this;
	}
}
