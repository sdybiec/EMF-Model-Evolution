package com.humanfactor.emf.tools;

/**
 * The inputs for scaffolding a brand-new EModel project ({@link ProjectScaffold}) — the same
 * constants the Maven archetype collects. Fluent setters; all values are plain strings so the engine
 * stays JDK-only and UI-agnostic (the Eclipse New Project wizard and a headless caller populate the
 * same spec).
 */
public final class EModelProjectSpec {

	private String groupId = "com.example";
	private String artifactId = "my-model";
	private String basePackage = "com.example.mymodel";
	private String modelName = "MyModel";
	private String initialVersion = "1.0.0";
	private String nsUriBase = "http://www.example.com";
	private String host = "www.example.com";
	private String modelFileBaseName = "model";
	private boolean generated = false;
	private boolean example = false;
	private boolean split = false;
	private String emodelVersion = "1.0.0-SNAPSHOT";

	public String getGroupId() {
		return groupId;
	}

	public EModelProjectSpec setGroupId(String groupId) {
		this.groupId = groupId;
		return this;
	}

	public String getArtifactId() {
		return artifactId;
	}

	public EModelProjectSpec setArtifactId(String artifactId) {
		this.artifactId = artifactId;
		return this;
	}

	public String getBasePackage() {
		return basePackage;
	}

	public EModelProjectSpec setBasePackage(String basePackage) {
		this.basePackage = basePackage;
		return this;
	}

	public String getModelName() {
		return modelName;
	}

	public EModelProjectSpec setModelName(String modelName) {
		this.modelName = modelName;
		return this;
	}

	public String getInitialVersion() {
		return initialVersion;
	}

	public EModelProjectSpec setInitialVersion(String initialVersion) {
		this.initialVersion = initialVersion;
		return this;
	}

	public String getNsUriBase() {
		return nsUriBase;
	}

	public EModelProjectSpec setNsUriBase(String nsUriBase) {
		this.nsUriBase = nsUriBase;
		return this;
	}

	public String getHost() {
		return host;
	}

	public EModelProjectSpec setHost(String host) {
		this.host = host;
		return this;
	}

	/** The Ecore file base name, also the instance file extension by convention (e.g. {@code model}). */
	public String getModelFileBaseName() {
		return modelFileBaseName;
	}

	public EModelProjectSpec setModelFileBaseName(String modelFileBaseName) {
		this.modelFileBaseName = modelFileBaseName;
		return this;
	}

	/** Whether the initial version ships a genmodel (a generated model) or is dynamic ({@code .ecore}-only). */
	public boolean isGenerated() {
		return generated;
	}

	public EModelProjectSpec setGenerated(boolean generated) {
		this.generated = generated;
		return this;
	}

	/**
	 * Whether to pre-populate a small runnable example instead of the bare skeleton: a concrete
	 * {@code <Model>} containing {@code Item}s, a second version that adds {@code Item.quantity}, and the
	 * generated migrator for that step. The example is always a dynamic ({@code .ecore}-only) model, so
	 * it compiles as-is without codegen.
	 */
	public boolean isExample() {
		return example;
	}

	public EModelProjectSpec setExample(boolean example) {
		this.example = example;
		return this;
	}

	/**
	 * Whether to scaffold the Option B <b>living/legacy/migration</b> split: a three-module reactor whose
	 * {@code model/} module is the living tip, with sibling {@code legacy/} (frozen versions + their
	 * generated code) and {@code migration/} (copiers, migrators, the evolution builder) modules that
	 * {@code freeze-and-bump} populates going forward. A fresh split project starts with the living tip and
	 * empty legacy/migration modules. Off (default) keeps the single-project layout. See
	 * {@code docs/EModel-Living-Legacy-Split-Design.md}.
	 */
	public boolean isSplit() {
		return split;
	}

	public EModelProjectSpec setSplit(boolean split) {
		this.split = split;
		return this;
	}

	public String getEmodelVersion() {
		return emodelVersion;
	}

	public EModelProjectSpec setEmodelVersion(String emodelVersion) {
		this.emodelVersion = emodelVersion;
		return this;
	}

	/** The nsURI shared by every version, minus the version segment: {@code <nsUriBase>/<modelName>}. */
	public String nsUriVersionPrefix() {
		String base = nsUriBase.endsWith("/") ? nsUriBase.substring(0, nsUriBase.length() - 1) : nsUriBase;
		return base + "/" + modelName;
	}

	/** The initial version's nsURI: {@code <nsUriBase>/<modelName>/<initialVersion>}. */
	public String initialNsUri() {
		return nsUriVersionPrefix() + "/" + initialVersion;
	}
}
