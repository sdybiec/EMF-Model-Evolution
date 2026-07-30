package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * Runs a composite <b>freeze-and-bump</b> version add in one atomic-in-intent operation,
 * removing the manual, order-sensitive steps that a hand-run version bump gets wrong.
 *
 * <p>Given the living (newest, version-free) model's {@code .ecore}, it:
 * <ol>
 * <li><b>Freezes</b> the <i>current</i> schema into a version-suffixed snapshot under the
 * corpus layout ({@code <host>/<Model>/<oldVersion>/}), renaming only the root package to
 * {@code <model><digits>} (e.g. {@code library230}) so it coexists with the living package
 * on one classpath. The snapshot's nsURI stays the outgoing version. The living {@code
 * .genmodel} is copied alongside it when supplied.</li>
 * <li><b>Bumps</b> the living {@code .ecore}'s nsURI in place to the new version.</li>
 * <li><b>Scaffolds</b> the copier/migrator pair from the frozen snapshot (source) to the
 * living package (target) — type-safe against both generated models by default, or reflective when
 * {@link FreezeAndBumpSpec#getCopierStyle()} is {@link CopierStyle#REFLECTIVE}.</li>
 * <li><b>Re-points</b> the previous terminal copier (the one whose migrator targets the just-frozen
 * version) off the living package and onto the freshly-frozen snapshot — the type-safe target the
 * bump just moved out from under it. A no-op when there is no earlier step, when that copier is
 * already reflective, or when {@link FreezeAndBumpSpec#isRepointPrevious() re-point is disabled}.</li>
 * </ol>
 *
 * <p>The freeze reads the living Ecore into memory <i>before</i> the bump and writes the
 * snapshot from that captured content, so the snapshot can never accidentally capture a
 * post-edit schema — the classic "froze the wrong version" slip is structurally impossible.
 * Because the nsURI carries version identity, the bump also guarantees the new version and
 * the frozen one no longer collide.
 *
 * <p><b>Versioned-corpus layout.</b> The steps above assume the living tip is a version-free Ecore
 * (its snapshot is a <i>different</i> file). When instead the selected Ecore already sits in its own
 * {@code <host>/<Segment>/<version>/} directory — the layout {@code ProjectScaffold} generates for the
 * getting-started example — its freeze target <i>is</i> the file itself, so bumping in place would
 * overwrite the frozen version. The engine detects this and instead cuts the next version as a fresh
 * version directory (a copy of the tip's schema with the bumped nsURI), leaving the tip untouched and
 * scaffolding a <b>reflective</b> migrator (see {@link #bumpVersionedCorpus}). This is supported for the
 * single-package dynamic model; a generated model in that layout is refused with guidance.
 *
 * <p><b>Living/legacy split (Option B).</b> The frozen snapshot is written under
 * {@link FreezeAndBumpSpec#getModelDirectory() modelDirectory} and the copier/migrator pair under
 * {@link FreezeAndBumpSpec#getOutputDirectory() outputDirectory} — two independent roots — so a bump
 * can freeze into a separate <i>legacy</i> project and scaffold into a separate <i>migration</i>
 * project while the living tip is bumped in place in its own project. For a <i>generated</i> frozen
 * version, set {@link FreezeAndBumpSpec#getFrozenGenmodelModelDirectory() frozenGenmodelModelDirectory}
 * so the frozen genmodel's codegen target points at the legacy project; leave it unset (or freeze
 * without a genmodel) for a <i>dynamic</i> frozen version — the per-freeze "keep generated code or not"
 * choice. See {@code docs/EModel-Living-Legacy-Split-Design.md}.
 *
 * <p>UI-agnostic: JDK-only (DOM for the Ecore rewrites), no Maven or Eclipse dependency.
 */
public final class FreezeAndBumpEngine {

	private FreezeAndBumpEngine() {
	}

	/** What the run did — for reporting and testing. */
	public static final class Result {
		private final String outgoingVersion;
		private final List<Path> frozen;
		private final Path bumped;
		private final List<Path> migrator;
		private final boolean bumpApplied;
		private final Path repointedCopier;
		private final EvolutionWiringEngine.Result pluginXmlWiring;

		Result(String outgoingVersion, List<Path> frozen, Path bumped, boolean bumpApplied, List<Path> migrator,
				Path repointedCopier, EvolutionWiringEngine.Result pluginXmlWiring) {
			this.outgoingVersion = outgoingVersion;
			this.frozen = frozen;
			this.bumped = bumped;
			this.bumpApplied = bumpApplied;
			this.migrator = migrator;
			this.repointedCopier = repointedCopier;
			this.pluginXmlWiring = pluginXmlWiring;
		}

		/** The outgoing version read from the living Ecore (the one that was frozen). */
		public String getOutgoingVersion() {
			return outgoingVersion;
		}

		/** Files written for the frozen snapshot (empty if it already existed and not overwriting). */
		public List<Path> getFrozenFiles() {
			return frozen;
		}

		/** The living Ecore whose nsURI was bumped. */
		public Path getBumpedEcore() {
			return bumped;
		}

		/** True when the bump changed the file; false if it was already at the new version. */
		public boolean isBumpApplied() {
			return bumpApplied;
		}

		/** Files written for the copier/migrator pair (empty if they already existed). */
		public List<Path> getMigratorFiles() {
			return migrator;
		}

		/**
		 * The previous terminal copier re-pointed to the just-frozen snapshot, or {@code null} if
		 * none was (no earlier step, re-point disabled, or it was already reflective/re-pointed).
		 */
		public Path getRepointedCopier() {
			return repointedCopier;
		}

		/**
		 * The {@code plugin.xml} wiring result when {@link FreezeAndBumpSpec#getPluginXml()} was set,
		 * else {@code null} (plugin.xml was not touched).
		 */
		public EvolutionWiringEngine.Result getPluginXmlWiring() {
			return pluginXmlWiring;
		}
	}

	public static Result run(FreezeAndBumpSpec spec) throws ScaffoldException, IOException {
		Identifiers.requireIdentifier("modelName", spec.getModelName());
		Identifiers.requirePackage("basePackage", spec.getBasePackage());
		if (spec.getLivingEcore() == null || !Files.isRegularFile(spec.getLivingEcore())) {
			throw new ScaffoldException("livingEcore not found: " + spec.getLivingEcore());
		}
		// Read the primary living Ecore ONCE, before touching anything.
		String livingXml = new String(Files.readAllBytes(spec.getLivingEcore()), StandardCharsets.UTF_8);
		Document livingDoc = parse(livingXml);
		Element root = livingDoc.getDocumentElement();
		String oldNsUri = root.getAttribute("nsURI");
		String livingPackageName = root.getAttribute("name");
		if (oldNsUri.isEmpty() || livingPackageName.isEmpty()) {
			throw new ScaffoldException("living Ecore root EPackage is missing nsURI/name: " + spec.getLivingEcore());
		}

		// The nsURI's second-to-last path part is the framework's packageId (segment). For a green-field
		// model it equals the modelName; for a brown-field adopt it keeps the original nsURI segment (e.g.
		// the EMF sample's 'extlibrary.ecore', not 'EXTLibrary'). Either way the freeze target dir, the
		// bumped nsURI, and the scaffolded migrator all key off this actual segment — never the modelName —
		// so they stay consistent with the model the runtime scan discovers.
		PackageCoordinate parsed = PackageCoordinate.parse(oldNsUri);
		Version oldVersion = parsed.version();
		Version newVersion = null;
		String newNsUri = null;
		if (!spec.isFreezeOnly()) {
			newVersion = Version.parse(spec.getNewVersion());
			if (newVersion.compareTo(oldVersion) <= 0) {
				throw new ScaffoldException("newVersion (" + newVersion + ") must exceed the living version ("
						+ oldVersion + ") read from " + spec.getLivingEcore());
			}
			newNsUri = parsed.withVersion(newVersion).nsUri();
		}

		List<Path> frozenFiles = new ArrayList<Path>();

		// 1. Locate every package's snapshot target (from its own nsURI), then freeze each into
		//    its own versioned dir. The primary is bumped below; dependents keep their versions.
		//    All snapshots live at <host>/<Segment>/<version>/, so cross-Ecore refs between them
		//    (and the genmodel's refs) are retargeted to "../../<Segment>/<version>/".
		List<Path> allEcorePaths = new ArrayList<Path>();
		allEcorePaths.add(spec.getLivingEcore());
		allEcorePaths.addAll(spec.getAdditionalEcores());
		List<Frozen> all = new ArrayList<Frozen>();
		for (Path ecore : allEcorePaths) {
			all.add(locate(ecore, spec.getModelDirectory()));
		}
		Frozen primary = all.get(0);

		// Versioned-corpus layout (what ProjectScaffold generates: every version in its own
		// <host>/<Segment>/<version>/ dir). Here the "living" tip Ecore already sits AT its freeze target,
		// so the version-free freeze-and-bump — freeze a snapshot, then bump the living nsURI in place —
		// would overwrite the frozen version and rewrite its nsURI, leaving two terminals, an orphaned
		// migrator, and a version/nsURI mismatch. Cut the next version as a NEW version dir instead.
		Path livingSnapshotFile = primary.dir.resolve(primary.fileName);
		// Files.isSameFile requires both paths to exist, so guard on the snapshot dir being occupied first:
		// in the version-free layout the snapshot does not exist yet (it is about to be written).
		if (!spec.isFreezeOnly() && Files.isRegularFile(livingSnapshotFile)
				&& Files.isSameFile(livingSnapshotFile, spec.getLivingEcore())) {
			return bumpVersionedCorpus(spec, livingXml, oldNsUri, parsed, oldVersion, newVersion, newNsUri, primary);
		}

		// Each freeze renames its Ecore's root package to a version-suffixed name; record old->new so the
		// shared genmodel's package-qualified intra-references can be re-pointed to match.
		Map<String, String> packageRenames = new LinkedHashMap<String, String>();
		for (int i = 0; i < allEcorePaths.size(); i++) {
			freeze(all.get(i), allEcorePaths.get(i), all, spec.isOverwrite(), frozenFiles, packageRenames);
		}

		// Freeze the shared genmodel beside the primary snapshot, retargeting its references to
		// the dependent packages' frozen dirs (primary-Ecore refs stay, co-located).
		if (spec.getLivingGenmodel() != null) {
			if (!Files.isRegularFile(spec.getLivingGenmodel())) {
				throw new ScaffoldException("livingGenmodel not found: " + spec.getLivingGenmodel());
			}
			String genmodelXml = retargetRefs(
					new String(Files.readAllBytes(spec.getLivingGenmodel()), StandardCharsets.UTF_8),
					primary.fileName, all);
			// The frozen Ecores' root packages were renamed (extlibrary -> extlibrary210); a genmodel's
			// intra-references that path through the gen-package name — labelFeature="#//extlibrary/Book/title"
			// and the like — still name the old package and would not resolve. Re-point them to the new names.
			genmodelXml = retargetGenPackageRefs(genmodelXml, packageRenames);
			// Option B (living/legacy split): stamp the legacy project's modelDirectory into the frozen
			// genmodel, so codegen on it emits the version-stamped types into the legacy project — not the
			// living project the genmodel was copied from. No-op when unset (single-project: the frozen
			// types land beside the living ones).
			String frozenModelDir = spec.getFrozenGenmodelModelDirectory();
			genmodelXml = retargetModelDirectory(genmodelXml, frozenModelDir);
			// Re-identify the frozen genmodel as the LEGACY plug-in and set its compliance, so codegen writes a
			// bundle MANIFEST with the legacy Bundle-SymbolicName + a matching Bundle-RequiredExecutionEnvironment
			// — rather than inheriting the living model's modelPluginID (wrong BSN) and an old EMF-sample
			// complianceLevel (e.g. 5.0 -> J2SE-1.5). The plug-in id is the legacy project the modelDirectory
			// routes to (its first path segment); both are no-ops for a single-project freeze (unset dir).
			if (frozenModelDir != null && !frozenModelDir.trim().isEmpty()) {
				genmodelXml = setGenModelAttribute(genmodelXml, "modelPluginID", pluginIdFromModelDirectory(frozenModelDir));
				genmodelXml = setGenModelAttribute(genmodelXml, "complianceLevel", spec.getFrozenGenmodelComplianceLevel());
			}
			frozenFiles.addAll(writeBytes(primary.dir, fileName(spec.getLivingGenmodel()),
					genmodelXml.getBytes(StandardCharsets.UTF_8), spec.isOverwrite()));
		}

		// Freeze-only (baseline): stop after the snapshot — no bump, no migrator, no re-point. The
		// living model stays at its current version; this just materializes its frozen snapshot (and,
		// with codegen, its generated types) up front.
		if (spec.isFreezeOnly()) {
			return new Result(oldVersion.toString(), frozenFiles, spec.getLivingEcore(), false,
					new ArrayList<Path>(), null, null);
		}

		// 2. Bump: rewrite the living nsURI in place (targeted string replace → minimal diff).
		boolean bumpApplied = false;
		if (!oldNsUri.equals(newNsUri)) {
			String bumpedXml = livingXml.replace("nsURI=\"" + oldNsUri + "\"", "nsURI=\"" + newNsUri + "\"");
			if (!bumpedXml.equals(livingXml)) {
				Files.write(spec.getLivingEcore(), bumpedXml.getBytes(StandardCharsets.UTF_8));
				bumpApplied = true;
			}
		}

		// 2.5. Re-point the previous terminal copier off the (now-advanced) living package.
		//      Its type-safe target used to be the living package, which just moved to the new
		//      version; but that copier still produces the OUTGOING version, whose generated classes
		//      now live in the freshly-frozen snapshot package. Rewrite its living-package references
		//      to that snapshot so it stays type-safe against a name that no longer moves. A no-op if
		//      there is no earlier step, or that copier is already reflective / already re-pointed.
		Path repointedCopier = null;
		if (spec.isRepointPrevious()) {
			// These are generated-TYPE packages the copier casts/imports — always the model's basePackage,
			// even in a native-PDE split (the living/frozen generated types live in the model + legacy
			// bundles, not the migration bundle).
			String livingJavaPkg = spec.getBasePackage() + "." + livingPackageName;
			// The frozen snapshot's generated Java package mirrors its version-suffixed Ecore package name
			// (derived from the living package name, not the nsURI segment — see versionedPackageName).
			String frozenJavaPkg = spec.getBasePackage() + "." + versionedPackageName(livingPackageName, oldVersion.toString());
			// The copier/migrator CLASSES themselves live under the migration package (its own BSN for a
			// native-PDE split; = basePackage otherwise), so the migrator lookup searches there.
			repointedCopier = repointPreviousCopier(spec.getOutputDirectory(), spec.getMigrationBasePackage(), oldNsUri,
					livingJavaPkg, frozenJavaPkg);
		}

		// 3. Migrator: frozen snapshot (source) -> living package (target). Type-safe against both
		//    generated models by default; reflective (no generated imports, never needs re-pointing)
		//    when the caller chose that copier style.
		MigratorSpec migratorSpec = new MigratorSpec()
				.setModelName(spec.getModelName())
				.setSourceVersion(oldVersion.toString())
				.setTargetVersion(newVersion.toString())
				// The copier/migrator classes live under the migration package (its own BSN for a native-PDE
				// split; = basePackage otherwise); the generated-type refs below stay on basePackage.
				.setBasePackage(spec.getMigrationBasePackage())
				.setNsUriBase(parsed.base())
				.setNsUriSegment(parsed.segment())
				.setScenario(spec.getScenario());
		if (!spec.getCopierStyle().isReflective()) {
			// Type-safe copier: cast the hook's objects to a concrete generated class. The class is a real
			// EClass from the model (the model name is not necessarily a class — the EMF sample's model is
			// 'EXTLibrary' but its root class is 'Library'), and the source package is the frozen version's
			// generated package (which mirrors its version-suffixed Ecore package name), so both the import
			// and the casts resolve. The target is the living (version-free) generated package.
			String rootClass = rootEClassName(spec.getLivingEcore(), spec.getModelName());
			String frozenGeneratedPackage = spec.getBasePackage() + "."
					+ versionedPackageName(livingPackageName, oldVersion.toString());
			migratorSpec.setGeneratedSource(true)
					.setGeneratedTarget(true)
					.setGeneratedBasePackage(spec.getBasePackage())
					.setGeneratedClassName(rootClass)
					.setSourceGeneratedPackage(frozenGeneratedPackage)
					.setTargetGeneratedPackage(spec.getBasePackage() + "." + livingPackageName);
		}
		List<Path> migratorFiles = MigratorScaffold.generate(migratorSpec, spec.getOutputDirectory(),
				spec.isOverwrite());

		// 4. Optionally register the migrator + bump the terminal uri in plugin.xml — the same wiring
		//    the new-migrator/reconcile-migrator goals do with -Demf.pluginXml.
		EvolutionWiringEngine.Result pluginXmlWiring = wirePluginXml(spec, migratorSpec);

		// A split routes the migrator to its own bundle, so the LIVING bundle holds only the tip; its plugin.xml
		// (tip package + terminal) is a pure projection of the post-bump model — reconcile it from there rather
		// than imperatively advancing each registration. A single project keeps the imperative path below (its
		// one bundle also holds the frozen versions, which the LIVING projection does not model).
		boolean splitLiving = spec.getPluginXml() != null && spec.getMigrationPluginXml() != null;

		// 4b. Split standalone discovery: register the frozen version's package in the LEGACY bundle (where its
		//     ecore now ships) — so the framework's classpath scan finds every version's EPackage, not just the
		//     migrators. The LIVING tip advance is handled by the model-driven reconcile below.
		wireSplitDynamicPackages(spec, oldNsUri, newNsUri, newVersion, primary.fileName);

		if (splitLiving) {
			reconcileLivingBundleFromModel(spec, oldNsUri, newNsUri, newVersion, primary.fileName);
		} else if (spec.getPluginXml() != null && newNsUri != null) {
			// 4b-gen (single project). A GENERATED living model registers its tip via an
			//     org.eclipse.emf.ecore.generated_package; the bump advanced the tip, so advance that
			//     registration's uri too (its class + genModel are the tip's, unchanged). Otherwise it stays pinned
			//     to the initial version and the scan reports the tip as a dynamic-only package (no generated
			//     descriptor for it in the .evolution). No-op for a dynamic model.
			EvolutionWiringEngine.advanceLivingGeneratedPackage(spec.getPluginXml(), oldNsUri, newNsUri);
		}

		// 4c. Native PDE ships plugin.xml only if bin.includes lists it. Keep each wired bundle's build.properties
		//     in step — a no-op for Maven/Tycho (their plugin.xml sits under src/main/resources, which has no
		//     build.properties, and ships via the resources copy) and when the file is absent.
		ensurePluginXmlShipped(spec.getPluginXml(), spec.getMigrationPluginXml(), spec.getLegacyPluginXml());

		return new Result(oldVersion.toString(), frozenFiles, spec.getLivingEcore(), bumpApplied, migratorFiles,
				repointedCopier, pluginXmlWiring);
	}

	/**
	 * Wires the freeze-and-bump's migrator into {@code plugin.xml} (the same registration the {@code
	 * new-migrator}/{@code reconcile-migrator} goals do). For a <b>split</b> (the spec's {@code
	 * migrationPluginXml} is set), the {@code <migrator>} declaration goes into the MIGRATION bundle's
	 * plugin.xml — where its class lives, since an extension can only load a class from its own bundle. The
	 * LIVING bundle (its tip package + terminal) is reconciled from the model in {@link
	 * #reconcileLivingBundleFromModel} instead, so this method no longer touches it. For a single project both
	 * the migrator and terminal go to {@code pluginXml}. Returns the migrator wiring (the primary result), or
	 * {@code null} when no plugin.xml is configured.
	 */
	private static EvolutionWiringEngine.Result wirePluginXml(FreezeAndBumpSpec spec, MigratorSpec migratorSpec)
			throws ScaffoldException, IOException {
		if (spec.getMigrationPluginXml() != null) {
			// Split: the migrator goes to the MIGRATION bundle (its class lives there). The LIVING bundle (tip
			// package + terminal) is reconciled from the model in reconcileLivingBundleFromModel, not here.
			return EvolutionWiringEngine.wire(spec.getMigrationPluginXml(),
					EvolutionWiringEngine.wiringSpecFor(migratorSpec).setBumpTerminalUri(false));
		}
		if (spec.getPluginXml() != null) {
			return EvolutionWiringEngine.wire(spec.getPluginXml(), EvolutionWiringEngine.wiringSpecFor(migratorSpec));
		}
		return null;
	}

	/**
	 * Registers the split's LEGACY {@code dynamic_package} / {@code generated_package} declarations so the
	 * standalone classpath scan (and the Eclipse platform) discovers every frozen version's EPackage — not just
	 * the migrators. The outgoing version was just frozen into the LEGACY bundle, so its package is declared in
	 * {@link FreezeAndBumpSpec#getLegacyPluginXml() legacyPluginXml} at the versioned corpus location. A no-op
	 * when the legacy plugin.xml / model directory is not configured. The LIVING tip advance is not done here —
	 * the living bundle is reconciled from the model in {@link #reconcileLivingBundleFromModel}. The jar-relative
	 * locations mirror how the legacy bundle ships its ecores (Maven/Tycho copy {@code src/main/resources} to the
	 * jar root): the corpus keeps its {@code <dir>/<host>/<Segment>/<version>/} layout.
	 */
	private static void wireSplitDynamicPackages(FreezeAndBumpSpec spec, String oldNsUri, String newNsUri,
			Version newVersion, String fileName) throws ScaffoldException, IOException {
		// A configured legacy bundle is the defining signal of the split: the outgoing version moves to its own
		// bundle. Without it (single project) the plugin.xml accumulates every version via wire(), so leave it alone.
		if (spec.getLegacyPluginXml() == null || spec.getModelDirectory() == null) {
			return;
		}
		// Register EVERY frozen version the legacy corpus ships — not just the just-frozen outgoing one. Earlier
		// versions were frozen before the split (a single-project freeze registers no dynamic_package, since there
		// is no legacy bundle yet) and travelled here with the corpus; registering only the outgoing version would
		// leave those older ones out of the .evolution entirely (the reported "no v1.0.0 descriptor" symptom).
		registerFrozenCorpusVersions(spec.getLegacyPluginXml(), spec.getModelDirectory(), spec.getModelName());
	}

	/**
	 * Reconciles the split LIVING bundle's {@code plugin.xml} from the canonical model: the living bundle holds
	 * only the tip, so its registrations (the tip's {@code generated_package} <i>or</i> {@code dynamic_package},
	 * plus the {@code emodel_evolution} terminal) are a pure projection of the post-bump {@link Lineage}. The
	 * current bundle is imported (carrying the spec's identity for the case-sensitive facts a living bundle
	 * cannot yield), {@link Lineage#bump bumped} to the new version, and the LIVING projection is
	 * {@link PluginXmlRenderer#reconcile reconciled} back — advancing the tip package and terminal in one step
	 * while preserving any foreign extensions, and never leaving a spurious dynamic descriptor for a generated
	 * tip. A tip with no package declaration (terminal-only, or a freshly created plugin.xml) is modelled as a
	 * {@link Lineage.Kind#NONE} living version and projects just the terminal.
	 */
	private static void reconcileLivingBundleFromModel(FreezeAndBumpSpec spec, String oldNsUri, String newNsUri,
			Version newVersion, String fileName) throws ScaffoldException, IOException {
		Path livingPluginXml = spec.getPluginXml();
		String content = Files.isRegularFile(livingPluginXml)
				? new String(Files.readAllBytes(livingPluginXml), StandardCharsets.UTF_8) : "";

		PackageCoordinate coord = PackageCoordinate.parse(newNsUri);
		LineageIdentity identity = LineageIdentity.builder()
				.modelName(spec.getModelName())
				.basePackage(spec.getBasePackage())
				.migrationBasePackage(spec.getMigrationBasePackage())
				.build();

		boolean hasTipPackage = false;
		if (!content.trim().isEmpty()) {
			PluginXmlModel current = PluginXmlModel.parse(content);
			hasTipPackage = !current.generatedPackages().isEmpty() || !current.dynamicPackages().isEmpty();
		}

		Lineage tipModel;
		if (hasTipPackage) {
			// The living bundle declares its tip (generated or dynamic) at the old version. Import it and apply the
			// bump transform — the frozen outgoing version drops out of the LIVING projection, the new tip advances.
			// The frozen kind is irrelevant here (frozen versions are not part of the LIVING projection).
			tipModel = LineageImporter.fromSplit(identity, content, "", "").bump(newVersion.toString(), Lineage.Kind.DYNAMIC);
		} else {
			// Terminal-only or freshly created: the tip is declared by no package (its EPackage is discovered by the
			// scan). Model it as a NONE-kind living version so the projection is just the advanced terminal.
			String baseName = fileName.contains(".") ? fileName.substring(0, fileName.lastIndexOf('.')) : fileName;
			String ext = fileName.contains(".") ? fileName.substring(fileName.lastIndexOf('.') + 1) : "ecore";
			tipModel = Lineage.builder()
					.base(coord.base()).segment(coord.segment()).modelName(spec.getModelName())
					.basePackage(spec.getBasePackage()).fileBaseName(baseName).fileExtension(ext)
					.topology(Lineage.Topology.SPLIT)
					.version(newVersion.toString(), Lineage.Kind.NONE, Lineage.Status.LIVING)
					.build();
		}

		PluginXmlModel projected = tipModel.pluginXmlModel(Lineage.Role.LIVING);
		String reconciled = content.trim().isEmpty()
				? PluginXmlRenderer.render(projected)
				: PluginXmlRenderer.reconcile(content, projected);
		if (livingPluginXml.getParent() != null) {
			Files.createDirectories(livingPluginXml.getParent());
		}
		Files.write(livingPluginXml, reconciled.getBytes(StandardCharsets.UTF_8));
	}

	/**
	 * Registers every frozen Ecore under {@code corpusRoot} (the legacy bundle's model directory, laid out
	 * {@code <host>/<Segment>/<version>/<file>.ecore}) for the runtime scan, keyed off each Ecore's own nsURI at
	 * its jar-relative {@code <corpus-dir>/<host>/<Segment>/<version>/<file>.ecore} location. A frozen version
	 * with a sibling {@code .genmodel} (the {@code frozenGenmodelModelDirectory} choice — codegen ran into the
	 * legacy project) is declared as a <b>generated_package</b> so the scan discovers it as generated; one without
	 * a genmodel is declared as a <b>dynamic_package</b>. Idempotent (each declaration keys on its nsURI / content
	 * type), so re-running — or a later freeze adding a newer frozen version — only ever adds the missing ones.
	 * Ecores are visited in sorted path order for a stable file.
	 */
	private static void registerFrozenCorpusVersions(Path legacyPluginXml, Path corpusRoot, String modelName)
			throws ScaffoldException, IOException {
		if (!Files.isDirectory(corpusRoot)) {
			return;
		}
		List<Path> ecores = new ArrayList<Path>();
		try (java.util.stream.Stream<Path> walk = Files.walk(corpusRoot)) {
			walk.filter(Files::isRegularFile)
					.filter(p -> p.getFileName().toString().endsWith(".ecore"))
					.forEach(ecores::add);
		}
		Collections.sort(ecores);
		for (Path ecore : ecores) {
			Element root = parse(new String(Files.readAllBytes(ecore), StandardCharsets.UTF_8)).getDocumentElement();
			String nsUri = root.getAttribute("nsURI");
			if (nsUri.isEmpty()) {
				continue;
			}
			PackageCoordinate parsed = PackageCoordinate.parse(nsUri);
			String location = corpusRoot.getFileName() + "/"
					+ corpusRoot.relativize(ecore).toString().replace('\\', '/');
			// A generated-frozen version has a sibling genmodel (codegen emitted its types into legacy). Register
			// it as a generated_package so the scan reports it as generated, not dynamic — otherwise the .evolution
			// would carry a dynamic descriptor for a version that actually ships generated code.
			Path genmodel = siblingGenmodel(ecore);
			String className = genmodel == null ? null
					: generatedPackageClass(genmodel, ecore.getFileName().toString(), root.getAttribute("name"));
			if (className != null) {
				String genModelLocation = corpusRoot.getFileName() + "/"
						+ corpusRoot.relativize(genmodel).toString().replace('\\', '/');
				EvolutionWiringEngine.declareGeneratedPackage(legacyPluginXml, nsUri, className, genModelLocation);
			} else {
				EvolutionWiringEngine.declareDynamicPackage(legacyPluginXml,
						modelName + "-" + parsed.version(), location, nsUri);
			}
		}
	}

	/** The lone {@code *.genmodel} sitting beside {@code ecore} (the generated-frozen marker), or {@code null}. */
	private static Path siblingGenmodel(Path ecore) throws IOException {
		Path dir = ecore.getParent();
		if (dir == null) {
			return null;
		}
		try (java.nio.file.DirectoryStream<Path> genmodels = Files.newDirectoryStream(dir, "*.genmodel")) {
			java.util.Iterator<Path> it = genmodels.iterator();
			return it.hasNext() ? it.next() : null;
		}
	}

	/**
	 * The fully-qualified {@code <Prefix>Package} interface a frozen genmodel's codegen emits — {@code
	 * <basePackage>.<ecorePackageName>.<Prefix>Package} — matching EMF's own package layout (the living tip's
	 * {@code org.acme.model.ExtlibraryPackage} is derived the same way). The {@code ecorePackageName} is the
	 * frozen Ecore's version-stamped root package name (e.g. {@code extlibrary100}); {@code basePackage} + {@code
	 * prefix} come from the genPackage that references this Ecore (else the first). Returns {@code null} when no
	 * genPackage carries a prefix — the caller then falls back to a dynamic_package.
	 */
	private static String generatedPackageClass(Path genmodel, String ecoreFileName, String ecoreRootName)
			throws ScaffoldException, IOException {
		org.w3c.dom.NodeList genPackages = parse(new String(Files.readAllBytes(genmodel), StandardCharsets.UTF_8))
				.getElementsByTagNameNS("*", "genPackages");
		Element chosen = null;
		for (int i = 0; i < genPackages.getLength(); i++) {
			Element gp = (Element) genPackages.item(i);
			if (chosen == null) {
				chosen = gp;
			}
			if (gp.getAttribute("ecorePackage").startsWith(ecoreFileName + "#")) {
				chosen = gp;
				break;
			}
		}
		if (chosen == null) {
			return null;
		}
		String basePackage = chosen.getAttribute("basePackage");
		String prefix = chosen.getAttribute("prefix");
		if (prefix.isEmpty() || ecoreRootName.isEmpty()) {
			return null;
		}
		String javaPackage = basePackage.isEmpty() ? ecoreRootName : basePackage + "." + ecoreRootName;
		return javaPackage + "." + prefix + "Package";
	}

	/**
	 * Ensures each wired {@code plugin.xml} is actually shipped by its bundle: for a native-PDE bundle (whose
	 * {@code plugin.xml} sits at the bundle root, beside {@code build.properties}) it adds {@code plugin.xml} to
	 * {@code bin.includes}. A no-op for Maven/Tycho (the {@code plugin.xml} is under {@code src/main/resources},
	 * which has no {@code build.properties} — it ships via the resources copy) and when {@code build.properties}
	 * is absent ({@link BuildPropertiesEngine#ensureBinIncludes} does not create it).
	 */
	private static void ensurePluginXmlShipped(Path... pluginXmls) throws IOException {
		for (Path pluginXml : pluginXmls) {
			if (pluginXml != null && pluginXml.getParent() != null) {
				BuildPropertiesEngine.ensureBinIncludes(pluginXml.getParent().resolve("build.properties"),
						Collections.singletonList("plugin.xml"));
			}
		}
	}

	/**
	 * Cuts the next version for a <b>versioned-corpus</b> model (every version in its own
	 * {@code <host>/<Segment>/<version>/} dir — the shape {@code ProjectScaffold} generates), where the
	 * living tip Ecore already sits at its frozen location. Rather than rewrite the tip in place (which
	 * would destroy the frozen version), it:
	 * <ol>
	 * <li>leaves the current version untouched (it is already frozen where it lives);</li>
	 * <li>writes the <i>new</i> version as a fresh {@code <host>/<Segment>/<newVersion>/} dir — a copy of
	 * the tip's schema with the bumped nsURI (root package name unchanged; a dynamic model has no
	 * generated Java to disambiguate), for the developer to edit into the new schema;</li>
	 * <li>scaffolds a <b>reflective</b> name-matching migrator {@code oldVersion -> newVersion}, matching
	 * the dynamic corpus's existing steps (no generated imports — the cause of the "expects a generated
	 * model" compile errors when the version-free path's type-safe copier was used here).</li>
	 * </ol>
	 *
	 * <p>Only the single-package dynamic case is handled; a generated model (a genmodel beside the tip)
	 * or a multi-package model in this layout is refused with guidance, rather than silently mis-scaffolded.
	 */
	private static Result bumpVersionedCorpus(FreezeAndBumpSpec spec, String livingXml, String oldNsUri,
			PackageCoordinate parsed, Version oldVersion, Version newVersion, String newNsUri, Frozen primary)
			throws ScaffoldException, IOException {
		if (!spec.getAdditionalEcores().isEmpty()) {
			throw new ScaffoldException("freeze-and-bump on a versioned corpus (the selected Ecore already lives in "
					+ "its own version directory) supports a single-package model; the multi-package case (additional "
					+ "Ecores) is not handled for this layout.");
		}
		if (spec.getLivingGenmodel() != null) {
			throw new ScaffoldException("freeze-and-bump on a versioned corpus (the selected Ecore already lives in "
					+ "its own version directory) is supported for dynamic models. This model is generated (a genmodel "
					+ "sits beside it): add the version with add-version, run codegen (generate-all), then scaffold the "
					+ "step with new-migrator.");
		}

		// Write the new version as a copy of the tip with the bumped nsURI (the developer edits it next).
		Path newDir = spec.getModelDirectory().resolve(parsed.host()).resolve(parsed.segment())
				.resolve(newVersion.toString());
		String newXml = livingXml.replace("nsURI=\"" + oldNsUri + "\"", "nsURI=\"" + newNsUri + "\"");
		if (newXml.equals(livingXml)) {
			throw new ScaffoldException("could not set the new nsURI on the copied version: nsURI '" + oldNsUri
					+ "' not found in " + spec.getLivingEcore());
		}
		List<Path> created = writeBytes(newDir, primary.fileName, newXml.getBytes(StandardCharsets.UTF_8),
				spec.isOverwrite());
		Path newVersionEcore = newDir.resolve(primary.fileName).toAbsolutePath();

		// Reflective migrator (no generated imports), oldVersion -> newVersion. The migrator classes live
		// under the migration package (its own BSN for a native-PDE split; = basePackage otherwise).
		MigratorSpec migratorSpec = new MigratorSpec()
				.setModelName(spec.getModelName())
				.setSourceVersion(oldVersion.toString())
				.setTargetVersion(newVersion.toString())
				.setBasePackage(spec.getMigrationBasePackage())
				.setNsUriBase(parsed.base())
				.setNsUriSegment(parsed.segment())
				.setScenario(spec.getScenario());
		List<Path> migratorFiles = MigratorScaffold.generate(migratorSpec, spec.getOutputDirectory(),
				spec.isOverwrite());

		EvolutionWiringEngine.Result pluginXmlWiring = null;
		// A split routes the migrator to the migration bundle's plugin.xml (its class lives there); else the
		// living project's. There is no terminal emodel_evolution to bump here (a dynamic versioned corpus
		// assembles its evolution from the scan), so this is a single wire regardless.
		Path wireInto = spec.getMigrationPluginXml() != null ? spec.getMigrationPluginXml() : spec.getPluginXml();
		if (wireInto != null) {
			// Also declare the new version's dynamic_package + content_parser, so the runtime scan
			// discovers it — the same shape ProjectScaffold wrote for the earlier versions. The resource
			// location mirrors that convention: <modelDir-name>/<host>/<Segment>/<version>/<file>.ecore.
			String location = spec.getModelDirectory().getFileName() + "/" + parsed.host() + "/" + parsed.segment()
					+ "/" + newVersion + "/" + primary.fileName;
			EvolutionWiringSpec wiringSpec = EvolutionWiringEngine.wiringSpecFor(migratorSpec)
					.setDynamicPackageId(spec.getModelName() + "-" + newVersion)
					.setDynamicPackageLocation(location)
					.setBumpTerminalUri(false);
			pluginXmlWiring = EvolutionWiringEngine.wire(wireInto, wiringSpec);
		}

		// bumped = the freshly-created new-version Ecore (the new tip); nothing was frozen anew (the old
		// version was already frozen where it lives), so frozenFiles is empty.
		return new Result(oldVersion.toString(), new ArrayList<Path>(), newVersionEcore, !created.isEmpty(),
				migratorFiles, null, pluginXmlWiring);
	}

	/**
	 * Finds the copier of the migrator whose target nsURI is {@code oldNsUri} (the just-frozen
	 * version) — that is the previous terminal copier — and rewrites its {@code livingJavaPkg.}
	 * references to {@code frozenJavaPkg.} (the freshly-frozen snapshot package, whose classes carry
	 * the same simple names). Returns the copier it rewrote, or {@code null} if none was found or the
	 * file already had no living-package reference (already reflective, or already re-pointed).
	 *
	 * <p>Purely textual and JDK-only, mirroring {@code EvolutionWiringEngine}'s plugin.xml edit: it
	 * matches the migrator (via {@link MigratorFileRefs}) and does a literal package substitution.
	 * The trailing dot keeps {@code com...widget.} from matching {@code com...widget200.}.
	 */
	private static Path repointPreviousCopier(Path outputDirectory, String basePackage, String oldNsUri,
			String livingJavaPkg, String frozenJavaPkg) throws IOException {
		Path migratorDir = outputDirectory.resolve((basePackage + ".migrator").replace('.', '/'));
		if (!Files.isDirectory(migratorDir)) {
			return null;
		}
		Path copier = null;
		try (java.nio.file.DirectoryStream<Path> migrators =
				Files.newDirectoryStream(migratorDir, "*.java")) {
			for (Path migrator : migrators) {
				String src = new String(Files.readAllBytes(migrator), StandardCharsets.UTF_8);
				if (!oldNsUri.equals(MigratorFileRefs.targetNsUri(src))) {
					continue;
				}
				copier = MigratorFileRefs.copierFile(src, outputDirectory);
				break;
			}
		}
		if (copier == null || !Files.isRegularFile(copier)) {
			return null;
		}
		String before = new String(Files.readAllBytes(copier), StandardCharsets.UTF_8);
		String after = before.replace(livingJavaPkg + ".", frozenJavaPkg + ".");
		if (after.equals(before)) {
			return null;
		}
		Files.write(copier, after.getBytes(StandardCharsets.UTF_8));
		return copier.toAbsolutePath();
	}

	/** A frozen package snapshot: its nsURI segment, version, source filename, and target dir. */
	private static final class Frozen {
		final String segment;
		final String version;
		final String fileName;
		final Path dir;

		Frozen(String segment, String version, String fileName, Path dir) {
			this.segment = segment;
			this.version = version;
			this.fileName = fileName;
			this.dir = dir;
		}
	}

	/** Reads a package Ecore's nsURI and returns its snapshot target (segment/version/dir), no write. */
	private static Frozen locate(Path ecore, Path modelDir) throws ScaffoldException, IOException {
		if (ecore == null || !Files.isRegularFile(ecore)) {
			throw new ScaffoldException("ecore not found: " + ecore);
		}
		String nsUri = parse(new String(Files.readAllBytes(ecore), StandardCharsets.UTF_8))
				.getDocumentElement().getAttribute("nsURI");
		if (nsUri.isEmpty()) {
			throw new ScaffoldException("Ecore root EPackage is missing nsURI: " + ecore);
		}
		PackageCoordinate parsed = PackageCoordinate.parse(nsUri);
		String version = parsed.version().toString();
		Path dir = modelDir.resolve(parsed.host()).resolve(parsed.segment()).resolve(version);
		return new Frozen(parsed.segment(), version, fileName(ecore), dir);
	}

	/**
	 * Freezes one package's Ecore: renames the root package to the version-suffixed
	 * {@code <segment><digits>}, keeps its nsURI, retargets any cross-Ecore references to the
	 * other packages' frozen dirs (e.g. {@code library.ecore}'s {@code patrons} type
	 * {@code person.ecore#//Person} → {@code ../../Person/1.1.1/person.ecore#//Person}), and
	 * writes it under {@code <modelDir>/<host>/<Segment>/<version>/}.
	 */
	private static Frozen freeze(Frozen self, Path ecore, List<Frozen> all, boolean overwrite, List<Path> collected,
			Map<String, String> packageRenames) throws ScaffoldException, IOException {
		String xml = new String(Files.readAllBytes(ecore), StandardCharsets.UTF_8);
		xml = retargetRefs(xml, self.fileName, all);
		Document doc = parse(xml);
		// Version-suffix the root package name off the package's OWN name (a valid identifier), not the
		// nsURI segment: for a brown-field model the segment is the nsURI packageId (e.g. 'extlibrary.ecore')
		// whose dot would make an invalid package name 'extlibrary.ecore100' and break codegen and the
		// genmodel editor's reconcile. The package name ('extlibrary') gives a clean 'extlibrary100'; for a
		// green-field model, where the segment already equals the package name, the result is unchanged.
		Element rootPackage = doc.getDocumentElement();
		String oldName = rootPackage.getAttribute("name");
		String newName = versionedPackageName(oldName, self.version);
		rootPackage.setAttribute("name", newName);
		if (!oldName.isEmpty() && !oldName.equals(newName)) {
			packageRenames.put(oldName, newName);
		}
		collected.addAll(writeXml(self.dir, self.fileName, doc, overwrite));
		return self;
	}

	/**
	 * Re-points a genmodel's package-qualified intra-references to the frozen packages' new names. A
	 * genmodel names a {@code GenFeature}/{@code GenClass} inside itself by a fragment that paths through
	 * the <em>gen-package</em> name (which mirrors the Ecore package name) — e.g.
	 * {@code labelFeature="#//extlibrary/Book/title"}. After the frozen Ecore's root package is renamed
	 * ({@code extlibrary} → {@code extlibrary210}), those references still name the old package and would
	 * not resolve. This rewrites each bare {@code #//<oldName>} fragment (anchored on the opening quote, so
	 * a {@code <file>.ecore#//Class} reference — whose fragment is a class name, not a package name — is
	 * left untouched) to {@code #//<newName>}.
	 */
	private static String retargetGenPackageRefs(String genmodelXml, Map<String, String> packageRenames) {
		String xml = genmodelXml;
		for (Map.Entry<String, String> rename : packageRenames.entrySet()) {
			xml = xml.replace("\"#//" + rename.getKey() + "/", "\"#//" + rename.getValue() + "/");
			xml = xml.replace("\"#//" + rename.getKey() + "\"", "\"#//" + rename.getValue() + "\"");
		}
		return xml;
	}

	/**
	 * The version-suffixed frozen package name: the root package name reduced to a valid Java identifier
	 * (non-identifier characters dropped), lower-cased, with the compact version appended — e.g.
	 * {@code extlibrary} + {@code 1.0.0} → {@code extlibrary100}, {@code library} + {@code 2.3.0} →
	 * {@code library230}.
	 */
	/**
	 * The name of a concrete generated class in {@code livingEcore} to cast to in a type-safe copier stub.
	 * Prefers the {@code modelName} when it is itself a concrete {@code EClass} — the green-field convention,
	 * where the model is named after its root class (e.g. {@code Library}) — and otherwise falls back to the
	 * model's first concrete {@code EClass}. This keeps the copier compiling for a brown-field model whose
	 * name is not a class (the EMF sample's model is {@code EXTLibrary} but its classes are {@code Book},
	 * {@code Library}, …). Falls back to {@code modelName} only if introspection fails or the model has no
	 * concrete class.
	 */
	private static String rootEClassName(Path livingEcore, String modelName) {
		try {
			List<String> classes = ModelIntrospector.concreteEClassNames(livingEcore);
			if (classes.contains(modelName)) {
				return modelName;
			}
			if (!classes.isEmpty()) {
				return classes.get(0);
			}
		} catch (Exception e) {
			// fall through to the model name
		}
		return modelName;
	}

	static String versionedPackageName(String rootPackageName, String version) throws ScaffoldException {
		return versionedPackageName(rootPackageName, Version.parse(version));
	}

	/** The version-suffixed frozen package name for an already-parsed {@link Version} (the {@link Lineage} home). */
	static String versionedPackageName(String rootPackageName, Version version) {
		String ident = rootPackageName == null ? "" : rootPackageName.replaceAll("[^A-Za-z0-9_]", "");
		if (ident.isEmpty()) {
			ident = "model";
		}
		return ident.toLowerCase() + version.compact();
	}

	/**
	 * Rewrites references to every package Ecore other than {@code selfFileName} — matched as
	 * {@code <file>#} so both {@code #/} and {@code #//Class} refs are caught — to the relative
	 * path of that package's frozen snapshot dir ({@code ../../<Segment>/<version>/<file>#}).
	 * Since every snapshot lives at {@code <host>/<Segment>/<version>/}, the relative path from
	 * any snapshot dir to any other is always {@code ../../}.
	 */
	private static String retargetRefs(String xml, String selfFileName, List<Frozen> all) {
		for (Frozen other : all) {
			if (other.fileName.equals(selfFileName)) {
				continue;
			}
			String relative = "../../" + other.segment + "/" + other.version + "/";
			xml = xml.replace(other.fileName + "#", relative + other.fileName + "#");
		}
		return xml;
	}

	/**
	 * Rewrites a frozen genmodel's {@code modelDirectory="..."} attribute to {@code newModelDirectory}
	 * (the Option B legacy project's Eclipse source root, e.g. {@code /widget-legacy/src/main/java}), so
	 * codegen emits the frozen types into the legacy project. Returns the XML unchanged when {@code
	 * newModelDirectory} is null/blank or the genmodel declares no {@code modelDirectory} — so the
	 * single-project path is untouched.
	 */
	private static String retargetModelDirectory(String genmodelXml, String newModelDirectory) {
		if (newModelDirectory == null || newModelDirectory.trim().isEmpty()) {
			return genmodelXml;
		}
		return genmodelXml.replaceFirst("modelDirectory=\"[^\"]*\"", java.util.regex.Matcher
				.quoteReplacement("modelDirectory=\"" + newModelDirectory.trim() + "\""));
	}

	/**
	 * Sets a {@code GenModel} attribute (e.g. {@code modelPluginID}, {@code complianceLevel}) to {@code value}:
	 * replaces the existing {@code attr="..."} if present, else inserts it into the {@code <genmodel:GenModel>}
	 * open tag. Returns the XML unchanged when {@code value} is null/blank — a purely textual edit, mirroring
	 * {@link #retargetModelDirectory}.
	 */
	private static String setGenModelAttribute(String genmodelXml, String attr, String value) {
		if (value == null || value.trim().isEmpty()) {
			return genmodelXml;
		}
		String v = value.trim();
		java.util.regex.Matcher existing = java.util.regex.Pattern.compile(attr + "=\"[^\"]*\"").matcher(genmodelXml);
		if (existing.find()) {
			return existing.replaceFirst(java.util.regex.Matcher.quoteReplacement(attr + "=\"" + v + "\""));
		}
		java.util.regex.Matcher root = java.util.regex.Pattern.compile("<genmodel:GenModel\\b").matcher(genmodelXml);
		if (root.find()) {
			int at = root.end();
			return genmodelXml.substring(0, at) + " " + attr + "=\"" + v + "\"" + genmodelXml.substring(at);
		}
		return genmodelXml;
	}

	/** The plug-in id a frozen genmodel's {@code modelDirectory} routes to — its first path segment (the
	 *  project), e.g. {@code /widget-legacy/src} &rarr; {@code widget-legacy}. */
	private static String pluginIdFromModelDirectory(String modelDirectory) {
		if (modelDirectory == null) {
			return null;
		}
		String d = modelDirectory.trim();
		while (d.startsWith("/")) {
			d = d.substring(1);
		}
		int slash = d.indexOf('/');
		return slash < 0 ? d : d.substring(0, slash);
	}

	// --- XML helpers (JDK DOM) ---

	private static Document parse(String xml) throws ScaffoldException {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(true);
			DocumentBuilder builder = factory.newDocumentBuilder();
			return builder.parse(new java.io.ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
		} catch (Exception e) {
			throw new ScaffoldException("could not parse Ecore XML: " + e.getMessage());
		}
	}

	private static List<Path> writeXml(Path dir, String fileName, Document doc, boolean overwrite)
			throws ScaffoldException, IOException {
		Path file = dir.resolve(fileName);
		List<Path> written = new ArrayList<Path>();
		if (Files.exists(file) && !overwrite) {
			return written;
		}
		Files.createDirectories(dir);
		try {
			Transformer transformer = TransformerFactory.newInstance().newTransformer();
			transformer.setOutputProperty(OutputKeys.INDENT, "yes");
			transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
			transformer.transform(new DOMSource(doc), new StreamResult(file.toFile()));
		} catch (Exception e) {
			throw new ScaffoldException("could not write Ecore " + file + ": " + e.getMessage());
		}
		written.add(file.toAbsolutePath());
		return written;
	}

	private static List<Path> writeBytes(Path dir, String fileName, byte[] content, boolean overwrite)
			throws IOException {
		Path file = dir.resolve(fileName);
		List<Path> written = new ArrayList<Path>();
		if (Files.exists(file) && !overwrite) {
			return written;
		}
		Files.createDirectories(dir);
		Files.write(file, content);
		written.add(file.toAbsolutePath());
		return written;
	}

	private static String fileName(Path path) {
		return path.getFileName().toString();
	}

}
