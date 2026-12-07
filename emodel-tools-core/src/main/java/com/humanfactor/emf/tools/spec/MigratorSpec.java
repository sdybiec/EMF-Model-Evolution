package com.humanfactor.emf.tools.spec;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.ScaffoldException;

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
	private String nsUriSegment;
	private String copierPackage;
	private String migratorPackage;
	private String copierClassPrefix;
	private String migratorClassPrefix;
	private String copierBaseClass;
	private String migratorBaseClass;

	// Type-safe (generated-model) inputs. When either side is generated, the copier is
	// rendered with typed casts against the compiled model classes instead of reflectively.
	private boolean generatedSource;
	private boolean generatedTarget;
	private String generatedBasePackage;
	private String sourceGeneratedPackage;
	private String targetGeneratedPackage;
	private String generatedClassName;

	// The step's declared locality (L0..L3) for out-of-core migration; null means derive it from the scenarios.
	private String locality;

	// Which copier hook to pre-stub for the step's schema change; default UNSPECIFIED.
	private MigrationScenario scenario = MigrationScenario.UNSPECIFIED;

	// Additional scenarios to pre-stub (beyond the primary) — a delta-shaped copier stubs the hook
	// for every scenario its schema changes imply, not just one. Populated by the reconcile flow.
	private final Set<MigrationScenario> extraScenarios = new LinkedHashSet<MigrationScenario>();

	// Declared renames baked into the generated copier as declareClassRename/declareFeatureRename
	// calls, so a name change is a declaration rather than a hand-written mapToDifferent* override.
	private final List<ClassRename> classRenames = new ArrayList<ClassRename>();
	private final List<FeatureRename> featureRenames = new ArrayList<FeatureRename>();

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

	/**
	 * The nsURI path segment (the framework's {@code packageId}) that sits between the base and the
	 * version. Defaults to {@link #getModelName()} — the green-field convention where the segment is the
	 * model name. Set it explicitly for a brown-field model whose adopted nsURI keeps a segment that is
	 * not the model name (e.g. the EMF sample's {@code .../extlibrary.ecore/<version>}, whose segment
	 * {@code extlibrary.ecore} differs from the model name {@code EXTLibrary}).
	 */
	public String getNsUriSegment() {
		return orElse(nsUriSegment, modelName);
	}

	public MigratorSpec setNsUriSegment(String nsUriSegment) {
		this.nsUriSegment = nsUriSegment;
		return this;
	}

	/** {@code <nsUriBase>/<nsUriSegment>/<version>} (the segment defaults to the model name). */
	public String nsUriFor(String version) {
		return getNsUriBase() + "/" + getNsUriSegment() + "/" + version;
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

	// --- type-safe (generated-model) inputs ---

	/** Whether the source version's model is generated (type-safe) rather than dynamic. */
	public boolean isGeneratedSource() {
		return generatedSource;
	}

	public MigratorSpec setGeneratedSource(boolean generatedSource) {
		this.generatedSource = generatedSource;
		return this;
	}

	/** Whether the target version's model is generated (type-safe) rather than dynamic. */
	public boolean isGeneratedTarget() {
		return generatedTarget;
	}

	public MigratorSpec setGeneratedTarget(boolean generatedTarget) {
		this.generatedTarget = generatedTarget;
		return this;
	}

	/** True when the copier should be rendered type-safe (either side is generated). */
	public boolean isTypeSafe() {
		return generatedSource || generatedTarget;
	}

	/**
	 * The locality the migrator declares with {@code @MigrationLocality}, for out-of-core migration: the one set,
	 * or else {@code L0} when every scenario's pre-stubbed copier is {@linkplain MigrationScenario#isLocal local}
	 * (the plain skeleton is), or else {@code null}, when the scaffold cannot tell and leaves the declaration to
	 * the developer.
	 */
	public String getLocality() {
		if (locality != null) {
			return locality;
		}
		for (MigrationScenario s : getScenarios()) {
			if (!s.isLocal()) {
				return null;
			}
		}
		return "L0";
	}

	/** Whether {@link #getLocality()} was set rather than derived. */
	public boolean isLocalityDeclared() {
		return locality != null;
	}

	/**
	 * Sets the locality to declare, {@code L0} to {@code L3} (case-insensitive); null or blank to derive it.
	 *
	 * @throws IllegalArgumentException for any other value
	 */
	public MigratorSpec setLocality(String locality) {
		if (locality == null || locality.trim().isEmpty()) {
			this.locality = null;
			return this;
		}
		String normalized = locality.trim().toUpperCase();
		if (!normalized.matches("L[0-3]")) {
			throw new IllegalArgumentException("locality must be L0, L1, L2 or L3, not '" + locality + "'");
		}
		this.locality = normalized;
		return this;
	}

	/** The migration scenario that selects which copier hook is pre-stubbed; never null. */
	public MigrationScenario getScenario() {
		return scenario == null ? MigrationScenario.UNSPECIFIED : scenario;
	}

	public MigratorSpec setScenario(MigrationScenario scenario) {
		this.scenario = scenario;
		return this;
	}

	/** Adds a scenario to pre-stub beyond the primary {@link #getScenario()} (ignores null/UNSPECIFIED). */
	public MigratorSpec addScenario(MigrationScenario scenario) {
		if (scenario != null && scenario != MigrationScenario.UNSPECIFIED) {
			extraScenarios.add(scenario);
		}
		return this;
	}

	/**
	 * Every distinct scenario to pre-stub — the primary {@link #getScenario()} (if not
	 * {@code UNSPECIFIED}) plus any {@link #addScenario added} ones, in a stable order. Empty when
	 * only {@code UNSPECIFIED} is set. A delta-shaped copier stubs one hook per entry.
	 */
	public Set<MigrationScenario> getScenarios() {
		Set<MigrationScenario> all = new LinkedHashSet<MigrationScenario>();
		if (scenario != null && scenario != MigrationScenario.UNSPECIFIED) {
			all.add(scenario);
		}
		all.addAll(extraScenarios);
		return all;
	}

	/** Base Java package the generated model classes live under (their leaf package adds the version). */
	public String getGeneratedBasePackage() {
		return generatedBasePackage;
	}

	public MigratorSpec setGeneratedBasePackage(String generatedBasePackage) {
		this.generatedBasePackage = generatedBasePackage;
		return this;
	}

	/** Root generated class simple name; default {@code <ModelName>} (e.g. {@code Library}). */
	public String getGeneratedClassName() {
		return orElse(generatedClassName, modelName);
	}

	public MigratorSpec setGeneratedClassName(String generatedClassName) {
		this.generatedClassName = generatedClassName;
		return this;
	}

	/**
	 * Java package of the <b>source</b> version's generated model; default
	 * {@code <generatedBasePackage>.<modelname><digits>} (e.g. {@code ….model.library110}).
	 */
	public String getSourceGeneratedPackage() {
		return orElse(sourceGeneratedPackage, generatedPackageFor(sourceVersion));
	}

	public MigratorSpec setSourceGeneratedPackage(String sourceGeneratedPackage) {
		this.sourceGeneratedPackage = sourceGeneratedPackage;
		return this;
	}

	/** Java package of the <b>target</b> version's generated model; same convention as the source. */
	public String getTargetGeneratedPackage() {
		return orElse(targetGeneratedPackage, generatedPackageFor(targetVersion));
	}

	public MigratorSpec setTargetGeneratedPackage(String targetGeneratedPackage) {
		this.targetGeneratedPackage = targetGeneratedPackage;
		return this;
	}

	/**
	 * The conventional generated package for a version, or null if it cannot be derived
	 * (no {@code generatedBasePackage}, or a malformed version). Callers that require it
	 * validate up front; this stays null-tolerant so the getters compose.
	 */
	private String generatedPackageFor(String version) {
		if (generatedBasePackage == null || generatedBasePackage.trim().isEmpty() || modelName == null
				|| version == null) {
			return null;
		}
		try {
			return generatedBasePackage + "." + modelName.toLowerCase() + Version.parse(version).compact();
		} catch (ScaffoldException e) {
			return null;
		}
	}

	private static String orElse(String value, String fallback) {
		return (value == null || value.trim().isEmpty()) ? fallback : value;
	}

	// --- declared renames ---

	/**
	 * Declares that the class {@code oldName} was renamed to {@code newName} in the target version.
	 * Baked into the generated copier as a {@code declareClassRename(...)} call.
	 */
	public MigratorSpec addClassRename(String oldName, String newName) {
		classRenames.add(new ClassRename(oldName, newName));
		return this;
	}

	/**
	 * Declares that the feature {@code oldName} on source class {@code eClassName} was renamed to
	 * {@code newName} in the target version. Baked into the generated copier as a
	 * {@code declareFeatureRename(...)} call. The class name is the source (old) name.
	 */
	public MigratorSpec addFeatureRename(String eClassName, String oldName, String newName) {
		featureRenames.add(new FeatureRename(eClassName, oldName, newName));
		return this;
	}

	public List<ClassRename> getClassRenames() {
		return classRenames;
	}

	public List<FeatureRename> getFeatureRenames() {
		return featureRenames;
	}

	/** True when any class or feature rename has been declared. */
	public boolean hasRenames() {
		return !classRenames.isEmpty() || !featureRenames.isEmpty();
	}

	/** A declared class rename: {@code oldName} → {@code newName}. */
	public static final class ClassRename {
		private final String oldName;
		private final String newName;

		public ClassRename(String oldName, String newName) {
			this.oldName = oldName;
			this.newName = newName;
		}

		public String getOldName() {
			return oldName;
		}

		public String getNewName() {
			return newName;
		}
	}

	/** A declared feature rename on a source class: {@code eClassName.oldName} → {@code newName}. */
	public static final class FeatureRename {
		private final String eClassName;
		private final String oldName;
		private final String newName;

		public FeatureRename(String eClassName, String oldName, String newName) {
			this.eClassName = eClassName;
			this.oldName = oldName;
			this.newName = newName;
		}

		public String getEClassName() {
			return eClassName;
		}

		public String getOldName() {
			return oldName;
		}

		public String getNewName() {
			return newName;
		}
	}
}
