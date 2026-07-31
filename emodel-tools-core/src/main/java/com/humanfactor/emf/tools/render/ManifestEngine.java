package com.humanfactor.emf.tools.render;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Keeps a PDE plug-in's {@code META-INF/MANIFEST.MF} managed headers ({@code Require-Bundle}, {@code
 * Export-Package}, {@code Bundle-RequiredExecutionEnvironment}) in step with what the generated code needs.
 * Cambium's generated copier and evolution builder import framework packages, resolved through {@code
 * Require-Bundle} in a PDE bundle; a split fills a module with generated code whose types a dependent bundle
 * must see via {@code Export-Package}; a plug-in requiring a JavaSE-17 framework bundle needs a matching EE.
 *
 * <p>No-op when there is no {@code MANIFEST.MF} (a Maven project declares dependencies in its pom). This is a
 * thin file-I/O adapter over {@link ManifestRenderer}, which folds the managed headers in additively (matched
 * by symbolic name / package name, ignoring any version range or directive) and preserves the rest of the
 * file. JDK-only, no OSGi/PDE dependency.
 */
public final class ManifestEngine {

	private ManifestEngine() {
	}

	/** What {@link #ensureRequireBundle} did — for reporting. */
	public static final class Result {
		private final boolean present;
		private final List<String> added;

		Result(boolean present, List<String> added) {
			this.present = present;
			this.added = added;
		}

		/** True when a {@code MANIFEST.MF} existed (i.e. a PDE project). */
		public boolean isPresent() {
			return present;
		}

		/** The bundle symbolic names / packages newly added to the header. */
		public List<String> getAdded() {
			return added;
		}

		public boolean isChanged() {
			return !added.isEmpty();
		}
	}

	/**
	 * The value of a manifest {@code header} (continuation lines unfolded, value trimmed), or {@code null}
	 * when the manifest or header is absent. JDK-only; no {@code java.util.jar.Manifest} (which would reflow
	 * the whole file).
	 */
	public static String header(Path manifest, String name) throws IOException {
		if (manifest == null || !Files.isRegularFile(manifest) || name == null || name.isEmpty()) {
			return null;
		}
		return ManifestRenderer.header(read(manifest), name);
	}

	/**
	 * Raises a bundle's {@code Bundle-RequiredExecutionEnvironment} to at least {@code minimumEe} (e.g. {@code
	 * JavaSE-17}), so a plug-in that requires a JavaSE-17 framework bundle does not draw PDE's "execution
	 * environment is lower than one of the plug-in's dependencies". Adds the header when absent, compares by
	 * feature version, and takes the highest of a comma-separated alternatives list; a no-op when the current EE
	 * already meets the floor, the manifest is absent, or {@code minimumEe} is blank. Returns {@code true} if it wrote.
	 */
	public static boolean ensureMinimumExecutionEnvironment(Path manifest, String minimumEe) throws IOException {
		if (manifest == null || !Files.isRegularFile(manifest) || minimumEe == null || minimumEe.trim().isEmpty()) {
			return false;
		}
		ManifestRenderer.Reconciliation r = ManifestRenderer.reconcile(read(manifest),
				ManifestModel.ofMinimumExecutionEnvironment(minimumEe));
		if (!r.executionEnvironmentRaised()) {
			return false;
		}
		Files.write(manifest, r.content().getBytes(StandardCharsets.UTF_8));
		return true;
	}

	/**
	 * Ensures each of {@code bundleSymbolicNames} appears in the {@code Require-Bundle} of {@code manifest},
	 * adding only the missing ones (idempotent — an existing entry with a version range or directives still
	 * counts). Returns {@code present=false} without writing when {@code manifest} does not exist.
	 */
	public static Result ensureRequireBundle(Path manifest, List<String> bundleSymbolicNames) throws IOException {
		if (manifest == null || !Files.isRegularFile(manifest)) {
			return new Result(false, new ArrayList<String>());
		}
		ManifestRenderer.Reconciliation r = ManifestRenderer.reconcile(read(manifest),
				ManifestModel.ofRequireBundle(bundleSymbolicNames));
		if (!r.addedRequireBundle().isEmpty()) {
			Files.write(manifest, r.content().getBytes(StandardCharsets.UTF_8));
		}
		return new Result(true, r.addedRequireBundle());
	}

	/**
	 * Ensures each of {@code packages} appears in the {@code Export-Package} of {@code manifest}, adding only
	 * the missing ones (idempotent — matched by package name, ignoring any version attributes/directives).
	 * Returns {@code present=false} without writing when {@code manifest} does not exist. Used after a split
	 * fills a module with generated code, so a dependent bundle sees the frozen types as API.
	 */
	public static Result ensureExportPackage(Path manifest, List<String> packages) throws IOException {
		if (manifest == null || !Files.isRegularFile(manifest)) {
			return new Result(false, new ArrayList<String>());
		}
		if (packages == null || packages.isEmpty()) {
			return new Result(true, new ArrayList<String>());
		}
		ManifestRenderer.Reconciliation r = ManifestRenderer.reconcile(read(manifest),
				ManifestModel.ofExportPackage(packages));
		if (!r.addedExportPackage().isEmpty()) {
			Files.write(manifest, r.content().getBytes(StandardCharsets.UTF_8));
		}
		return new Result(true, r.addedExportPackage());
	}

	/**
	 * Removes {@code packages} <em>and their sub-packages</em> from a manifest's {@code Export-Package} (matched
	 * by package name, ignoring any version attributes/directives), dropping the header entirely when it becomes
	 * empty and preserving every other exported package + the rest of the file. Returns the package names
	 * actually removed. No-op (empty list, no write) when the manifest or the header is absent.
	 */
	public static List<String> removeExportedPackages(Path manifest, List<String> packages) throws IOException {
		if (manifest == null || !Files.isRegularFile(manifest) || packages == null || packages.isEmpty()) {
			return new ArrayList<String>();
		}
		ManifestRenderer.Removal r = ManifestRenderer.removeExports(read(manifest), packages);
		if (r.isChanged()) {
			Files.write(manifest, r.content().getBytes(StandardCharsets.UTF_8));
		}
		return r.removed();
	}

	private static String read(Path manifest) throws IOException {
		return new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8);
	}
}
