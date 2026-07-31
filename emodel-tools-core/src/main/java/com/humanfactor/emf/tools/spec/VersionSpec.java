package com.humanfactor.emf.tools.spec;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.project.ProjectLayout;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * The inputs for scaffolding the <b>model side</b> of a new EModel version: the
 * versioned {@code .ecore} (and, for a generated version, the matching
 * {@code .genmodel}) under the corpus directory layout.
 *
 * <p>Only {@link #modelName} and {@link #version} are required; every other value
 * has a convention-based default derived from those (see the getters), mirroring the
 * Library corpus so the files land where a scanning evolution builder expects them.
 * {@link #basePackage} is additionally required when {@link #isGenerated() generated}
 * is true (the genmodel needs it).
 *
 * @see VersionScaffold
 */
public final class VersionSpec {

	private String modelName;
	private String version;
	private boolean generated;

	// Optional overrides — null means "use the convention default".
	private String nsUriBase;
	private String nsUriSegment;
	private String rootClassName;
	private String packageName;
	private String nsPrefix;
	private String modelFileBaseName;
	private String basePackage;

	// --- required inputs ---

	public String getModelName() {
		return modelName;
	}

	public VersionSpec setModelName(String modelName) {
		this.modelName = modelName;
		return this;
	}

	public String getVersion() {
		return version;
	}

	public VersionSpec setVersion(String version) {
		this.version = version;
		return this;
	}

	/** Whether to also emit a {@code .genmodel} skeleton (generated versions). */
	public boolean isGenerated() {
		return generated;
	}

	public VersionSpec setGenerated(boolean generated) {
		this.generated = generated;
		return this;
	}

	// --- derived, override-able ---

	/** nsURI base; default {@code http://www.humanfactor.com}. */
	public String getNsUriBase() {
		return orElse(nsUriBase, "http://www.humanfactor.com");
	}

	public VersionSpec setNsUriBase(String nsUriBase) {
		this.nsUriBase = nsUriBase;
		return this;
	}

	/**
	 * The nsURI path segment (the framework's {@code packageId}) between the base and the version;
	 * defaults to {@link #getModelName()}. Set it for a brown-field model whose adopted nsURI keeps a
	 * segment that is not the model name (e.g. the EMF sample's {@code .../extlibrary.ecore/<version>}).
	 */
	public String getNsUriSegment() {
		return orElse(nsUriSegment, modelName);
	}

	public VersionSpec setNsUriSegment(String nsUriSegment) {
		this.nsUriSegment = nsUriSegment;
		return this;
	}

	/** {@code <nsUriBase>/<nsUriSegment>/<version>} (the segment defaults to the model name). */
	public String getNsUri() {
		return getNsUriBase() + "/" + getNsUriSegment() + "/" + version;
	}

	/**
	 * The corpus grouping directory for {@link #getNsUriBase()} — its authority (e.g.
	 * {@code www.humanfactor.com}), or the base's last path segment when the nsURI has no authority. See
	 * {@link ProjectLayout#corpusHost(String)}.
	 */
	public String getHost() {
		return ProjectLayout.corpusHost(getNsUriBase());
	}

	/** The root {@code EClass} in the skeleton; default {@code <ModelName>}. */
	public String getRootClassName() {
		return orElse(rootClassName, modelName);
	}

	public VersionSpec setRootClassName(String rootClassName) {
		this.rootClassName = rootClassName;
		return this;
	}

	/** The Ecore package {@code name}; default {@code <modelname><digits>} e.g. {@code library215}. */
	public String getPackageName() throws ScaffoldException {
		return orElse(packageName, modelName.toLowerCase() + Version.parse(version).compact());
	}

	public VersionSpec setPackageName(String packageName) {
		this.packageName = packageName;
		return this;
	}

	/** The Ecore {@code nsPrefix}; default equals {@link #getPackageName()}. */
	public String getNsPrefix() throws ScaffoldException {
		return orElse(nsPrefix, getPackageName());
	}

	public VersionSpec setNsPrefix(String nsPrefix) {
		this.nsPrefix = nsPrefix;
		return this;
	}

	/** The file base name; default {@code <modelname>}, giving {@code library.ecore}/{@code library.genmodel}. */
	public String getModelFileBaseName() {
		return orElse(modelFileBaseName, modelName == null ? null : modelName.toLowerCase());
	}

	public VersionSpec setModelFileBaseName(String modelFileBaseName) {
		this.modelFileBaseName = modelFileBaseName;
		return this;
	}

	/** Base Java package for the genmodel (required when {@link #isGenerated()}). */
	public String getBasePackage() {
		return basePackage;
	}

	public VersionSpec setBasePackage(String basePackage) {
		this.basePackage = basePackage;
		return this;
	}

	private static String orElse(String value, String fallback) {
		return (value == null || value.trim().isEmpty()) ? fallback : value;
	}
}
