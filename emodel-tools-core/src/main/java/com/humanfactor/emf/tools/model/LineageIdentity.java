package com.humanfactor.emf.tools.model;

/**
 * Caller-supplied identity for {@link LineageImporter} — the authoritative model facts a project's owner
 * (e.g. a {@code FreezeAndBumpSpec}) already knows, so the importer need not re-derive them from one
 * bundle's {@code plugin.xml}. Every field is <b>optional</b>: a non-null value overrides what the importer
 * would otherwise reconstruct, a null value falls back to reconstruction.
 *
 * <p>This exists because a few identity facts cannot always be recovered from the registrations alone — most
 * sharply the case-sensitive {@code modelName}, which the importer recovers from a {@code dynamic_package} id
 * or a migrator class and cannot recover from a living bundle that has neither (a generated tip with only a
 * terminal). Supplying identity removes that fragility. See {@code
 * docs/EModel-V2-Model-Driven-Generation-Design.md} §13.3.
 */
public final class LineageIdentity {

	/** The empty identity — override nothing, reconstruct everything (the plain-import behavior). */
	public static final LineageIdentity NONE = builder().build();

	private final String base;
	private final String segment;
	private final String modelName;
	private final String basePackage;
	private final String migrationBasePackage;
	private final String rootPackageName;
	private final String genPackagePrefix;
	private final String fileBaseName;
	private final String fileExtension;

	private LineageIdentity(Builder b) {
		this.base = b.base;
		this.segment = b.segment;
		this.modelName = b.modelName;
		this.basePackage = b.basePackage;
		this.migrationBasePackage = b.migrationBasePackage;
		this.rootPackageName = b.rootPackageName;
		this.genPackagePrefix = b.genPackagePrefix;
		this.fileBaseName = b.fileBaseName;
		this.fileExtension = b.fileExtension;
	}

	public String base() {
		return base;
	}

	public String segment() {
		return segment;
	}

	public String modelName() {
		return modelName;
	}

	public String basePackage() {
		return basePackage;
	}

	public String migrationBasePackage() {
		return migrationBasePackage;
	}

	public String rootPackageName() {
		return rootPackageName;
	}

	public String genPackagePrefix() {
		return genPackagePrefix;
	}

	public String fileBaseName() {
		return fileBaseName;
	}

	public String fileExtension() {
		return fileExtension;
	}

	public static Builder builder() {
		return new Builder();
	}

	/** Fluent builder — set only the facts the caller knows; leave the rest for the importer to reconstruct. */
	public static final class Builder {
		private String base;
		private String segment;
		private String modelName;
		private String basePackage;
		private String migrationBasePackage;
		private String rootPackageName;
		private String genPackagePrefix;
		private String fileBaseName;
		private String fileExtension;

		public Builder base(String base) {
			this.base = base;
			return this;
		}

		public Builder segment(String segment) {
			this.segment = segment;
			return this;
		}

		public Builder modelName(String modelName) {
			this.modelName = modelName;
			return this;
		}

		public Builder basePackage(String basePackage) {
			this.basePackage = basePackage;
			return this;
		}

		public Builder migrationBasePackage(String migrationBasePackage) {
			this.migrationBasePackage = migrationBasePackage;
			return this;
		}

		public Builder rootPackageName(String rootPackageName) {
			this.rootPackageName = rootPackageName;
			return this;
		}

		public Builder genPackagePrefix(String genPackagePrefix) {
			this.genPackagePrefix = genPackagePrefix;
			return this;
		}

		public Builder fileBaseName(String fileBaseName) {
			this.fileBaseName = fileBaseName;
			return this;
		}

		public Builder fileExtension(String fileExtension) {
			this.fileExtension = fileExtension;
			return this;
		}

		public LineageIdentity build() {
			return new LineageIdentity(this);
		}
	}
}
