package com.humanfactor.emf.tools.model;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;

import com.humanfactor.emf.tools.model.Lineage.Kind;
import com.humanfactor.emf.tools.model.Lineage.Status;
import com.humanfactor.emf.tools.model.Lineage.Topology;
import com.humanfactor.emf.tools.model.PluginXmlModel.DynamicPackage;
import com.humanfactor.emf.tools.model.PluginXmlModel.GeneratedPackage;
import com.humanfactor.emf.tools.identity.PackageCoordinate;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Reconstructs a {@link Lineage} from an existing project's {@code plugin.xml}(s) — the inverse of {@link
 * Lineage#pluginXmlModel}. This is what lets the model be <em>read from reality</em>: a v1 project (or a
 * split reactor) adopts into the canonical model with no re-scaffold, which is the prerequisite for a
 * plan/diff (import → re-project → compare to disk) and for rewriting the engines to be model transforms.
 * See {@code docs/EModel-V2-Model-Driven-Generation-Design.md} §13.3.
 *
 * <p>Every fact is recovered from the registrations the projection emits, using the same derivation rules
 * in reverse: a version's kind from whether it is a {@code generated_package} or {@code dynamic_package};
 * its status from whether it matches the {@code emodel_evolution} terminal (the tip); base/segment from any
 * nsURI ({@link PackageCoordinate}); {@code basePackage}/root package/prefix from a generated tip's class;
 * {@code modelName}/{@code migrationBasePackage} from a {@code dynamic_package} id or a migrator class.
 *
 * <p><b>Recoverability.</b> A lineage with a generated tip and/or migrators round-trips exactly. A
 * purely-dynamic model exposes no generated class, so its {@code basePackage}/prefix are not present in the
 * {@code plugin.xml}; the importer falls back to the migration package (or the model name) and never
 * fabricates a class — those fields simply are not needed to re-project a dynamic model's registrations.
 *
 * <p><b>Corpus-aware construction.</b> A {@code plugin.xml} is not always the complete record of the frozen
 * versions: a version frozen while the model was still a single project leaves a corpus directory but <em>no
 * {@code dynamic_package}</em> (a single-project freeze registers none — there is no legacy bundle yet), and
 * when a split later happens that older snapshot travels with the corpus while remaining absent from every
 * {@code plugin.xml} (the reported "no v1.0.0 descriptor" symptom). The {@code fromSplit} overloads that take
 * a {@code corpusRoot} close this gap: the legacy bundle's {@code <host>/<segment>/<version>/} tree is the
 * <em>authority</em> for which frozen versions exist and whether each is generated (a sibling {@code
 * .genmodel}) or dynamic, so every frozen snapshot on disk is merged into the model even when no registration
 * names it. This is the prerequisite for the LEGACY registration to become a pure projection (import corpus +
 * plugin.xml → project LEGACY → reconcile) rather than the engine's bespoke filesystem walk.
 */
public final class LineageImporter {

	private LineageImporter() {
	}

	/** Reconstructs a single-project lineage from one {@code plugin.xml}'s content. */
	public static Lineage fromSingleProject(String pluginXml) throws ScaffoldException {
		return fromSingleProject(LineageIdentity.NONE, pluginXml);
	}

	/** Reconstructs a split lineage by merging the living / legacy / migration bundles' {@code plugin.xml}s. */
	public static Lineage fromSplit(String livingXml, String legacyXml, String migrationXml) throws ScaffoldException {
		return fromSplit(LineageIdentity.NONE, livingXml, legacyXml, migrationXml);
	}

	/**
	 * Reconstructs a single-project lineage, taking the caller-supplied {@code identity} for any fact it
	 * provides (a null field falls back to reconstruction from the {@code plugin.xml}).
	 */
	public static Lineage fromSingleProject(LineageIdentity identity, String pluginXml) throws ScaffoldException {
		return reconstruct(List.of(parseOrEmpty(pluginXml)), List.of(), Topology.SINGLE_PROJECT, identity);
	}

	/**
	 * Reconstructs a split lineage from the three bundles, taking the caller-supplied {@code identity} for any
	 * fact it provides — chiefly the case-sensitive {@code modelName} a living bundle may not be able to supply.
	 */
	public static Lineage fromSplit(LineageIdentity identity, String livingXml, String legacyXml, String migrationXml)
			throws ScaffoldException {
		return reconstruct(List.of(parseOrEmpty(livingXml), parseOrEmpty(legacyXml), parseOrEmpty(migrationXml)),
				List.of(), Topology.SPLIT, identity);
	}

	/**
	 * Reconstructs a split lineage from the three bundles <em>and</em> the legacy bundle's corpus tree, merging
	 * in every frozen version present on disk under {@code corpusRoot} — including snapshots that no {@code
	 * plugin.xml} declares (the pre-split single-project freezes). A {@code null} {@code corpusRoot} (or a
	 * non-directory) reduces to the plugin.xml-only reconstruction.
	 */
	public static Lineage fromSplit(LineageIdentity identity, String livingXml, String legacyXml, String migrationXml,
			Path corpusRoot) throws ScaffoldException, IOException {
		return reconstruct(List.of(parseOrEmpty(livingXml), parseOrEmpty(legacyXml), parseOrEmpty(migrationXml)),
				scanCorpus(corpusRoot), Topology.SPLIT, identity);
	}

	/**
	 * Reads a corpus-aware split lineage from the three bundle {@code plugin.xml} files and the legacy corpus
	 * root on disk (any plugin.xml may be absent → empty; a null/absent {@code corpusRoot} → no corpus merge).
	 */
	public static Lineage fromSplit(Path livingXml, Path legacyXml, Path migrationXml, Path corpusRoot,
			LineageIdentity identity) throws ScaffoldException, IOException {
		return fromSplit(identity, readOrEmpty(livingXml), readOrEmpty(legacyXml), readOrEmpty(migrationXml),
				corpusRoot);
	}

	/** Parses {@code plugin.xml} content, treating blank/absent content as an empty (no-declarations) model. */
	private static PluginXmlModel parseOrEmpty(String pluginXml) throws ScaffoldException {
		return pluginXml == null || pluginXml.trim().isEmpty()
				? new PluginXmlModel(List.of(), List.of(), List.of(), null) : PluginXmlModel.parse(pluginXml);
	}

	/** Reads a single-project lineage from a {@code plugin.xml} file on disk. */
	public static Lineage fromSingleProject(Path pluginXml) throws ScaffoldException, IOException {
		return fromSingleProject(read(pluginXml));
	}

	/** Reads a split lineage from the three bundle {@code plugin.xml} files on disk (any may be absent → empty). */
	public static Lineage fromSplit(Path livingXml, Path legacyXml, Path migrationXml)
			throws ScaffoldException, IOException {
		return fromSplit(readOrEmpty(livingXml), readOrEmpty(legacyXml), readOrEmpty(migrationXml));
	}

	// --- core reconstruction ---------------------------------------------------------------------------

	/** A frozen snapshot discovered on disk in the legacy corpus: its nsURI and whether it ships generated code. */
	private record CorpusVersion(String nsUri, Kind kind) {
	}

	private static Lineage reconstruct(List<PluginXmlModel> models, List<CorpusVersion> corpusFrozen, Topology topology,
			LineageIdentity id) throws ScaffoldException {
		List<GeneratedPackage> generated = new ArrayList<GeneratedPackage>();
		List<DynamicPackage> dynamic = new ArrayList<DynamicPackage>();
		List<PluginXmlModel.Migrator> migrators = new ArrayList<PluginXmlModel.Migrator>();
		String terminalNsUri = null;
		for (PluginXmlModel m : models) {
			generated.addAll(m.generatedPackages());
			dynamic.addAll(m.dynamicPackages());
			migrators.addAll(m.migrators());
			if (m.terminal() != null && terminalNsUri == null) {
				terminalNsUri = m.terminal().nsUri();
			}
		}
		if (generated.isEmpty() && dynamic.isEmpty() && terminalNsUri == null && corpusFrozen.isEmpty()) {
			throw new ScaffoldException("nothing to reconstruct a lineage from: no generated_package, dynamic_package, "
					+ "emodel_evolution terminal, or corpus snapshot");
		}

		// Identity from any declared nsURI (a terminal, or a corpus snapshot, alone suffices): base + segment are
		// shared by every version.
		String anyNsUri = !generated.isEmpty() ? generated.get(0).nsUri()
				: !dynamic.isEmpty() ? dynamic.get(0).nsUri()
				: terminalNsUri != null ? terminalNsUri : corpusFrozen.get(0).nsUri();
		PackageCoordinate anyCoord = PackageCoordinate.parse(anyNsUri);
		String base = or(id.base(), anyCoord.base());
		String segment = or(id.segment(), anyCoord.segment());

		// The living tip: the version the terminal names, else the one shipped at a flat (non-corpus) location,
		// else the highest version.
		String livingNsUri = terminalNsUri != null ? terminalNsUri
				: flatLocationNsUri(generated, dynamic, base, segment);

		// Versions, keyed + de-duplicated by their version number. Dynamics first, then generated, so a version
		// mistakenly declared as BOTH (the "both dynamic and generated" defect) resolves to generated — the
		// correct survivor — and a plan can then flag the redundant dynamic declaration for removal.
		Map<String, Lineage.ModelVersion> byVersion = new LinkedHashMap<String, Lineage.ModelVersion>();
		for (DynamicPackage d : dynamic) {
			putVersion(byVersion, d.nsUri(), Kind.DYNAMIC, livingNsUri);
		}
		for (GeneratedPackage g : generated) {
			putVersion(byVersion, g.nsUri(), Kind.GENERATED, livingNsUri);
		}
		// The terminal names a version that has no package declaration (a terminal-only tip — its EPackage is
		// discovered by the scan, or it is not yet registered). Record it as a NONE-kind living version so the
		// bundle round-trips (project → terminal only) instead of being rejected for having no packages.
		if (terminalNsUri != null && !byVersion.containsKey(versionOf(terminalNsUri).toString())) {
			Version tv = versionOf(terminalNsUri);
			byVersion.put(tv.toString(), new Lineage.ModelVersion(tv, Kind.NONE, Status.LIVING));
		}

		// Merge frozen snapshots the corpus tree holds but no plugin.xml declares (pre-split single-project
		// freezes). The corpus is the authority for which frozen versions exist and each one's kind; a version
		// already recovered from a registration (or the tip) keeps that reconstruction — the corpus only adds the
		// missing ones, always as FROZEN (the corpus never holds the living tip's flat snapshot).
		for (CorpusVersion c : corpusFrozen) {
			Version cv = versionOf(c.nsUri());
			if (!byVersion.containsKey(cv.toString())) {
				byVersion.put(cv.toString(), new Lineage.ModelVersion(cv, c.kind(), Status.FROZEN));
			}
		}

		// basePackage / rootPackageName / genPackagePrefix from the LIVING generated tip (the only place the
		// plain, un-versioned package name appears); a dynamic tip leaves them for the fallbacks below.
		GeneratedPackage livingGenerated = findByNsUri(generated, livingNsUri);
		ClassParts tip = livingGenerated != null ? parseGeneratedClass(livingGenerated.className()) : null;

		// migrationBasePackage from a migrator class (preserves case). modelName from the supplied identity when
		// present — else from a dynamic id or migrator class; the derivation is only attempted when NOT supplied,
		// so a bundle that cannot yield the model name (a generated tip with no dynamic id / migrator) is fine as
		// long as the caller provides it (the identity-from-spec fix).
		String migrationBasePackage = or(id.migrationBasePackage(),
				migrators.isEmpty() ? null : migrationBasePackageOf(migrators.get(0).migratorClass()));
		String modelName = id.modelName() != null ? id.modelName() : deriveModelName(dynamic, migrators, models);

		// fileBaseName + extension from any ecore/genmodel resource location.
		FileParts file = fileParts(generated, dynamic);

		Lineage.Builder b = Lineage.builder()
				.base(base).segment(segment)
				.modelName(modelName)
				.basePackage(or(id.basePackage(), tip != null ? tip.basePackage : migrationBasePackage))
				.migrationBasePackage(migrationBasePackage)
				.rootPackageName(or(id.rootPackageName(), tip != null ? tip.ecorePackageName : null))
				.genPackagePrefix(or(id.genPackagePrefix(), tip != null ? tip.prefix : null))
				.fileBaseName(or(id.fileBaseName(), file.baseName)).fileExtension(or(id.fileExtension(), file.extension))
				.topology(topology);
		// A single project that declares no terminal and no flat tip keeps every version at its versioned corpus
		// path, as ProjectScaffold and Freeze and Bump lay out a plain project: it is scan-assembled, so project it
		// back in that shape rather than as a flat tip with a terminal.
		if (topology == Topology.SINGLE_PROJECT && terminalNsUri == null && livingNsUri == null
				&& (!dynamic.isEmpty() || !generated.isEmpty())) {
			b.scanAssembled(true);
		}
		for (Lineage.ModelVersion v : sortedByVersion(byVersion.values())) {
			b.version(v.number().toString(), v.kind(), v.status());
		}
		for (PluginXmlModel.Migrator mig : migrators) {
			Version src = versionOf(mig.sourcePackageUri());
			// Preserve a hand-named / legacy migrator class verbatim; keep a convention-named one derivation-driven
			// (null override) so a later re-home (e.g. toSplit) still re-derives it. migrationBasePackage is
			// non-null here — it was recovered from a migrator's class.
			String convention = migrationBasePackage + ".migrator." + modelName + "Migrator" + src.classSuffix();
			String override = mig.migratorClass().equals(convention) ? null : mig.migratorClass();
			b.step(src.toString(), versionOf(mig.targetPackageUri()).toString(), override);
		}
		return b.build();
	}

	/** The override when present, else the reconstructed fallback. */
	private static String or(String override, String reconstructed) {
		return override != null ? override : reconstructed;
	}

	private static void putVersion(Map<String, Lineage.ModelVersion> byVersion, String nsUri, Kind kind,
			String livingNsUri) throws ScaffoldException {
		Version number = versionOf(nsUri);
		Status status = nsUri.equals(livingNsUri) ? Status.LIVING : Status.FROZEN;
		byVersion.put(number.toString(), new Lineage.ModelVersion(number, kind, status));
	}

	// --- derivation helpers (the projection rules, in reverse) -----------------------------------------

	/** {@code basePackage} / {@code ecorePackageName} / {@code prefix} recovered from a {@code <Prefix>Package} FQN. */
	private static final class ClassParts {
		final String basePackage;
		final String ecorePackageName;
		final String prefix;

		ClassParts(String basePackage, String ecorePackageName, String prefix) {
			this.basePackage = basePackage;
			this.ecorePackageName = ecorePackageName;
			this.prefix = prefix;
		}
	}

	private static ClassParts parseGeneratedClass(String fqn) {
		int lastDot = fqn.lastIndexOf('.');
		String simple = lastDot < 0 ? fqn : fqn.substring(lastDot + 1);
		String pkg = lastDot < 0 ? "" : fqn.substring(0, lastDot);
		String prefix = simple.endsWith("Package") ? simple.substring(0, simple.length() - "Package".length()) : simple;
		int pkgDot = pkg.lastIndexOf('.');
		String ecorePackageName = pkgDot < 0 ? pkg : pkg.substring(pkgDot + 1);
		String basePackage = pkgDot < 0 ? "" : pkg.substring(0, pkgDot);
		return new ClassParts(basePackage, ecorePackageName, prefix);
	}

	/** The model name from a {@code dynamic_package} id ({@code <Model>-<version>}), a migrator class, or the terminal. */
	private static String deriveModelName(List<DynamicPackage> dynamic, List<PluginXmlModel.Migrator> migrators,
			List<PluginXmlModel> models) throws ScaffoldException {
		for (DynamicPackage d : dynamic) {
			if (d.extensionId() != null && !d.extensionId().isEmpty()) {
				String suffix = "-" + versionOf(d.nsUri());
				if (d.extensionId().endsWith(suffix)) {
					return d.extensionId().substring(0, d.extensionId().length() - suffix.length());
				}
			}
		}
		for (PluginXmlModel.Migrator m : migrators) {
			int dot = m.migratorClass().lastIndexOf('.');
			String simple = dot < 0 ? m.migratorClass() : m.migratorClass().substring(dot + 1);
			int at = simple.indexOf("Migrator");
			if (at > 0) {
				return simple.substring(0, at);
			}
		}
		for (PluginXmlModel m : models) {
			if (m.terminal() != null && m.terminal().location() != null && m.terminal().location().endsWith(".evolution")) {
				return m.terminal().location().substring(0, m.terminal().location().length() - ".evolution".length());
			}
		}
		throw new ScaffoldException("could not recover the model name from the plugin.xml registrations");
	}

	/** {@code migrationBasePackage} from a migrator FQN {@code <migBase>.migrator.<Class>} → {@code <migBase>}. */
	private static String migrationBasePackageOf(String migratorFqn) {
		int migrator = migratorFqn.lastIndexOf(".migrator.");
		return migrator < 0 ? migratorFqn : migratorFqn.substring(0, migrator);
	}

	/** File base name + extension from any resource location ({@code model/…/<base>.<ext>}). */
	private static final class FileParts {
		final String baseName;
		final String extension;

		FileParts(String baseName, String extension) {
			this.baseName = baseName;
			this.extension = extension;
		}
	}

	private static FileParts fileParts(List<GeneratedPackage> generated, List<DynamicPackage> dynamic) {
		for (DynamicPackage d : dynamic) {
			FileParts p = fileParts(d.location());
			if (p != null) {
				return p;
			}
		}
		for (GeneratedPackage g : generated) {
			FileParts p = fileParts(g.genModel());
			if (p != null) {
				// genModel gives the base name; the Ecore extension defaults to "ecore".
				return new FileParts(p.baseName, "ecore");
			}
		}
		return new FileParts(null, null);
	}

	private static FileParts fileParts(String location) {
		if (location == null || location.isEmpty()) {
			return null;
		}
		String file = location.substring(location.lastIndexOf('/') + 1);
		int dot = file.lastIndexOf('.');
		return dot < 0 ? new FileParts(file, null) : new FileParts(file.substring(0, dot), file.substring(dot + 1));
	}

	/** The nsURI whose resource ships at a flat {@code model/<file>} location (the tip) — a terminal-less fallback. */
	private static String flatLocationNsUri(List<GeneratedPackage> generated, List<DynamicPackage> dynamic,
			String base, String segment) {
		for (DynamicPackage d : dynamic) {
			if (isFlat(d.location())) {
				return d.nsUri();
			}
		}
		for (GeneratedPackage g : generated) {
			if (isFlat(g.genModel())) {
				return g.nsUri();
			}
		}
		return null; // no flat location -> putVersion falls back to none-living; the highest is chosen below
	}

	private static boolean isFlat(String location) {
		return location != null && location.startsWith("model/") && location.indexOf('/', "model/".length()) < 0;
	}

	private static GeneratedPackage findByNsUri(List<GeneratedPackage> generated, String nsUri) {
		for (GeneratedPackage g : generated) {
			if (g.nsUri().equals(nsUri)) {
				return g;
			}
		}
		return null;
	}

	private static Version versionOf(String nsUri) throws ScaffoldException {
		return PackageCoordinate.parse(nsUri).version();
	}

	/**
	 * Orders versions ascending and, when no version was flagged living (a terminal-less, flat-location-less
	 * import), promotes the highest to {@link Status#LIVING} so the model stays well-formed.
	 */
	private static List<Lineage.ModelVersion> sortedByVersion(java.util.Collection<Lineage.ModelVersion> values) {
		List<Lineage.ModelVersion> list = new ArrayList<Lineage.ModelVersion>(values);
		list.sort((a, b) -> a.number().compareTo(b.number()));
		boolean anyLiving = false;
		for (Lineage.ModelVersion v : list) {
			anyLiving = anyLiving || v.status() == Status.LIVING;
		}
		if (!anyLiving && !list.isEmpty()) {
			int last = list.size() - 1;
			Lineage.ModelVersion top = list.get(last);
			list.set(last, new Lineage.ModelVersion(top.number(), top.kind(), Status.LIVING));
		}
		return list;
	}

	// --- corpus scan (the filesystem authority for frozen versions) ------------------------------------

	/**
	 * Walks {@code corpusRoot}'s {@code <host>/<segment>/<version>/} tree and returns one {@link CorpusVersion}
	 * per frozen Ecore, keyed off the Ecore's own {@code nsURI}. A snapshot with a sibling {@code .genmodel}
	 * (codegen ran into the legacy project) is {@link Kind#GENERATED}, one without is {@link Kind#DYNAMIC} —
	 * the same generated-vs-dynamic rule the engine's registration uses. Returns an empty list when {@code
	 * corpusRoot} is null or not a directory. Ecores are visited in sorted path order for a stable result.
	 */
	private static List<CorpusVersion> scanCorpus(Path corpusRoot) throws ScaffoldException, IOException {
		if (corpusRoot == null || !Files.isDirectory(corpusRoot)) {
			return List.of();
		}
		List<Path> ecores = new ArrayList<Path>();
		try (java.util.stream.Stream<Path> walk = Files.walk(corpusRoot)) {
			walk.filter(Files::isRegularFile)
					.filter(p -> p.getFileName().toString().endsWith(".ecore"))
					.forEach(ecores::add);
		}
		Collections.sort(ecores);
		List<CorpusVersion> versions = new ArrayList<CorpusVersion>();
		for (Path ecore : ecores) {
			String nsUri = ecoreNsUri(ecore);
			if (nsUri == null || nsUri.isEmpty()) {
				continue;
			}
			versions.add(new CorpusVersion(nsUri, hasSiblingGenmodel(ecore) ? Kind.GENERATED : Kind.DYNAMIC));
		}
		return versions;
	}

	/** The {@code nsURI} attribute of an Ecore's root {@code EPackage} element, or {@code null} if unreadable. */
	private static String ecoreNsUri(Path ecore) throws ScaffoldException, IOException {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(true);
			Element root = factory.newDocumentBuilder()
					.parse(new java.io.ByteArrayInputStream(Files.readAllBytes(ecore))).getDocumentElement();
			return root == null ? null : root.getAttribute("nsURI");
		} catch (IOException e) {
			throw e;
		} catch (Exception e) {
			throw new ScaffoldException("could not parse corpus Ecore " + ecore + ": " + e.getMessage());
		}
	}

	/** Whether a lone {@code *.genmodel} sits beside {@code ecore} — the generated-frozen marker. */
	private static boolean hasSiblingGenmodel(Path ecore) throws IOException {
		Path dir = ecore.getParent();
		if (dir == null) {
			return false;
		}
		try (java.nio.file.DirectoryStream<Path> genmodels = Files.newDirectoryStream(dir, "*.genmodel")) {
			return genmodels.iterator().hasNext();
		}
	}

	private static String read(Path p) throws IOException {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}

	private static String readOrEmpty(Path p) throws IOException {
		return p != null && Files.isRegularFile(p) ? read(p) : "";
	}
}
