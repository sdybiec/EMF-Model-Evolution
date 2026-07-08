package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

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

	private static void validate(MigratorSpec spec, Version source, Version target) throws ScaffoldException {
		requireIdentifierish("modelName", spec.getModelName());
		requirePackage("basePackage", spec.getBasePackage());
		if (target.compareTo(source) <= 0) {
			throw new ScaffoldException("targetVersion (" + target + ") must be greater than sourceVersion ("
					+ source + ")");
		}
		if (spec.isTypeSafe()) {
			requirePackage("generatedBasePackage", spec.getGeneratedBasePackage());
			requireIdentifierish("generatedClassName", spec.getGeneratedClassName());
			if (spec.isGeneratedSource()) {
				requirePackage("sourceGeneratedPackage", spec.getSourceGeneratedPackage());
			}
			if (spec.isGeneratedTarget()) {
				requirePackage("targetGeneratedPackage", spec.getTargetGeneratedPackage());
			}
		}
	}

	// --- templates ---

	private static String renderCopier(MigratorSpec spec, Version source, Version target, String copierClass) {
		return spec.isTypeSafe()
				? renderTypeSafeCopier(spec, source, target, copierClass)
				: renderReflectiveCopier(spec, source, target, copierClass);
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
		sb.append("\tpublic ").append(copierClass).append("(EModel targetEModel) {\n");
		sb.append("\t\tsuper(targetEModel);\n");
		sb.append("\t}\n\n");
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
		sb.append("public class ").append(copierClass).append(" extends ").append(simpleName(base)).append(" {\n\n");
		sb.append("\tprivate static final long serialVersionUID = 1L;\n\n");
		sb.append("\tpublic ").append(copierClass).append("(EModel targetEModel) {\n");
		sb.append("\t\tsuper(targetEModel);\n");
		sb.append("\t}\n\n");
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
		sb.append("import com.humanfactor.emf.emodel.EModel;\n");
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
		sb.append(" */\n");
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

	private static void requireIdentifierish(String field, String value) throws ScaffoldException {
		if (value == null || value.trim().isEmpty()) {
			throw new ScaffoldException(field + " is required");
		}
		if (!value.matches("[A-Za-z_][A-Za-z0-9_]*")) {
			throw new ScaffoldException(field + " '" + value + "' is not a valid identifier");
		}
	}

	private static void requirePackage(String field, String value) throws ScaffoldException {
		if (value == null || value.trim().isEmpty()) {
			throw new ScaffoldException(field + " is required");
		}
		if (!value.matches("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*")) {
			throw new ScaffoldException(field + " '" + value + "' is not a valid Java package name");
		}
	}
}
