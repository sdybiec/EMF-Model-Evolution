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
}
