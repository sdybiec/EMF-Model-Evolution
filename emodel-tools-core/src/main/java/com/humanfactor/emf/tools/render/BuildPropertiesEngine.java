package com.humanfactor.emf.tools.render;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Keeps a PDE plug-in's {@code build.properties} {@code bin.includes} in step with what Cambium adds to
 * the bundle — the model folder (so the {@code .ecore}s ship and the runtime scan can find them), the
 * {@code plugin.xml}, and any committed {@code .evolution}. Without this, a freshly evolved version is on
 * disk but absent from the built bundle, so the model silently fails to resolve at runtime.
 *
 * <p>No-op for a Maven project: it has no {@code build.properties} (m2e ships {@code src/main/resources}
 * automatically), so {@link #ensureBinIncludes} does nothing when the file is absent — it never creates
 * one. Edits are model-driven: this is a thin file-I/O adapter over {@link BuildPropertiesRenderer}, which
 * unions the managed entries in (a trailing {@code /} is normalised away when comparing), preserves the rest
 * of the file, and re-renders only the {@code bin.includes} value. JDK-only, no EMF/PDE dependency.
 */
public final class BuildPropertiesEngine {

	private BuildPropertiesEngine() {
	}

	/** What {@link #ensureBinIncludes} did — for reporting. */
	public static final class Result {
		private final boolean present;
		private final List<String> added;

		Result(boolean present, List<String> added) {
			this.present = present;
			this.added = added;
		}

		/** True when a {@code build.properties} existed (i.e. a PDE project). */
		public boolean isPresent() {
			return present;
		}

		/** The entries newly added to {@code bin.includes} (empty when already complete or absent). */
		public List<String> getAdded() {
			return added;
		}

		public boolean isChanged() {
			return !added.isEmpty();
		}
	}

	/**
	 * Ensures each of {@code entries} appears in the {@code bin.includes} of {@code buildProperties},
	 * adding only the missing ones (idempotent; a trailing {@code /} is ignored when comparing). Returns
	 * {@code present=false} without writing when {@code buildProperties} does not exist.
	 */
	/**
	 * Adds a {@code jre.compilation.profile = <profile>} entry when absent, so a bundle with Java compliance
	 * preferences and a {@code Bundle-RequiredExecutionEnvironment} does not draw PDE's "no
	 * jre.compilation.profile build entry" warning. No-op when the file is absent, the profile is blank, or
	 * such an entry is already present. Returns {@code true} when it added the entry.
	 */
	public static boolean ensureJreCompilationProfile(Path buildProperties, String profile) throws IOException {
		if (buildProperties == null || !Files.isRegularFile(buildProperties) || profile == null
				|| profile.trim().isEmpty()) {
			return false;
		}
		String content = new String(Files.readAllBytes(buildProperties), StandardCharsets.UTF_8);
		BuildPropertiesRenderer.Reconciliation r = BuildPropertiesRenderer.reconcile(content,
				BuildPropertiesModel.ofJreProfile(profile));
		if (!r.jreProfileAdded()) {
			return false;
		}
		Files.write(buildProperties, r.content().getBytes(StandardCharsets.UTF_8));
		return true;
	}

	public static Result ensureBinIncludes(Path buildProperties, List<String> entries) throws IOException {
		if (buildProperties == null || !Files.isRegularFile(buildProperties)) {
			return new Result(false, new ArrayList<String>());
		}
		String content = new String(Files.readAllBytes(buildProperties), StandardCharsets.UTF_8);
		BuildPropertiesRenderer.Reconciliation r = BuildPropertiesRenderer.reconcile(content,
				BuildPropertiesModel.ofBinIncludes(entries));
		if (r.isChanged()) {
			Files.write(buildProperties, r.content().getBytes(StandardCharsets.UTF_8));
		}
		return new Result(true, r.addedBinIncludes());
	}
}
