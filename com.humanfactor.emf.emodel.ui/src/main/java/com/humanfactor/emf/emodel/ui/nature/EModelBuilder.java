package com.humanfactor.emf.emodel.ui.nature;

import java.util.List;
import java.util.Map;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;

import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.engine.ProjectCheckEngine;
import com.humanfactor.emf.tools.engine.ProjectCheckEngine.Finding;
import com.humanfactor.emf.tools.engine.ProjectCheckEngine.Severity;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.preferences.CambiumPreferences;

/**
 * The EModel incremental builder. It runs the {@code emodel-tools-core} checks
 * ({@link ProjectCheckEngine} — lineage integrity, per-step migrator/coverage/stub, and the
 * brown-field baseline hint, all severity-configurable) and reports the findings as EModel Problem
 * markers. The check itself is UI-agnostic and unit-tested; this class only translates findings to
 * markers on the right resource. A full re-check runs on every build (the model is small); P4 adds
 * the marker quick-fixes.
 */
public class EModelBuilder extends IncrementalProjectBuilder {

	/** The registered builder id: the {@code com.humanfactor.emf.emodel.ui} bundle's {@code builder}
	 *  extension. MUST include the {@code .ui} segment to match the registry (and the nature's
	 *  {@code <builder id="…"/>} association in plugin.xml), or the builder never runs. */
	public static final String BUILDER_ID = "com.humanfactor.emf.emodel.ui.builder";

	/** The Problem marker type declared in plugin.xml. */
	public static final String MARKER_TYPE = "com.humanfactor.emf.emodel.ui.problem";

	/** The Task marker type (a {@code taskmarker} subtype) used for unimplemented copier hooks, so they
	 *  surface as TODOs in the Tasks view rather than as Problems. */
	public static final String STUB_TASK_TYPE = "com.humanfactor.emf.emodel.ui.stubTask";

	/** Marker attribute carrying the finding's category (used by P4 quick-fixes). */
	public static final String ATTR_CATEGORY = "com.humanfactor.emf.emodel.category";

	/** Marker attribute carrying the step copier's project-relative path (the "open copier" quick-fix). */
	public static final String ATTR_COPIER_PATH = "com.humanfactor.emf.emodel.copierPath";

	@Override
	protected IProject[] build(int kind, Map<String, String> args, IProgressMonitor monitor) throws CoreException {
		IProject project = getProject();
		project.deleteMarkers(MARKER_TYPE, true, IResource.DEPTH_INFINITE);
		project.deleteMarkers(STUB_TASK_TYPE, true, IResource.DEPTH_INFINITE);
		try {
			EModelProjectContext ctx = EModelProjectContext.of(project);
			EModelSettings settings = ctx.settings();
			applyWorkspaceSeverities(settings);
			List<Finding> findings = ProjectCheckEngine.check(ctx.root(), settings);
			for (Finding finding : findings) {
				report(project, finding);
			}
			// A split's legacy/migration siblings are separate, non-EModel-natured projects, so this builder is
			// the only one that visits them. Re-check the disk invariants that belong to each sibling bundle (its
			// frozen generated classes) and report the findings on the sibling, so its markers + quick-fixes live
			// where the fix runs. Cleared + re-derived here each build, so they self-clear like the project's own.
			if (ctx.isSplit()) {
				checkSibling(ctx.legacyProject(), ctx.root(), settings);
				checkSibling(ctx.migrationProject(), ctx.root(), settings);
			}
		} catch (Exception e) {
			// A check failure must not fail the workspace build; surface it as a project marker.
			IMarker marker = project.createMarker(MARKER_TYPE);
			marker.setAttribute(IMarker.SEVERITY, IMarker.SEVERITY_WARNING);
			marker.setAttribute(IMarker.MESSAGE, "EModel check could not run: " + e.getMessage());
		}
		return null;
	}

	/**
	 * Clears and re-derives the EModel markers on a split sibling project (legacy / migration) from {@link
	 * ProjectCheckEngine#checkSiblingBundle}. A {@code null} or unreachable sibling is skipped; a check failure on
	 * one sibling never fails the build (it surfaces as a marker on that sibling).
	 */
	private void checkSibling(IProject sibling, java.nio.file.Path livingRoot, EModelSettings settings) {
		if (sibling == null || !sibling.isAccessible() || sibling.getLocation() == null) {
			return;
		}
		try {
			sibling.deleteMarkers(MARKER_TYPE, true, IResource.DEPTH_INFINITE);
			java.nio.file.Path root = new java.io.File(sibling.getLocation().toOSString()).toPath();
			for (Finding finding : ProjectCheckEngine.checkSiblingBundle(root, livingRoot, settings)) {
				report(sibling, finding);
			}
		} catch (Exception e) {
			try {
				IMarker marker = sibling.createMarker(MARKER_TYPE);
				marker.setAttribute(IMarker.SEVERITY, IMarker.SEVERITY_WARNING);
				marker.setAttribute(IMarker.MESSAGE, "EModel sibling check could not run: " + e.getMessage());
			} catch (CoreException ignored) {
				// best-effort — a sibling we cannot even mark is not worth failing the build over
			}
		}
	}

	/**
	 * Injects the workspace-preference severity for each check category into {@code settings} as the
	 * {@code severity.<category>} the engine already honours — but only where the project's own
	 * {@code .settings} doesn't set it, so a project-level override still wins. {@code default} means
	 * "leave the built-in severity", so nothing is injected. The mutation is on the per-build settings
	 * copy and never persisted.
	 */
	private static void applyWorkspaceSeverities(EModelSettings settings) {
		for (String category : ProjectCheckEngine.CATEGORIES) {
			String key = CambiumPreferences.SEVERITY_PREFIX + category;
			String projectOverride = settings.get(key);
			if (projectOverride != null && !projectOverride.trim().isEmpty()) {
				continue;
			}
			String preference = CambiumPreferences.checkSeverity(category);
			if (preference != null && !CambiumPreferences.SEV_DEFAULT.equalsIgnoreCase(preference)) {
				settings.set(key, preference);
			}
		}
	}

	private void report(IProject project, Finding finding) throws CoreException {
		// An unimplemented copier hook is a TODO, not a problem: report it as a task marker on the
		// copier so it shows in the Tasks view (double-click navigates to the copier).
		if (ProjectCheckEngine.CAT_STUB.equals(finding.getCategory())) {
			reportStubTask(project, finding);
			return;
		}
		IResource target = project;
		if (finding.getPath() != null) {
			IFile file = project.getFile(finding.getPath());
			if (file.exists()) {
				target = file;
			}
		}
		IMarker marker = target.createMarker(MARKER_TYPE);
		marker.setAttribute(IMarker.SEVERITY, severity(finding.getSeverity()));
		marker.setAttribute(IMarker.MESSAGE, finding.getMessage());
		marker.setAttribute(ATTR_CATEGORY, finding.getCategory());
		if (finding.getCopierPath() != null) {
			marker.setAttribute(ATTR_COPIER_PATH, finding.getCopierPath());
		}
	}

	private void reportStubTask(IProject project, Finding finding) throws CoreException {
		String path = finding.getCopierPath() != null ? finding.getCopierPath() : finding.getPath();
		IResource target = project;
		if (path != null) {
			IFile file = project.getFile(path);
			if (file.exists()) {
				target = file;
			}
		}
		IMarker marker = target.createMarker(STUB_TASK_TYPE);
		marker.setAttribute(IMarker.MESSAGE, finding.getMessage());
		marker.setAttribute(IMarker.PRIORITY, IMarker.PRIORITY_NORMAL);
		marker.setAttribute(IMarker.USER_EDITABLE, false);
		marker.setAttribute(IMarker.DONE, Boolean.FALSE);
		marker.setAttribute(ATTR_CATEGORY, finding.getCategory());
		if (finding.getCopierPath() != null) {
			marker.setAttribute(ATTR_COPIER_PATH, finding.getCopierPath());
		}
	}

	private static int severity(Severity severity) {
		switch (severity) {
		case ERROR:
			return IMarker.SEVERITY_ERROR;
		case INFO:
			return IMarker.SEVERITY_INFO;
		default:
			return IMarker.SEVERITY_WARNING;
		}
	}
}
