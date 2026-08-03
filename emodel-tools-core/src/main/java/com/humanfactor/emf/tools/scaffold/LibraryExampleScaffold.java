package com.humanfactor.emf.tools.scaffold;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

/**
 * Shared corpus projection for the two <b>Library</b> example projects — the dynamic/reflective and the
 * generated/type-safe flavours that evolve the <em>same</em> model and differ only in copier style.
 *
 * <p>Unlike {@link ExtLibraryExampleScaffold}, which embeds a tiny model as a string and <em>adopts</em> it
 * from scratch, the Library examples are projected from the already-proven, hand-authored corpus that lives in
 * {@code test.model/} (per-version {@code library.ecore}/{@code library.genmodel} + {@code gutenberg.library})
 * and {@code test/} (the type-safe copier/migrator series). This class copies the <b>schema</b> half of that
 * corpus into an example's {@code model/} tree and the chosen {@code gutenberg} instances into its
 * {@code instances/} folder, so both example flavours share one source of truth and cannot drift from it.
 * Phases&nbsp;2/3 layer the reflective wiring / generated Java + packaging on top of what this writes.
 *
 * <p>The corpus is deliberately <b>not uniform</b> — it discovers what is actually present rather than
 * assuming a fixed version list. For example {@code Library/2.3.0} ships only an instance (no
 * {@code .ecore}/{@code .genmodel}/generated package; the {@code 2.3.0} step is a data-only migrator over the
 * {@code 2.2.0} schema), and a separate {@code Person/1.1.0} schema sits alongside the Library lineage. So
 * {@link #projectSchema} walks the source tree and copies every schema file it finds, preserving the
 * {@code <host>/<segment>/<version>/} layout that freeze-and-bump and the Lineage view expect.
 */
public final class LibraryExampleScaffold {

	/** EPackage/genmodel model name of the corpus. */
	public static final String MODEL_NAME = "Library";
	/** nsURI host segment ({@code http://<host>/<segment>/<version>}). */
	public static final String HOST = "www.humanfactor.com";
	/** nsURI path segment under the host — equals the model name for this green-field corpus. */
	public static final String SEGMENT = "Library";
	/** Base file name of each version's schema ({@code library.ecore} / {@code library.genmodel}). */
	public static final String BASE_NAME = "library";
	/** Instance file extension ({@code gutenberg.library}). */
	public static final String FILE_EXTENSION = "library";
	/** Base Java package of the corpus's generated packages ({@code <base>.library050} … {@code .library240}). */
	public static final String BASE_PACKAGE = "com.humanfactor.emf.emodel.manager.test.model";

	/**
	 * The instance versions shipped as demo data: {@code 0.5.0} is the oldest, so upgrading it exercises the
	 * full chain to the tip; {@code 2.1.0} is a convenient mid-lineage batch input. The full 10-version
	 * corpus stays in {@code test.model/} for the acceptance test rather than being duplicated per example.
	 */
	public static final List<String> DEMO_INSTANCE_VERSIONS =
			Collections.unmodifiableList(Arrays.asList("0.5.0", "2.1.0"));

	private LibraryExampleScaffold() {
	}

	/**
	 * Copies every schema file under {@code corpusModelRoot} into {@code modelDir}, preserving the relative
	 * {@code <host>/<segment>/<version>/} layout: all {@code *.ecore}, and {@code *.genmodel} too when
	 * {@code includeGenmodel} is set (the dynamic example is {@code .ecore}-only and passes {@code false}; the
	 * generated example needs the genmodels and passes {@code true}). Returns the files written, and appends
	 * them to {@code written}.
	 *
	 * @param corpusModelRoot the corpus {@code model} directory (the one that contains {@code <host>/…})
	 * @param modelDir        the example's {@code model} directory to populate
	 */
	public static List<Path> projectSchema(Path corpusModelRoot, Path modelDir, boolean includeGenmodel,
			List<Path> written) throws IOException {
		List<Path> copied = new ArrayList<Path>();
		try (Stream<Path> walk = Files.walk(corpusModelRoot)) {
			List<Path> sources = walk.filter(Files::isRegularFile).filter(p -> isSchema(p, includeGenmodel))
					.sorted().collect(java.util.stream.Collectors.toList());
			for (Path source : sources) {
				Path target = modelDir.resolve(corpusModelRoot.relativize(source).toString());
				Files.createDirectories(target.getParent());
				Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
				copied.add(target);
			}
		}
		written.addAll(copied);
		return copied;
	}

	/**
	 * Copies the {@code gutenberg.library} golden for each requested Library version into {@code instancesDir}
	 * as {@code gutenberg-<version>.library}. Returns the files written, and appends them to {@code written}.
	 *
	 * @param corpusModelRoot the corpus {@code model} directory (the one that contains {@code <host>/…})
	 * @param instancesDir    the example's {@code instances} directory to populate
	 * @param versions        the Library versions whose instances to ship (e.g. {@link #DEMO_INSTANCE_VERSIONS})
	 */
	public static List<Path> copyDemoInstances(Path corpusModelRoot, Path instancesDir, List<String> versions,
			List<Path> written) throws IOException {
		List<Path> copied = new ArrayList<Path>();
		Files.createDirectories(instancesDir);
		for (String version : versions) {
			Path source = corpusModelRoot.resolve(HOST).resolve(SEGMENT).resolve(version)
					.resolve("gutenberg." + FILE_EXTENSION);
			if (!Files.isRegularFile(source)) {
				throw new IOException("no gutenberg instance for Library " + version + " at " + source);
			}
			Path target = instancesDir.resolve("gutenberg-" + version + "." + FILE_EXTENSION);
			Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
			copied.add(target);
		}
		written.addAll(copied);
		return copied;
	}

	/**
	 * Discovers the Library <b>schema</b> versions present in the corpus — the version directories under
	 * {@code <corpusModelRoot>/<host>/<segment>/} that actually carry a {@code library.ecore} — sorted by
	 * semantic version. Instance-only versions (e.g. {@code 2.3.0}) are excluded, since they contribute no
	 * schema. The generated example ships a package per discovered schema; the acceptance test walks the same
	 * set.
	 */
	public static List<String> discoverSchemaVersions(Path corpusModelRoot) throws IOException {
		Path lineage = corpusModelRoot.resolve(HOST).resolve(SEGMENT);
		if (!Files.isDirectory(lineage)) {
			return Collections.emptyList();
		}
		List<String> versions = new ArrayList<String>();
		try (Stream<Path> children = Files.list(lineage)) {
			for (Path dir : (Iterable<Path>) children::iterator) {
				if (Files.isDirectory(dir) && Files.isRegularFile(dir.resolve(BASE_NAME + ".ecore"))) {
					versions.add(dir.getFileName().toString());
				}
			}
		}
		versions.sort(LibraryExampleScaffold::compareVersions);
		return versions;
	}

	private static boolean isSchema(Path p, boolean includeGenmodel) {
		String name = p.getFileName().toString();
		return name.endsWith(".ecore") || (includeGenmodel && name.endsWith(".genmodel"));
	}

	/** Numeric-aware compare of dotted version strings (so {@code 2.1.5} sorts before {@code 2.2.0}). */
	static int compareVersions(String a, String b) {
		String[] pa = a.split("\\.");
		String[] pb = b.split("\\.");
		int n = Math.max(pa.length, pb.length);
		for (int i = 0; i < n; i++) {
			int va = i < pa.length ? parse(pa[i]) : 0;
			int vb = i < pb.length ? parse(pb[i]) : 0;
			if (va != vb) {
				return Integer.compare(va, vb);
			}
		}
		return a.compareTo(b);
	}

	private static int parse(String s) {
		try {
			return Integer.parseInt(s.trim());
		} catch (NumberFormatException e) {
			return 0;
		}
	}
}
