package com.humanfactor.emf.tools;

/**
 * The inputs for scaffolding a migrator + copier pair for one version step.
 *
 * <p>Only {@link #modelName}, {@link #sourceVersion}, {@link #targetVersion} and
 * {@link #basePackage} are required; every other value has a convention-based
 * default derived from those (see the getters), so the common case needs four
 * inputs. All defaults mirror the Library corpus so generated classes are
 * discovered by a scanning evolution builder without further wiring.
 */
public final class MigratorSpec {

	private String modelName;
	private String sourceVersion;
	private String targetVersion;
	private String basePackage;

	// Optional overrides — null means "use the convention default".
	private String nsUriBase;
	private String copierPackage;
	private String migratorPackage;
	private String copierClassPrefix;
	private String migratorClassPrefix;
	private String copierBaseClass;
	private String migratorBaseClass;

	// --- required inputs ---

	public String getModelName() {
		return modelName;
	}

	public MigratorSpec setModelName(String modelName) {
		this.modelName = modelName;
		return this;
	}

	public String getSourceVersion() {
		return sourceVersion;
	}

	public MigratorSpec setSourceVersion(String sourceVersion) {
		this.sourceVersion = sourceVersion;
		return this;
	}

	public String getTargetVersion() {
		return targetVersion;
	}

	public MigratorSpec setTargetVersion(String targetVersion) {
		this.targetVersion = targetVersion;
		return this;
	}

	public String getBasePackage() {
		return basePackage;
	}

	public MigratorSpec setBasePackage(String basePackage) {
		this.basePackage = basePackage;
		return this;
	}

	// --- derived, override-able ---

	/** nsURI base; default {@code http://www.humanfactor.com}. */
	public String getNsUriBase() {
		return orElse(nsUriBase, "http://www.humanfactor.com");
	}

	public MigratorSpec setNsUriBase(String nsUriBase) {
		this.nsUriBase = nsUriBase;
		return this;
	}

	/** {@code <nsUriBase>/<ModelName>/<version>}. */
	public String nsUriFor(String version) {
		return getNsUriBase() + "/" + modelName + "/" + version;
	}

	/** Package for the generated copier; default {@code <basePackage>.upgrade}. */
	public String getCopierPackage() {
		return orElse(copierPackage, basePackage + ".upgrade");
	}

	public MigratorSpec setCopierPackage(String copierPackage) {
		this.copierPackage = copierPackage;
		return this;
	}

	/** Package for the generated migrator; default {@code <basePackage>.migrator}. */
	public String getMigratorPackage() {
		return orElse(migratorPackage, basePackage + ".migrator");
	}

	public MigratorSpec setMigratorPackage(String migratorPackage) {
		this.migratorPackage = migratorPackage;
		return this;
	}

	/** Copier class-name prefix; default {@code <ModelName>UpgradeNameMatchingCopier}. */
	public String getCopierClassPrefix() {
		return orElse(copierClassPrefix, modelName + "UpgradeNameMatchingCopier");
	}

	public MigratorSpec setCopierClassPrefix(String copierClassPrefix) {
		this.copierClassPrefix = copierClassPrefix;
		return this;
	}

	/** Migrator class-name prefix; default {@code <ModelName>Migrator}. */
	public String getMigratorClassPrefix() {
		return orElse(migratorClassPrefix, modelName + "Migrator");
	}

	public MigratorSpec setMigratorClassPrefix(String migratorClassPrefix) {
		this.migratorClassPrefix = migratorClassPrefix;
		return this;
	}

	/**
	 * Copier base class (simple name in {@link #getCopierPackage()}, or a fully
	 * qualified name). Default {@code Base<ModelName>VersionCopier}.
	 */
	public String getCopierBaseClass() {
		return orElse(copierBaseClass, "Base" + modelName + "VersionCopier");
	}

	public MigratorSpec setCopierBaseClass(String copierBaseClass) {
		this.copierBaseClass = copierBaseClass;
		return this;
	}

	/** Migrator base class; default the framework's {@code CopierMigrator}. */
	public String getMigratorBaseClass() {
		return orElse(migratorBaseClass, "com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator");
	}

	public MigratorSpec setMigratorBaseClass(String migratorBaseClass) {
		this.migratorBaseClass = migratorBaseClass;
		return this;
	}

	private static String orElse(String value, String fallback) {
		return (value == null || value.trim().isEmpty()) ? fallback : value;
	}
}
