package com.humanfactor.emf.tools.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.humanfactor.emf.tools.model.PluginXmlModel.DynamicPackage;
import com.humanfactor.emf.tools.model.PluginXmlModel.GeneratedPackage;
import com.humanfactor.emf.tools.model.PluginXmlModel.Migrator;
import com.humanfactor.emf.tools.model.PluginXmlModel.Terminal;
import com.humanfactor.emf.tools.identity.Identifiers;
import com.humanfactor.emf.tools.identity.PackageCoordinate;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.engine.FreezeAndBumpEngine;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * The canonical, in-memory model of one model's evolution — the single source of truth the v2 generation
 * layer projects every artifact from (see {@code docs/EModel-V2-Model-Driven-Generation-Design.md} §4). It
 * captures the model's <b>identity</b> (how its nsURIs are built), its <b>topology</b> (one project, or the
 * living/legacy/migration split), the ordered set of <b>versions</b> (each generated or dynamic, living or
 * frozen), and the <b>migrator steps</b> between them. Everything else — nsURIs, generated class names,
 * corpus locations, and now each bundle's {@code plugin.xml} — is <em>derived</em> from these facts by the
 * rules gathered here, never re-computed independently at a call site.
 *
 * <p>Immutable; built through {@link #builder()}. The nsURI/version arithmetic delegates to {@link
 * PackageCoordinate} and {@link Version} so the read and write sides cannot disagree.
 *
 * <p><b>Scope.</b> This ships shadowed: it models the state and projects a bundle's {@code plugin.xml} (via
 * {@link #pluginXmlModel}) as the proof that a bundle's registrations are a pure function of the model. The
 * MANIFEST / build.properties / genmodel projections and rewriting the freeze/split engines to <em>be</em>
 * model transforms are later steps. Packaging-specific file <em>locations</em> (the {@code BundleLayout}
 * seam) are also future work; the jar-relative {@code model/…} locations here hold for PDE and Maven/Tycho
 * alike.
 */
public final class Lineage {

	/** Whether the model lives in one project or the living/legacy/migration split. */
	public enum Topology { SINGLE_PROJECT, SPLIT }

	/**
	 * How a version's EPackage is provided: {@link #GENERATED} (a Java class), {@link #DYNAMIC} (a data-only
	 * Ecore), or {@link #NONE} — declared by no package extension at all, its EPackage discovered by the runtime
	 * scan (or, for a tip, present only via the {@code emodel_evolution} terminal). A {@code NONE} version
	 * projects no {@code generated_package}/{@code dynamic_package}.
	 */
	public enum Kind { GENERATED, DYNAMIC, NONE }

	/** Whether a version is the current tip or a frozen snapshot. */
	public enum Status { LIVING, FROZEN }

	/** A bundle's role — {@code MODEL} for a single project, else the three split bundles. */
	public enum Role { MODEL, LIVING, LEGACY, MIGRATION }

	/** One version in the lineage: its number, kind, and status. */
	public record ModelVersion(Version number, Kind kind, Status status) {
	}

	/**
	 * One migrator step, from a source version to a target version. {@code migratorClass} is an <b>optional</b>
	 * explicit class FQN: when non-null it is the step's migrator class verbatim (a hand-named or legacy
	 * migrator recovered from an existing {@code plugin.xml}); when null the class is derived by the naming
	 * convention (see {@link #migratorClassFqn}). Preserving it keeps a reconcile from silently rewriting a
	 * migrator a project named itself.
	 */
	public record MigratorStep(Version source, Version target, String migratorClass) {
		/** A convention-named step (no explicit class override). */
		public MigratorStep(Version source, Version target) {
			this(source, target, null);
		}
	}

	private final String base;
	private final String segment;
	private final String modelName;
	private final String basePackage;
	private final String migrationBasePackage;
	private final String rootPackageName;
	private final String genPackagePrefix;
	private final String fileBaseName;
	private final String fileExtension;
	private final Topology topology;
	private final EModelProjectSpec.PackagingStyle packaging;
	private final String resourceDir;
	private final boolean scanAssembled;
	private final List<ModelVersion> versions;
	private final List<MigratorStep> steps;

	private Lineage(Builder b) {
		this.base = b.base;
		this.segment = b.segment;
		this.modelName = b.modelName;
		this.basePackage = b.basePackage;
		this.migrationBasePackage = b.migrationBasePackage != null ? b.migrationBasePackage : b.basePackage;
		this.rootPackageName = b.rootPackageName;
		this.genPackagePrefix = b.genPackagePrefix;
		this.fileBaseName = b.fileBaseName;
		this.fileExtension = b.fileExtension != null ? b.fileExtension : "ecore";
		this.topology = b.topology;
		this.packaging = b.packaging != null ? b.packaging : EModelProjectSpec.PackagingStyle.PDE;
		this.resourceDir = b.resourceDir != null ? b.resourceDir : "model";
		this.scanAssembled = b.scanAssembled;
		this.versions = Collections.unmodifiableList(new ArrayList<ModelVersion>(b.versions));
		this.steps = Collections.unmodifiableList(new ArrayList<MigratorStep>(b.steps));
	}

	// --- accessors -------------------------------------------------------------------------------------

	public Topology topology() {
		return topology;
	}

	public EModelProjectSpec.PackagingStyle packaging() {
		return packaging;
	}

	public List<ModelVersion> versions() {
		return versions;
	}

	public List<MigratorStep> steps() {
		return steps;
	}

	/** The current tip version, or {@code null} when none is marked {@link Status#LIVING}. */
	public ModelVersion livingVersion() {
		for (ModelVersion v : versions) {
			if (v.status() == Status.LIVING) {
				return v;
			}
		}
		return null;
	}

	// --- derivations (the single home for the identity/layout rules) -----------------------------------

	/** The corpus grouping directory for this model's base (authority, or the base's last path segment). */
	public String host() {
		return PackageCoordinate.hostOf(base);
	}

	/** The nsURI of {@code version}: {@code <base>/<segment>/<version>}. */
	public String nsUri(Version version) {
		return base + "/" + segment + "/" + version;
	}

	/** The Ecore root package name of a version — the living tip's plain name, or the version-stamped one. */
	public String ecorePackageName(ModelVersion v) {
		return v.status() == Status.LIVING ? rootPackageName
				: FreezeAndBumpEngine.versionedPackageName(rootPackageName, v.number());
	}

	/** The generated {@code <Prefix>Package} FQN for a version: {@code <basePackage>.<ecorePackageName>.<Prefix>Package}. */
	public String generatedClassFqn(ModelVersion v) {
		return basePackage + "." + ecorePackageName(v) + "." + genPackagePrefix + "Package";
	}

	/** The jar-relative Ecore location: flat {@code model/<file>} for the tip, versioned corpus path for a snapshot. */
	public String ecoreLocation(ModelVersion v) {
		return resourceLocation(v, fileExtension);
	}

	/** The jar-relative genmodel location, alongside the Ecore. */
	public String genmodelLocation(ModelVersion v) {
		return resourceLocation(v, "genmodel");
	}

	private String resourceLocation(ModelVersion v, String ext) {
		String file = fileBaseName + "." + ext;
		// The living tip ships flat under the resource dir — unless the corpus is scan-assembled (every version,
		// the tip included, lives in its own <host>/<segment>/<version>/ directory, as ProjectScaffold lays out
		// the getting-started example). A frozen version is always at its versioned corpus location.
		return v.status() == Status.LIVING && !scanAssembled ? resourceDir + "/" + file
				: resourceDir + "/" + host() + "/" + segment + "/" + v.number() + "/" + file;
	}

	/** The terminal {@code emodel_evolution} resource location, {@code <modelname>.evolution}. */
	public String evolutionLocation() {
		return modelName.toLowerCase() + ".evolution";
	}

	/** The {@code dynamic_package} extension id for a version, {@code <ModelName>-<version>}. */
	public String dynamicExtensionId(ModelVersion v) {
		return modelName + "-" + v.number();
	}

	/**
	 * The migrator FQN for a step: the step's explicit {@link MigratorStep#migratorClass() class} when it carries
	 * one (a hand-named/legacy migrator), else the derived {@code
	 * <migrationBasePackage>.migrator.<ModelName>MigratorV<sourceSuffix>}.
	 */
	public String migratorClassFqn(MigratorStep step) {
		return step.migratorClass() != null ? step.migratorClass()
				: migrationBasePackage + ".migrator." + modelName + "Migrator" + step.source().classSuffix();
	}

	// --- projection: a bundle's plugin.xml -------------------------------------------------------------

	/**
	 * Projects the {@link PluginXmlModel} a bundle in {@code role} must declare — the set of {@code
	 * generated_package} / {@code dynamic_package} / {@code emodel_migrator} / {@code emodel_evolution}
	 * extensions that follow from this lineage's versions, steps, and topology. Render it with {@link
	 * PluginXmlRenderer#render} (green-field) or {@link PluginXmlRenderer#reconcile} (preserving foreign
	 * content). A role that owns nothing under this topology yields an empty model.
	 *
	 * <p>Ownership: in a single project the {@code MODEL} bundle owns everything; in a split the {@code LIVING}
	 * bundle owns the tip (+ its terminal), {@code LEGACY} owns the frozen versions, and {@code MIGRATION} owns
	 * the migrator steps.
	 */
	public PluginXmlModel pluginXmlModel(Role role) {
		boolean single = topology == Topology.SINGLE_PROJECT && role == Role.MODEL;
		boolean ownsTip = single || (topology == Topology.SPLIT && role == Role.LIVING);
		boolean ownsFrozen = single || (topology == Topology.SPLIT && role == Role.LEGACY);
		boolean ownsMigrators = single || (topology == Topology.SPLIT && role == Role.MIGRATION);

		List<GeneratedPackage> generated = new ArrayList<GeneratedPackage>();
		List<DynamicPackage> dynamic = new ArrayList<DynamicPackage>();
		for (ModelVersion v : versions) {
			boolean owned = v.status() == Status.LIVING ? ownsTip : ownsFrozen;
			if (!owned) {
				continue;
			}
			if (v.kind() == Kind.GENERATED) {
				generated.add(new GeneratedPackage(nsUri(v.number()), generatedClassFqn(v), genmodelLocation(v)));
			} else if (v.kind() == Kind.DYNAMIC) {
				dynamic.add(new DynamicPackage(dynamicExtensionId(v), ecoreLocation(v), nsUri(v.number())));
			}
			// Kind.NONE: no package declaration — the version appears only via the terminal (if living) or a
			// migrator; its EPackage is discovered by the runtime scan.
		}

		List<Migrator> migrators = new ArrayList<Migrator>();
		if (ownsMigrators) {
			for (MigratorStep s : steps) {
				migrators.add(new Migrator(migratorClassFqn(s), nsUri(s.source()), nsUri(s.target())));
			}
		}

		// A scan-assembled corpus has no emodel_evolution terminal — the runtime builds its evolution by scanning
		// the versioned corpus, so declaring a terminal would point at a .evolution file that does not exist.
		Terminal terminal = null;
		if (ownsTip && livingVersion() != null && !scanAssembled) {
			terminal = new Terminal(evolutionLocation(), nsUri(livingVersion().number()));
		}
		return new PluginXmlModel(generated, dynamic, migrators, terminal);
	}

	// --- transforms (operations as pure model functions) -----------------------------------------------

	/**
	 * The freeze-and-bump transform, as a pure function {@code Lineage -> Lineage}: the current living tip is
	 * frozen (with {@code frozenKind} — {@link Kind#DYNAMIC} to discard its generated code, {@link
	 * Kind#GENERATED} to keep it), a new living version is added at {@code newVersion} (carrying the tip's kind),
	 * and a migrator step is recorded from the old tip to the new one. Projecting the result with {@link
	 * #pluginXmlModel} yields exactly the post-freeze registrations the imperative engine writes — so an
	 * operation's effect on every bundle is computable from the model before a byte is touched.
	 */
	public Lineage bump(String newVersion, Kind frozenKind) throws ScaffoldException {
		ModelVersion oldTip = livingVersion();
		if (oldTip == null) {
			throw new ScaffoldException("cannot bump: the lineage has no living version");
		}
		Version newV = Version.parse(newVersion);
		if (newV.compareTo(oldTip.number()) <= 0) {
			throw new ScaffoldException("newVersion (" + newV + ") must exceed the living version (" + oldTip.number() + ")");
		}
		Builder b = toBuilder();
		b.versions.clear();
		for (ModelVersion v : versions) {
			b.versions.add(v == oldTip ? new ModelVersion(oldTip.number(), frozenKind, Status.FROZEN) : v);
		}
		b.versions.add(new ModelVersion(newV, oldTip.kind(), Status.LIVING));
		b.steps.add(new MigratorStep(oldTip.number(), newV));
		return b.build();
	}

	/**
	 * The split transform: flips a single-project lineage to the living/legacy/migration {@link
	 * Topology#SPLIT}, optionally re-homing the migrator classes under {@code migrationBasePackage} (the
	 * migration bundle's package). The version set and steps are unchanged — only where each registration is
	 * projected changes, which {@link #pluginXmlModel} then reflects (the tip to LIVING, the frozen versions to
	 * LEGACY, the migrators to MIGRATION).
	 */
	public Lineage toSplit(String migrationBasePackage) throws ScaffoldException {
		Builder b = toBuilder();
		b.topology = Topology.SPLIT;
		if (migrationBasePackage != null && !migrationBasePackage.trim().isEmpty()) {
			b.migrationBasePackage = migrationBasePackage;
		}
		return b.build();
	}

	/** A builder pre-populated with this lineage's state — the basis for the transforms above. */
	private Builder toBuilder() {
		Builder b = new Builder();
		b.base = base;
		b.segment = segment;
		b.modelName = modelName;
		b.basePackage = basePackage;
		b.migrationBasePackage = migrationBasePackage;
		b.rootPackageName = rootPackageName;
		b.genPackagePrefix = genPackagePrefix;
		b.fileBaseName = fileBaseName;
		b.fileExtension = fileExtension;
		b.topology = topology;
		b.packaging = packaging;
		b.resourceDir = resourceDir;
		b.scanAssembled = scanAssembled;
		b.versions.addAll(versions);
		b.steps.addAll(steps);
		return b;
	}

	// --- builder ---------------------------------------------------------------------------------------

	public static Builder builder() {
		return new Builder();
	}

	/** Fluent, validating builder for a {@link Lineage}. Version strings are parsed (and validated) in {@link #build}. */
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
		private Topology topology = Topology.SINGLE_PROJECT;
		private EModelProjectSpec.PackagingStyle packaging;
		private String resourceDir;
		private boolean scanAssembled;
		private final List<ModelVersion> versions = new ArrayList<ModelVersion>();
		private final List<MigratorStep> steps = new ArrayList<MigratorStep>();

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

		public Builder topology(Topology topology) {
			this.topology = topology;
			return this;
		}

		public Builder packaging(EModelProjectSpec.PackagingStyle packaging) {
			this.packaging = packaging;
			return this;
		}

		/** The jar-relative resource directory the ecores/genmodels ship under (default {@code model}). */
		public Builder resourceDir(String resourceDir) {
			this.resourceDir = resourceDir;
			return this;
		}

		/**
		 * Marks the corpus <b>scan-assembled</b>: every version (the tip included) lives in its own {@code
		 * <host>/<segment>/<version>/} directory and the runtime builds its evolution by scanning the corpus, so
		 * the tip's ecore is at its versioned location (not flat) and no {@code emodel_evolution} terminal is
		 * projected. Default {@code false} (a flat living tip with a terminal).
		 */
		public Builder scanAssembled(boolean scanAssembled) {
			this.scanAssembled = scanAssembled;
			return this;
		}

		/** Adds a version (parsed from {@code number}) with its kind and status. */
		public Builder version(String number, Kind kind, Status status) throws ScaffoldException {
			versions.add(new ModelVersion(Version.parse(number), kind, status));
			return this;
		}

		/** Adds a migrator step from {@code source} to {@code target} (both parsed), convention-named. */
		public Builder step(String source, String target) throws ScaffoldException {
			steps.add(new MigratorStep(Version.parse(source), Version.parse(target)));
			return this;
		}

		/**
		 * Adds a migrator step carrying an explicit class FQN (a hand-named/legacy migrator). A null or blank
		 * {@code migratorClass} falls back to the naming convention, exactly like {@link #step(String, String)}.
		 */
		public Builder step(String source, String target, String migratorClass) throws ScaffoldException {
			String override = migratorClass != null && !migratorClass.trim().isEmpty() ? migratorClass.trim() : null;
			steps.add(new MigratorStep(Version.parse(source), Version.parse(target), override));
			return this;
		}

		public Lineage build() throws ScaffoldException {
			if (isBlank(base) || isBlank(segment)) {
				throw new ScaffoldException("base and segment are required");
			}
			Identifiers.requireIdentifier("modelName", modelName);
			int living = 0;
			boolean anyGenerated = false;
			for (ModelVersion v : versions) {
				if (v.status() == Status.LIVING) {
					living++;
				}
				anyGenerated = anyGenerated || v.kind() == Kind.GENERATED;
			}
			// basePackage is only load-bearing for a GENERATED version's class FQN; a purely-dynamic lineage
			// (no generated Java) may omit it. Validate it whenever it is present or a generated version needs it.
			if (anyGenerated || (basePackage != null && !basePackage.trim().isEmpty())) {
				Identifiers.requirePackage("basePackage", basePackage);
			}
			if (living > 1) {
				throw new ScaffoldException("a lineage has at most one LIVING version; found " + living);
			}
			if (rootPackageName == null) {
				rootPackageName = fileBaseName != null ? fileBaseName : modelName.toLowerCase();
			}
			if (genPackagePrefix == null) {
				genPackagePrefix = modelName;
			}
			if (fileBaseName == null) {
				fileBaseName = modelName.toLowerCase();
			}
			return new Lineage(this);
		}

		private static boolean isBlank(String s) {
			return s == null || s.trim().isEmpty();
		}
	}
}
