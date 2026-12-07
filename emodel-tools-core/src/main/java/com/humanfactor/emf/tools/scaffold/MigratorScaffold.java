package com.humanfactor.emf.tools.scaffold;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import com.humanfactor.emf.tools.identity.Identifiers;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.spec.MigrationScenario;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Generates a migrator + copier pair for one EModel version step, following the
 * Library-corpus conventions (see docs/Library-Evolution-Test-Cases.md §4). The
 * generated classes are named for the <b>source</b> version, extend the project's
 * base copier / {@code CopierMigrator}, and carry the source/target namespace URIs
 * — exactly what a scanning evolution builder discovers by convention.
 *
 * <p>UI-agnostic: no Maven or Eclipse dependency, so the same engine backs the
 * Maven goal and (later) an Eclipse wizard.
 */
public final class MigratorScaffold {

	private MigratorScaffold() {
	}

	/**
	 * Writes the copier and migrator source files under {@code sourceRoot}.
	 *
	 * @param spec       the (validated) inputs.
	 * @param sourceRoot the Java source root the packages are created under.
	 * @param overwrite  overwrite existing files instead of skipping them.
	 * @return the files written (absolute paths); files skipped because they exist
	 *         and {@code overwrite} is false are not included.
	 * @throws ScaffoldException on invalid input.
	 * @throws IOException       on a write failure.
	 */
	public static List<Path> generate(MigratorSpec spec, Path sourceRoot, boolean overwrite)
			throws ScaffoldException, IOException {

		Version source = Version.parse(spec.getSourceVersion());
		Version target = Version.parse(spec.getTargetVersion());
		validate(spec, source, target);

		String suffix = source.classSuffix();
		String copierClass = spec.getCopierClassPrefix() + suffix;
		String migratorClass = spec.getMigratorClassPrefix() + suffix;

		String copierSource = renderCopier(spec, source, target, copierClass);
		String migratorSource = renderMigrator(spec, source, target, copierClass, migratorClass);

		List<Path> written = new ArrayList<Path>();
		written.addAll(write(sourceRoot, spec.getCopierPackage(), copierClass, copierSource, overwrite));
		written.addAll(write(sourceRoot, spec.getMigratorPackage(), migratorClass, migratorSource, overwrite));
		return written;
	}

	/** The outcome of {@link #reconcile}: whether the copier was created fresh or merged into. */
	public static final class ReconcileResult {
		/** How the reconcile resolved. */
		public enum Kind { CREATED, MERGED, UNCHANGED }

		private final Kind kind;
		private final List<Path> written;
		private final Path copier;
		private final List<String> addedHooks;
		private final boolean renamesRefreshed;

		ReconcileResult(Kind kind, List<Path> written, Path copier, List<String> addedHooks,
				boolean renamesRefreshed) {
			this.kind = kind;
			this.written = written;
			this.copier = copier;
			this.addedHooks = addedHooks;
			this.renamesRefreshed = renamesRefreshed;
		}

		public Kind getKind() {
			return kind;
		}

		/** Files written when a copier/migrator pair was created fresh. */
		public List<Path> getWritten() {
			return written;
		}

		/** The existing copier that was merged into (null when CREATED). */
		public Path getCopier() {
			return copier;
		}

		/** Hook methods appended to an existing copier (e.g. {@code copyContainment}). */
		public List<String> getAddedHooks() {
			return addedHooks;
		}

		/** True when the machine-managed rename block was (re)written in an existing copier. */
		public boolean isRenamesRefreshed() {
			return renamesRefreshed;
		}

		public String render() {
			switch (kind) {
				case CREATED:
					return "Created delta-shaped copier + migrator (" + written.size() + " file(s)).";
				case MERGED:
					StringBuilder sb = new StringBuilder("Merged into " + copier.getFileName() + ": ");
					sb.append(renamesRefreshed ? "renames refreshed" : "renames unchanged");
					sb.append(addedHooks.isEmpty() ? ", no hooks added" : ", added hook(s) " + String.join(", ", addedHooks));
					return sb.toString();
				default:
					return "No change — the copier already covers this delta (" + copier.getFileName() + ").";
			}
		}
	}

	/**
	 * Reconciles the copier with the current schema delta, re-runnably and without clobbering
	 * hand-written migration logic:
	 * <ul>
	 *   <li><b>Absent</b> copier → generates it <i>delta-shaped</i>: a hook stubbed for every
	 *       {@link MigratorSpec#getScenarios() scenario} the delta implies, plus the declared
	 *       renames. (Ordinary {@link #generate}.)</li>
	 *   <li><b>Existing</b> copier → a <i>safe additive merge</i>: the machine-managed rename block
	 *       (between markers) is regenerated to match the current detection, and a hook stub is
	 *       appended for any implied scenario whose method is not already present. Existing method
	 *       bodies are never touched.</li>
	 * </ul>
	 * This lets the copier be re-synced to the schema as it evolves, which the create-if-absent
	 * {@link #generate} cannot do.
	 *
	 * @param overwrite when true, an existing copier is regenerated fresh instead of merged.
	 */
	public static ReconcileResult reconcile(MigratorSpec spec, Path sourceRoot, boolean overwrite)
			throws ScaffoldException, IOException {
		Version source = Version.parse(spec.getSourceVersion());
		Version target = Version.parse(spec.getTargetVersion());
		validate(spec, source, target);

		String copierClass = spec.getCopierClassPrefix() + source.classSuffix();
		Path copierFile = sourceRoot.resolve(spec.getCopierPackage().replace('.', '/')).resolve(copierClass + ".java");

		if (!Files.exists(copierFile) || overwrite) {
			List<Path> written = generate(spec, sourceRoot, overwrite);
			return new ReconcileResult(ReconcileResult.Kind.CREATED, written, null, new ArrayList<String>(), false);
		}

		String original = new String(Files.readAllBytes(copierFile), StandardCharsets.UTF_8);

		// 1. Refresh the machine-managed rename block (between markers), or insert one if absent.
		String content = refreshRenamesBlock(original, spec);
		boolean renamesRefreshed = !content.equals(original);

		// 2. Append a hook stub for each implied scenario whose method isn't already in the copier.
		List<String> addedHooks = new ArrayList<String>();
		java.util.LinkedHashMap<String, MigrationScenario> byHook =
				new java.util.LinkedHashMap<String, MigrationScenario>();
		for (MigrationScenario s : spec.getScenarios()) {
			String method = hookMethodName(s);
			// finalize is abstract, so an existing copier always has it — never append it.
			if (!method.equals("finalize") && !byHook.containsKey(method) && !content.contains(method + "(")) {
				byHook.put(method, s);
			}
		}
		for (java.util.Map.Entry<String, MigrationScenario> entry : byHook.entrySet()) {
			content = appendHook(content, spec, source, target, entry.getValue());
			addedHooks.add(entry.getKey());
		}

		boolean changed = !content.equals(original);
		if (changed) {
			Files.write(copierFile, content.getBytes(StandardCharsets.UTF_8));
			return new ReconcileResult(ReconcileResult.Kind.MERGED, new ArrayList<Path>(), copierFile, addedHooks,
					renamesRefreshed);
		}
		return new ReconcileResult(ReconcileResult.Kind.UNCHANGED, new ArrayList<Path>(), copierFile,
				addedHooks, false);
	}

	private static void validate(MigratorSpec spec, Version source, Version target) throws ScaffoldException {
		Identifiers.requireIdentifier("modelName", spec.getModelName());
		Identifiers.requirePackage("basePackage", spec.getBasePackage());
		if (target.compareTo(source) <= 0) {
			throw new ScaffoldException("targetVersion (" + target + ") must be greater than sourceVersion ("
					+ source + ")");
		}
		if (spec.isTypeSafe()) {
			Identifiers.requirePackage("generatedBasePackage", spec.getGeneratedBasePackage());
			Identifiers.requireIdentifier("generatedClassName", spec.getGeneratedClassName());
			if (spec.isGeneratedSource()) {
				Identifiers.requirePackage("sourceGeneratedPackage", spec.getSourceGeneratedPackage());
			}
			if (spec.isGeneratedTarget()) {
				Identifiers.requirePackage("targetGeneratedPackage", spec.getTargetGeneratedPackage());
			}
		}
		for (MigratorSpec.ClassRename rename : spec.getClassRenames()) {
			Identifiers.requireIdentifier("class rename source", rename.getOldName());
			Identifiers.requireIdentifier("class rename target", rename.getNewName());
		}
		for (MigratorSpec.FeatureRename rename : spec.getFeatureRenames()) {
			Identifiers.requireIdentifier("feature rename class", rename.getEClassName());
			Identifiers.requireIdentifier("feature rename source", rename.getOldName());
			Identifiers.requireIdentifier("feature rename target", rename.getNewName());
		}
	}

	// --- templates ---

	/**
	 * The copier constructor: {@code super(targetEModel)} plus any declared renames baked in as
	 * {@code declareClassRename}/{@code declareFeatureRename} calls (inherited from
	 * {@code NameMatchingVersionCopier}). A rename is thus a one-line declaration in the generated
	 * copier rather than a hand-written {@code mapToDifferent*} override.
	 */
	/** Start marker of the machine-managed rename block, so {@code reconcile} can refresh just it. */
	static final String RENAMES_BEGIN = "\t\t// >>> declared renames (managed by reconcile-migrator)\n";
	/** End marker of the machine-managed rename block. */
	static final String RENAMES_END = "\t\t// <<< declared renames\n";

	private static String renderConstructor(MigratorSpec spec, String copierClass) {
		StringBuilder sb = new StringBuilder();
		sb.append("\tpublic ").append(copierClass).append("(EModel targetEModel) {\n");
		sb.append("\t\tsuper(targetEModel);\n");
		sb.append(renderRenamesBlock(spec));
		sb.append("\t}\n\n");
		return sb.toString();
	}

	/**
	 * The machine-managed rename declarations, wrapped in markers so {@code reconcile} can regenerate
	 * exactly this block in an existing copier without touching hand-written code. Empty when there
	 * are no renames.
	 */
	private static String renderRenamesBlock(MigratorSpec spec) {
		if (!spec.hasRenames()) {
			return "";
		}
		StringBuilder sb = new StringBuilder();
		sb.append(RENAMES_BEGIN);
		for (MigratorSpec.ClassRename rename : spec.getClassRenames()) {
			sb.append("\t\tdeclareClassRename(\"").append(rename.getOldName()).append("\", \"")
					.append(rename.getNewName()).append("\");\n");
		}
		for (MigratorSpec.FeatureRename rename : spec.getFeatureRenames()) {
			sb.append("\t\tdeclareFeatureRename(\"").append(rename.getEClassName()).append("\", \"")
					.append(rename.getOldName()).append("\", \"").append(rename.getNewName()).append("\");\n");
		}
		sb.append(RENAMES_END);
		return sb.toString();
	}

	private static String renderCopier(MigratorSpec spec, Version source, Version target, String copierClass) {
		if (spec.getScenario() != MigrationScenario.UNSPECIFIED) {
			return renderScenarioCopier(spec, source, target, copierClass);
		}
		return spec.isTypeSafe()
				? renderTypeSafeCopier(spec, source, target, copierClass)
				: renderReflectiveCopier(spec, source, target, copierClass);
	}

	/**
	 * Renders a copier that pre-stubs the one hook the {@link MigrationScenario} needs
	 * (copyAttribute / copyContainment / getTargetEPackage / finalize), rather than the
	 * generic {@code UNSPECIFIED} skeleton. For a type-safe step the object parameters are
	 * cast to the concrete generated classes so the developer edits typed accessors.
	 */
	private static String renderScenarioCopier(MigratorSpec spec, Version source, Version target, String copierClass) {
		java.util.Set<MigrationScenario> scenarios = spec.getScenarios();
		MigrationScenario primary = spec.getScenario();
		String base = spec.getCopierBaseClass();
		String rootClass = spec.getGeneratedClassName();
		String targetFqn = spec.getTargetGeneratedPackage() + "." + rootClass;

		// EMF imports the pre-stubbed hooks need, in addition to EObject (union across scenarios).
		List<String> ecoreTypes = new ArrayList<String>();
		for (MigrationScenario s : scenarios) {
			for (String t : ecoreTypesFor(s)) {
				if (!ecoreTypes.contains(t)) {
					ecoreTypes.add(t);
				}
			}
		}

		StringBuilder sb = new StringBuilder();
		sb.append("package ").append(spec.getCopierPackage()).append(";\n\n");
		sb.append("import org.eclipse.emf.ecore.EObject;\n");
		for (String t : ecoreTypes) {
			sb.append("import org.eclipse.emf.ecore.").append(t).append(";\n");
		}
		sb.append("\n");
		sb.append("import com.humanfactor.emf.emodel.EModel;\n");
		if (spec.isGeneratedSource()) {
			sb.append("import ").append(spec.getSourceGeneratedPackage()).append('.').append(rootClass).append(";\n");
		}
		String baseImport = importFor(base, spec.getCopierPackage());
		if (baseImport != null) {
			sb.append("import ").append(baseImport).append(";\n");
		}
		sb.append("\n");

		sb.append("/**\n");
		sb.append(" * Upgrades ").append(spec.getModelName()).append(" instances from v").append(source)
				.append(" to v").append(target).append(".\n");
		sb.append(" *\n");
		if (scenarios.size() == 1) {
			sb.append(" * <p>Scenario: ").append(primary.name().toLowerCase().replace('_', '-'))
					.append(" — pre-stubs ").append(primary.hook());
			if (primary.corpusExemplar() != null) {
				sb.append("; see the corpus ").append(primary.corpusExemplar()).append(" copier");
			}
			sb.append(".\n");
		} else {
			sb.append(" * <p>Scenarios (delta-shaped): ").append(scenarioNames(scenarios))
					.append(" — pre-stubs ").append(hookNames(scenarios)).append(".\n");
		}
		if (spec.isTypeSafe()) {
			sb.append(" * Type-safe: the ").append(bothOrSide(spec.isGeneratedSource(), spec.isGeneratedTarget()))
					.append(" model is generated, so the object parameters are cast to the concrete\n");
			sb.append(" * classes for typed accessors instead of reflective eGet/eSet.\n");
		}
		sb.append(" */\n");
		sb.append(unusedLocalsSuppression(spec));
		sb.append("public class ").append(copierClass).append(" extends ").append(simpleName(base)).append(" {\n\n");
		sb.append("\tprivate static final long serialVersionUID = 1L;\n\n");
		sb.append(renderConstructor(spec, copierClass));
		sb.append(renderScenarioHooks(spec, source, target, scenarios, rootClass, targetFqn));
		sb.append("}\n");
		return sb.toString();
	}

	/**
	 * Renders one hook per distinct method the scenarios imply (deduped — three attribute scenarios
	 * share {@code copyAttribute}), plus exactly one {@code finalize}: the substantive one if a
	 * finalize-scenario is present, else the required no-op.
	 */
	private static String renderScenarioHooks(MigratorSpec spec, Version source, Version target,
			java.util.Set<MigrationScenario> scenarios, String rootClass, String targetFqn) {
		java.util.LinkedHashMap<String, MigrationScenario> byHook =
				new java.util.LinkedHashMap<String, MigrationScenario>();
		for (MigrationScenario s : scenarios) {
			String method = hookMethodName(s);
			if (!byHook.containsKey(method)) {
				byHook.put(method, s);
			}
		}
		StringBuilder sb = new StringBuilder();
		for (java.util.Map.Entry<String, MigrationScenario> entry : byHook.entrySet()) {
			if (!entry.getKey().equals("finalize")) {
				sb.append(renderHook(spec, source, target, entry.getValue(), rootClass, targetFqn));
			}
		}
		if (byHook.containsKey("finalize")) {
			sb.append(renderHook(spec, source, target, byHook.get("finalize"), rootClass, targetFqn));
		} else {
			sb.append(requiredNoOpFinalize());
		}
		return sb.toString();
	}

	private static String scenarioNames(java.util.Set<MigrationScenario> scenarios) {
		StringBuilder sb = new StringBuilder();
		for (MigrationScenario s : scenarios) {
			if (sb.length() > 0) {
				sb.append(", ");
			}
			sb.append(s.name().toLowerCase().replace('_', '-'));
		}
		return sb.toString();
	}

	private static String hookNames(java.util.Set<MigrationScenario> scenarios) {
		java.util.LinkedHashSet<String> hooks = new java.util.LinkedHashSet<String>();
		for (MigrationScenario s : scenarios) {
			hooks.add(hookMethodName(s));
		}
		return String.join(", ", hooks);
	}

	/** The single copier method a scenario pre-stubs. */
	static String hookMethodName(MigrationScenario scenario) {
		switch (scenario) {
			case ATTRIBUTE_TRANSFORM:
			case ENUM_LITERAL_REMAP:
			case MULTIPLICITY_CHANGE:
				return "copyAttribute";
			case CONTAINMENT_RESTRUCTURE:
			case SPLIT_ONE_TO_MANY:
				return "copyContainment";
			case CROSS_MODEL_REFERENCE_REWRITE:
				return "copyReference";
			case TYPE_RELOCATION:
				return "getTargetEPackage";
			default: // POST_COPY_FIXUP / SUPERCLASS_EXTRACTION / FEATURE_MOVE / FEATURE_DELETION
				return "finalize";
		}
	}

	/** The EMF ecore types (beyond {@code EObject}) the scenario's hook signature references. */
	private static List<String> ecoreTypesFor(MigrationScenario scenario) {
		List<String> types = new ArrayList<String>();
		switch (scenario) {
			case ATTRIBUTE_TRANSFORM:
			case ENUM_LITERAL_REMAP:
			case MULTIPLICITY_CHANGE:
				types.add("EAttribute");
				break;
			case CONTAINMENT_RESTRUCTURE:
			case SPLIT_ONE_TO_MANY:
			case CROSS_MODEL_REFERENCE_REWRITE:
				types.add("EReference");
				break;
			case TYPE_RELOCATION:
				types.add("EClass");
				types.add("EPackage");
				break;
			default: // finalize scenarios need only EObject
				break;
		}
		return types;
	}

	/**
	 * The pre-stubbed hook(s) for the scenario. {@code VersionCopier.finalize} is abstract,
	 * so every concrete copier must implement it: {@code POST_COPY_FIXUP} makes it the
	 * substantive stub, the others add it as a required no-op alongside their real hook.
	 */
	private static String renderHook(MigratorSpec spec, Version source, Version target, MigrationScenario scenario,
			String rootClass, String targetFqn) {
		String delta = "v" + source + " -> v" + target;
		StringBuilder sb = new StringBuilder();
		switch (scenario) {
			case ATTRIBUTE_TRANSFORM:
				sb.append("\t@Override\n");
				sb.append("\tprotected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject,"
						+ " EObject targetEObject) {\n");
				sb.append(typedCasts(spec, rootClass, targetFqn, "sourceEObject", "targetEObject"));
				sb.append("\t\t// TODO transform the changed attribute for the ").append(delta).append(" delta.\n");
				sb.append("\t\t// if (sourceEAttribute.getName().equals(\"...\")) { /* eSet the new value */ }\n");
				sb.append("\t\t// else copy it unchanged:\n");
				sb.append("\t\tsuper.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);\n");
				sb.append("\t}\n\n");
				break;
			case CONTAINMENT_RESTRUCTURE:
				sb.append("\t@Override\n");
				sb.append("\tprotected void copyContainment(EReference reference, EObject object,"
						+ " EObject copyEObject) {\n");
				sb.append("\t\t// TODO restructure the changed containment for the ").append(delta).append(" delta.\n");
				sb.append("\t\tif (object.eClass().getName().equals(\"").append(rootClass)
						.append("\") && reference.getName().equals(\"...\")) {\n");
				sb.append(typedCasts(spec, rootClass, targetFqn, "object", "copyEObject", "\t\t\t"));
				sb.append("\t\t\t// route the source children into the new containment(s), e.g.\n");
				sb.append("\t\t\t//   target.getNewList().add((TargetChild) copy(child));\n");
				sb.append("\t\t} else {\n");
				sb.append("\t\t\tsuper.copyContainment(reference, object, copyEObject);\n");
				sb.append("\t\t}\n");
				sb.append("\t}\n\n");
				break;
			case TYPE_RELOCATION:
				sb.append("\t@Override\n");
				sb.append("\tprotected EPackage getTargetEPackage(EClass sourceEClass) {\n");
				sb.append("\t\t// TODO redirect classes from the moved/nested source package to their new\n");
				sb.append("\t\t// target package for the ").append(delta).append(" delta (see corpus V2_1_5).\n");
				sb.append("\t\t// if (sourceEClass.getEPackage().getNsURI().equals(SOURCE_NS_URI)) {\n");
				sb.append("\t\t//     return findDescriptor(TARGET_NS_URI).getEPackage();\n");
				sb.append("\t\t// }\n");
				sb.append("\t\treturn super.getTargetEPackage(sourceEClass);\n");
				sb.append("\t}\n\n");
				break;
			case ENUM_LITERAL_REMAP:
				sb.append("\t@Override\n");
				sb.append("\tprotected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject,"
						+ " EObject targetEObject) {\n");
				sb.append(typedCasts(spec, rootClass, targetFqn, "sourceEObject", "targetEObject"));
				sb.append("\t\t// TODO remap the renamed/removed enum literal(s) for the ").append(delta)
						.append(" delta.\n");
				sb.append("\t\t// The base copier translates a literal via convertToString/createFromString, which\n");
				sb.append("\t\t// fails when a literal was renamed — intercept and translate the value here, e.g.:\n");
				sb.append("\t\t// if (sourceEAttribute.getName().equals(\"...\") && sourceEObject.eIsSet(sourceEAttribute)) {\n");
				sb.append("\t\t//     // map the old literal to the new one, then eSet(getTarget(sourceEAttribute), ...);\n");
				sb.append("\t\t//     return;\n");
				sb.append("\t\t// }\n");
				sb.append("\t\tsuper.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);\n");
				sb.append("\t}\n\n");
				break;
			case MULTIPLICITY_CHANGE:
				sb.append("\t@Override\n");
				sb.append("\tprotected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject,"
						+ " EObject targetEObject) {\n");
				sb.append(typedCasts(spec, rootClass, targetFqn, "sourceEObject", "targetEObject"));
				sb.append("\t\t// TODO adjust the changed multiplicity for the ").append(delta).append(" delta.\n");
				sb.append("\t\t// single -> many: wrap the scalar into the target's list; many -> single: pick one, e.g.:\n");
				sb.append("\t\t// if (sourceEAttribute.getName().equals(\"...\") && sourceEObject.eIsSet(sourceEAttribute)) {\n");
				sb.append("\t\t//     Object value = sourceEObject.eGet(sourceEAttribute);\n");
				sb.append("\t\t//     // ((java.util.List<Object>) targetEObject.eGet(getTarget(sourceEAttribute))).add(value);\n");
				sb.append("\t\t//     return;\n");
				sb.append("\t\t// }\n");
				sb.append("\t\tsuper.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);\n");
				sb.append("\t}\n\n");
				break;
			case SUPERCLASS_EXTRACTION:
				sb.append("\tpublic void finalize(EObject sourceEObject, EObject copiedEObject) {\n");
				sb.append(typedCasts(spec, rootClass, targetFqn, "sourceEObject", "copiedEObject"));
				sb.append("\t\t// Superclass extraction: name-matching already copied the pulled-up features (they\n");
				sb.append("\t\t// resolve as inherited members on the target class). Use this hook only for a\n");
				sb.append("\t\t// post-extraction fixup the copy can't do — e.g. set a discriminator the new supertype\n");
				sb.append("\t\t// introduced — for the ").append(delta).append(" delta.\n");
				sb.append("\t}\n");
				break;
			case FEATURE_MOVE:
				sb.append("\tpublic void finalize(EObject sourceEObject, EObject copiedEObject) {\n");
				sb.append(typedCasts(spec, rootClass, targetFqn, "sourceEObject", "copiedEObject"));
				sb.append("\t\t// Feature move (pull-up / push-down): when the name is preserved, name-matching\n");
				sb.append("\t\t// resolves the relocated feature automatically (declare a rename if it was also\n");
				sb.append("\t\t// renamed). Use this hook only to redistribute a value across the new owners for\n");
				sb.append("\t\t// the ").append(delta).append(" delta.\n");
				sb.append("\t}\n");
				break;
			case FEATURE_DELETION:
				sb.append("\tpublic void finalize(EObject sourceEObject, EObject copiedEObject) {\n");
				sb.append(typedCasts(spec, rootClass, targetFqn, "sourceEObject", "copiedEObject"));
				sb.append("\t\t// Feature/class deletion: name-matching ALREADY drops a feature with no target match,\n");
				sb.append("\t\t// SILENTLY — so this is where you make the loss intentional for the ").append(delta)
						.append(" delta:\n");
				sb.append("\t\t// salvage the value onto another feature before it is dropped, or assert it is empty, e.g.:\n");
				sb.append("\t\t// Object dropped = sourceEObject.eGet(sourceEObject.eClass().getEStructuralFeature(\"...\"));\n");
				sb.append("\t\t// if (dropped != null) { /* relocate it, or throw to refuse a lossy migration */ }\n");
				sb.append("\t}\n");
				break;
			case SPLIT_ONE_TO_MANY:
				sb.append("\t@Override\n");
				sb.append("\tprotected void copyContainment(EReference reference, EObject object,"
						+ " EObject copyEObject) {\n");
				sb.append("\t\t// Split one source object into several target objects for the ").append(delta)
						.append(" delta.\n");
				sb.append("\t\tif (object.eClass().getName().equals(\"").append(rootClass)
						.append("\") && reference.getName().equals(\"...\")) {\n");
				sb.append(typedCasts(spec, rootClass, targetFqn, "object", "copyEObject", "\t\t\t"));
				sb.append("\t\t\t// for each source child, create the extra target object(s) it splits into and add\n");
				sb.append("\t\t\t// them to the new containment(s), e.g.:\n");
				sb.append("\t\t\t//   for (EObject child : (java.util.List<EObject>) object.eGet(reference)) {\n");
				sb.append("\t\t\t//       target.getLineItems().add((LineItem) copy(child));  // one -> many\n");
				sb.append("\t\t\t//   }\n");
				sb.append("\t\t} else {\n");
				sb.append("\t\t\tsuper.copyContainment(reference, object, copyEObject);\n");
				sb.append("\t\t}\n");
				sb.append("\t}\n\n");
				break;
			case CROSS_MODEL_REFERENCE_REWRITE:
				sb.append("\t@Override\n");
				sb.append("\tprotected void copyReference(EReference reference, EObject object,"
						+ " EObject copyEObject) {\n");
				sb.append("\t\t// Rewrite a non-containment reference across models for the ").append(delta)
						.append(" delta.\n");
				sb.append("\t\t// The base copier re-links a reference by identity within the copy; redirect it at the\n");
				sb.append("\t\t// new owner here when the referenced type moved to another package/resource, e.g.:\n");
				sb.append("\t\t// if (reference.getName().equals(\"...\")) {\n");
				sb.append("\t\t//     EObject oldTarget = (EObject) object.eGet(reference);\n");
				sb.append("\t\t//     // resolve the corresponding target in the new model, then\n");
				sb.append("\t\t//     // copyEObject.eSet(getTarget(reference), rewritten);\n");
				sb.append("\t\t//     return;\n");
				sb.append("\t\t// }\n");
				sb.append("\t\tsuper.copyReference(reference, object, copyEObject);\n");
				sb.append("\t}\n\n");
				break;
			default: // POST_COPY_FIXUP
				sb.append("\tpublic void finalize(EObject sourceEObject, EObject copiedEObject) {\n");
				sb.append(typedCasts(spec, rootClass, targetFqn, "sourceEObject", "copiedEObject"));
				sb.append("\t\t// TODO post-copy fixups for the ").append(delta)
						.append(" delta (populate a new reference, assign ids, de-dup).\n");
				sb.append("\t}\n");
				break;
		}
		return sb.toString();
	}

	/**
	 * {@code finalize} is abstract in {@code VersionCopier}, so a scenario whose real hook
	 * is something else still has to implement it. A no-op is correct — the step's work is
	 * done in its own hook.
	 */
	private static String requiredNoOpFinalize() {
		return "\tpublic void finalize(EObject sourceEObject, EObject copiedEObject) {\n"
				+ "\t\t// Required override; this step's work is done in the hook above.\n"
				+ "\t}\n";
	}

	// --- reconcile (merge into an existing copier) helpers ---

	/**
	 * Replaces the machine-managed rename block (between {@link #RENAMES_BEGIN}/{@link #RENAMES_END})
	 * with the spec's current renames, or inserts a fresh block after {@code super(targetEModel);} if
	 * none exists yet. Only this block is touched — hand-written constructor code is untouched.
	 */
	private static String refreshRenamesBlock(String content, MigratorSpec spec) {
		String newBlock = renderRenamesBlock(spec); // "" when no renames
		int begin = content.indexOf(RENAMES_BEGIN);
		if (begin >= 0) {
			int end = content.indexOf(RENAMES_END, begin);
			if (end >= 0) {
				end += RENAMES_END.length();
				return content.substring(0, begin) + newBlock + content.substring(end);
			}
		}
		if (newBlock.isEmpty()) {
			return content;
		}
		String anchor = "\t\tsuper(targetEModel);\n";
		int at = content.indexOf(anchor);
		if (at < 0) {
			return content; // unrecognised constructor — leave it alone
		}
		int insert = at + anchor.length();
		return content.substring(0, insert) + newBlock + content.substring(insert);
	}

	/**
	 * Appends the scenario's hook method to an existing copier (before the class's closing brace),
	 * inserting any EMF imports the signature needs. Never modifies existing methods.
	 */
	private static String appendHook(String content, MigratorSpec spec, Version source, Version target,
			MigrationScenario scenario) {
		String rootClass = spec.getGeneratedClassName();
		String targetFqn = spec.getTargetGeneratedPackage() + "." + rootClass;
		for (String type : ecoreTypesFor(scenario)) {
			content = ensureImport(content, "org.eclipse.emf.ecore." + type);
		}
		String hook = renderHook(spec, source, target, scenario, rootClass, targetFqn);
		int lastBrace = content.lastIndexOf('}');
		if (lastBrace < 0) {
			return content;
		}
		return content.substring(0, lastBrace) + "\n" + hook + content.substring(lastBrace);
	}

	/** Ensures {@code import <fqName>;} is present, inserting it after the last existing import. */
	private static String ensureImport(String content, String fqName) {
		String statement = "import " + fqName + ";";
		if (content.contains(statement)) {
			return content;
		}
		int last = content.lastIndexOf("\nimport ");
		if (last < 0) {
			return content;
		}
		int eol = content.indexOf('\n', last + 1);
		if (eol < 0) {
			return content;
		}
		return content.substring(0, eol + 1) + statement + "\n" + content.substring(eol + 1);
	}

	/**
	 * A class-level {@code @SuppressWarnings("unused")} for a type-safe copier stub. Such a stub declares
	 * typed {@code source}/{@code target} casts as a convenience for the developer to fill the hook in with,
	 * so they are deliberately unused until then — the suppression keeps a freshly generated, unedited copier
	 * warning-clean. Empty for a reflective (non-generated) copier, which declares no such locals.
	 */
	private static String unusedLocalsSuppression(MigratorSpec spec) {
		return (spec.isGeneratedSource() || spec.isGeneratedTarget()) ? "@SuppressWarnings(\"unused\")\n" : "";
	}

	/** Typed cast declarations ({@code source}/{@code target}) for whichever side is generated. */
	private static String typedCasts(MigratorSpec spec, String rootClass, String targetFqn, String sourceParam,
			String targetParam) {
		return typedCasts(spec, rootClass, targetFqn, sourceParam, targetParam, "\t\t");
	}

	private static String typedCasts(MigratorSpec spec, String rootClass, String targetFqn, String sourceParam,
			String targetParam, String indent) {
		StringBuilder sb = new StringBuilder();
		if (spec.isGeneratedSource()) {
			sb.append(indent).append(rootClass).append(" source = (").append(rootClass).append(") ")
					.append(sourceParam).append(";\n");
		}
		if (spec.isGeneratedTarget()) {
			sb.append(indent).append(targetFqn).append(" target = (").append(targetFqn).append(") ")
					.append(targetParam).append(";\n");
		}
		return sb.toString();
	}

	private static String renderReflectiveCopier(MigratorSpec spec, Version source, Version target,
			String copierClass) {
		String base = spec.getCopierBaseClass();
		StringBuilder sb = new StringBuilder();
		sb.append("package ").append(spec.getCopierPackage()).append(";\n\n");
		sb.append("import org.eclipse.emf.ecore.EObject;\n\n");
		sb.append("import com.humanfactor.emf.emodel.EModel;\n");
		String baseImport = importFor(base, spec.getCopierPackage());
		if (baseImport != null) {
			sb.append("import ").append(baseImport).append(";\n");
		}
		sb.append("\n");
		sb.append("/**\n");
		sb.append(" * Upgrades ").append(spec.getModelName()).append(" instances from v").append(source)
				.append(" to v").append(target).append(".\n");
		sb.append(" *\n");
		sb.append(" * <p>TODO describe the schema delta and implement the migration. The base copier\n");
		sb.append(" * copies features by matching name; override only what the delta requires:\n");
		sb.append(" * copyAttribute (transform an attribute), copyContainment (restructure a\n");
		sb.append(" * containment), finalize (post-copy fixups), getTargetEPackage (redirect a moved\n");
		sb.append(" * target package).\n");
		sb.append(" */\n");
		sb.append("public class ").append(copierClass).append(" extends ").append(simpleName(base)).append(" {\n\n");
		sb.append("\tprivate static final long serialVersionUID = 1L;\n\n");
		sb.append(renderConstructor(spec, copierClass));
		sb.append("\tpublic void finalize(EObject sourceEObject, EObject copiedEObject) {\n");
		sb.append("\t\t// TODO post-copy fixups for the v").append(source).append(" -> v").append(target)
				.append(" delta.\n");
		sb.append("\t}\n\n");
		sb.append("\t// TODO override copyAttribute / copyContainment / getTargetEPackage as the delta requires.\n");
		sb.append("}\n");
		return sb.toString();
	}

	/**
	 * Renders a type-safe copier: because the source and/or target model is generated,
	 * {@code finalize} casts to the concrete generated classes so the developer edits the
	 * migration with typed getters/setters instead of reflective {@code eGet}/{@code eSet}.
	 * Follows the corpus idiom — import the source root class, reference the target by
	 * fully-qualified name (their simple names usually collide).
	 */
	private static String renderTypeSafeCopier(MigratorSpec spec, Version source, Version target, String copierClass) {
		String base = spec.getCopierBaseClass();
		String rootClass = spec.getGeneratedClassName();
		String targetFqn = spec.getTargetGeneratedPackage() + "." + rootClass;
		StringBuilder sb = new StringBuilder();
		sb.append("package ").append(spec.getCopierPackage()).append(";\n\n");
		sb.append("import org.eclipse.emf.ecore.EObject;\n\n");
		sb.append("import com.humanfactor.emf.emodel.EModel;\n");
		if (spec.isGeneratedSource()) {
			sb.append("import ").append(spec.getSourceGeneratedPackage()).append('.').append(rootClass).append(";\n");
		}
		String baseImport = importFor(base, spec.getCopierPackage());
		if (baseImport != null) {
			sb.append("import ").append(baseImport).append(";\n");
		}
		sb.append("\n");
		sb.append("/**\n");
		sb.append(" * Upgrades ").append(spec.getModelName()).append(" instances from v").append(source)
				.append(" to v").append(target).append(".\n");
		sb.append(" *\n");
		sb.append(" * <p>Type-safe copier: the ")
				.append(bothOrSide(spec.isGeneratedSource(), spec.isGeneratedTarget()))
				.append(" model is generated, so ")
				.append("the migration casts to the concrete classes and uses typed accessors instead of\n");
		sb.append(" * reflective eGet/eSet. The base copier still copies matching features by name;\n");
		sb.append(" * override only the delta: copyAttribute / copyContainment / finalize /\n");
		sb.append(" * getTargetEPackage (redirect a moved or nested target package — see the corpus\n");
		sb.append(" * V2_1_0 / V2_1_5 copiers).\n");
		sb.append(" */\n");
		sb.append(unusedLocalsSuppression(spec));
		sb.append("public class ").append(copierClass).append(" extends ").append(simpleName(base)).append(" {\n\n");
		sb.append("\tprivate static final long serialVersionUID = 1L;\n\n");
		sb.append(renderConstructor(spec, copierClass));
		sb.append("\tpublic void finalize(EObject sourceEObject, EObject copiedEObject) {\n");
		if (spec.isGeneratedSource()) {
			sb.append("\t\t").append(rootClass).append(" source = (").append(rootClass)
					.append(") sourceEObject;\n");
		}
		if (spec.isGeneratedTarget()) {
			sb.append("\t\t").append(targetFqn).append(" target = (").append(targetFqn)
					.append(") copiedEObject;\n");
		}
		sb.append("\t\t// TODO post-copy fixups for the v").append(source).append(" -> v").append(target)
				.append(" delta, using the typed accessors above.\n");
		sb.append("\t}\n\n");
		sb.append("\t// TODO override copyContainment(EReference, EObject, EObject) — cast object/copyEObject\n");
		sb.append("\t//      to the generated classes to restructure a containment — or copyAttribute /\n");
		sb.append("\t//      getTargetEPackage as the delta requires.\n");
		sb.append("}\n");
		return sb.toString();
	}

	private static String bothOrSide(boolean generatedSource, boolean generatedTarget) {
		if (generatedSource && generatedTarget) {
			return "source and target";
		}
		return generatedSource ? "source" : "target";
	}

	private static String renderMigrator(MigratorSpec spec, Version source, Version target, String copierClass,
			String migratorClass) {
		String base = spec.getMigratorBaseClass();
		StringBuilder sb = new StringBuilder();
		sb.append("package ").append(spec.getMigratorPackage()).append(";\n\n");
		String locality = spec.getLocality();
		sb.append("import com.humanfactor.emf.emodel.EModel;\n");
		if (locality != null) {
			sb.append("import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;\n");
			sb.append("import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;\n");
		}
		sb.append("import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;\n");
		String baseImport = importFor(base, spec.getMigratorPackage());
		if (baseImport != null) {
			sb.append("import ").append(baseImport).append(";\n");
		}
		if (!spec.getCopierPackage().equals(spec.getMigratorPackage())) {
			sb.append("import ").append(spec.getCopierPackage()).append('.').append(copierClass).append(";\n");
		}
		sb.append("\n");
		sb.append("/**\n");
		sb.append(" * Migrator for the ").append(spec.getModelName()).append(" v").append(source).append(" -> v")
				.append(target).append(" step. Registered by source nsURI; produces a ").append(copierClass)
				.append(".\n");
		sb.append(renderLocalityDoc(spec, locality));
		sb.append(" */\n");
		if (locality != null) {
			sb.append("@MigrationLocality(Locality.").append(locality).append(")\n");
		}
		sb.append("public class ").append(migratorClass).append(" extends ").append(simpleName(base)).append(" {\n\n");
		sb.append("\tpublic ").append(migratorClass).append("() {\n");
		sb.append("\t\tsuper(\"").append(spec.nsUriFor(source.toString())).append("\", \"")
				.append(spec.nsUriFor(target.toString())).append("\");\n");
		sb.append("\t}\n\n");
		sb.append("\t@Override\n");
		sb.append("\tpublic VersionCopier createCopier(EModel targetEModel) {\n");
		sb.append("\t\treturn new ").append(copierClass).append("(targetEModel);\n");
		sb.append("\t}\n");
		sb.append("}\n");
		return sb.toString();
	}

	/**
	 * The migrator Javadoc's paragraph on its locality: why it is what it is, or, when the scaffold cannot tell,
	 * what to declare.
	 */
	private static String renderLocalityDoc(MigratorSpec spec, String locality) {
		StringBuilder sb = new StringBuilder();
		sb.append(" *\n");
		if (locality == null) {
			sb.append(" * <p>No {@code @MigrationLocality} yet: the copier is pre-stubbed for ")
					.append(scenarioNames(spec.getScenarios())).append(", which may reach beyond\n");
			sb.append(" * one partition of a partitioned model, so out-of-core migration refuses this step until it\n");
			sb.append(" * declares one: {@code @MigrationLocality(Locality.L0)} if it reads and writes only the part of\n");
			sb.append(" * the model it is given, {@code L1} if it also reads other partitions (through\n");
			sb.append(" * {@code neighbour}). The full-DOM upgrade does not need it.\n");
		} else if (spec.isLocalityDeclared()) {
			sb.append(" * <p>Locality ").append(locality)
					.append(" for out-of-core migration, as declared when the step was scaffolded.\n");
		} else {
			sb.append(" * <p>Locality L0 for out-of-core migration: the copier as generated reads and writes only the\n");
			sb.append(" * objects it copies, so the step can migrate a partitioned model one partition at a time. If\n");
			sb.append(" * you add code that reads objects in other partitions, declare L1; if it moves objects\n");
			sb.append(" * between partitions or works on the whole model, L2 or L3.\n");
		}
		return sb.toString();
	}

	// --- file + naming helpers ---

	private static List<Path> write(Path sourceRoot, String pkg, String className, String content, boolean overwrite)
			throws IOException {
		Path dir = sourceRoot.resolve(pkg.replace('.', '/'));
		Path file = dir.resolve(className + ".java");
		List<Path> written = new ArrayList<Path>();
		if (Files.exists(file) && !overwrite) {
			return written; // create-if-absent: never clobber hand edits
		}
		Files.createDirectories(dir);
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		written.add(file.toAbsolutePath());
		return written;
	}

	/** Simple class name of a possibly fully-qualified name. */
	static String simpleName(String className) {
		int dot = className.lastIndexOf('.');
		return dot < 0 ? className : className.substring(dot + 1);
	}

	/**
	 * The import statement needed to reference {@code className} from
	 * {@code currentPackage}: null if it is a simple name (same package) or in
	 * {@code java.lang}, otherwise the fully-qualified name.
	 */
	static String importFor(String className, String currentPackage) {
		int dot = className.lastIndexOf('.');
		if (dot < 0) {
			return null; // simple name — assumed to live in the current package
		}
		String pkg = className.substring(0, dot);
		if (pkg.equals(currentPackage) || pkg.equals("java.lang")) {
			return null;
		}
		return className;
	}

}
