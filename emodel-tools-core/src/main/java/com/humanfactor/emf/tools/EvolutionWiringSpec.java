package com.humanfactor.emf.tools;

/**
 * The inputs for wiring one migrator step into a project's {@code plugin.xml} — the registration
 * that {@code new-migrator}/{@code reconcile-migrator} scaffold today but leave to the developer,
 * causing the migrator list and the code-side evolution builder to drift apart.
 *
 * @see EvolutionWiringEngine
 */
public final class EvolutionWiringSpec {

	private String migratorId;
	private String migratorClass;
	private String sourcePackageUri;
	private String targetPackageUri;
	private String evolutionLocation;
	private boolean bumpTerminalUri = true;
	private String dynamicPackageId;
	private String dynamicPackageLocation;

	/** The {@code <migrator id="...">} — a stable, unique id. */
	public String getMigratorId() {
		return migratorId;
	}

	public EvolutionWiringSpec setMigratorId(String migratorId) {
		this.migratorId = migratorId;
		return this;
	}

	/** Fully-qualified migrator class ({@code <migrator migrator="...">}). */
	public String getMigratorClass() {
		return migratorClass;
	}

	public EvolutionWiringSpec setMigratorClass(String migratorClass) {
		this.migratorClass = migratorClass;
		return this;
	}

	public String getSourcePackageUri() {
		return sourcePackageUri;
	}

	public EvolutionWiringSpec setSourcePackageUri(String sourcePackageUri) {
		this.sourcePackageUri = sourcePackageUri;
		return this;
	}

	public String getTargetPackageUri() {
		return targetPackageUri;
	}

	public EvolutionWiringSpec setTargetPackageUri(String targetPackageUri) {
		this.targetPackageUri = targetPackageUri;
		return this;
	}

	/** {@code location} of the persisted {@code emodel_evolution} resource; used only when creating it. */
	public String getEvolutionLocation() {
		return evolutionLocation == null || evolutionLocation.trim().isEmpty() ? "library.evolution" : evolutionLocation;
	}

	public EvolutionWiringSpec setEvolutionLocation(String evolutionLocation) {
		this.evolutionLocation = evolutionLocation;
		return this;
	}

	/** Whether to bump the {@code emodel_evolution} resource {@code uri} to the target when it is newer. */
	public boolean isBumpTerminalUri() {
		return bumpTerminalUri;
	}

	public EvolutionWiringSpec setBumpTerminalUri(boolean bumpTerminalUri) {
		this.bumpTerminalUri = bumpTerminalUri;
		return this;
	}

	/**
	 * The {@code id} of the {@code org.eclipse.emf.ecore.dynamic_package} extension to declare for the
	 * target version (paired with {@link #getDynamicPackageLocation()}). Set both to also register the
	 * target version's package for the runtime scan (a dynamic model's versions are discovered from
	 * these declarations); leave unset to touch only the migrator + terminal uri.
	 */
	public String getDynamicPackageId() {
		return dynamicPackageId;
	}

	public EvolutionWiringSpec setDynamicPackageId(String dynamicPackageId) {
		this.dynamicPackageId = dynamicPackageId;
		return this;
	}

	/** The {@code <resource location>} (bundle-root-relative {@code .ecore} path) for the target version's
	 *  {@code dynamic_package}. Set together with {@link #getDynamicPackageId()}. */
	public String getDynamicPackageLocation() {
		return dynamicPackageLocation;
	}

	public EvolutionWiringSpec setDynamicPackageLocation(String dynamicPackageLocation) {
		this.dynamicPackageLocation = dynamicPackageLocation;
		return this;
	}
}
