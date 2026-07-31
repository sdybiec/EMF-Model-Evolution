package com.humanfactor.emf.tools.engine;

import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Textual readers for a scaffolded migrator's Java source, so the migrator package can be walked
 * without loading classes: the nsURIs it carries (its {@code super("src","tgt")} call) and the
 * copier file it produces (its {@code return new Copier(...)} plus the matching {@code import}).
 * Shared by {@link FreezeAndBumpEngine} (to find the previous terminal copier to re-point) and
 * {@link CopierTargetGuardEngine} (to audit copier targets).
 */
final class MigratorFileRefs {

	private static final Pattern SUPER_NSURIS =
			Pattern.compile("super\\(\\s*\"([^\"]*)\"\\s*,\\s*\"([^\"]*)\"\\s*\\)");
	private static final Pattern RETURN_NEW_COPIER =
			Pattern.compile("return\\s+new\\s+(\\w+)\\s*\\(");

	private MigratorFileRefs() {
	}

	/** The migrator's target nsURI — the 2nd arg of its {@code super("src","tgt")} — or {@code null}. */
	static String targetNsUri(String migratorSrc) {
		Matcher m = SUPER_NSURIS.matcher(migratorSrc);
		return m.find() ? m.group(2) : null;
	}

	/** The migrator's source nsURI — the 1st arg of its {@code super("src","tgt")} — or {@code null}. */
	static String sourceNsUri(String migratorSrc) {
		Matcher m = SUPER_NSURIS.matcher(migratorSrc);
		return m.find() ? m.group(1) : null;
	}

	/** Resolves the copier's source file from the migrator's {@code return new X(...)} and its import. */
	static Path copierFile(String migratorSrc, Path outputDirectory) {
		Matcher created = RETURN_NEW_COPIER.matcher(migratorSrc);
		if (!created.find()) {
			return null;
		}
		String simpleName = created.group(1);
		Matcher imported = Pattern
				.compile("import\\s+([\\w.]+\\." + Pattern.quote(simpleName) + ")\\s*;")
				.matcher(migratorSrc);
		if (!imported.find()) {
			return null;
		}
		return outputDirectory.resolve(imported.group(1).replace('.', '/') + ".java");
	}
}
