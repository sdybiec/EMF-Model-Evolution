package com.humanfactor.emf.emodel.ui;

import java.util.List;
import java.util.Map;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;

import com.humanfactor.emf.tools.ProjectCheckEngine;
import com.humanfactor.emf.tools.ProjectCheckEngine.Finding;
import com.humanfactor.emf.tools.ProjectCheckEngine.Severity;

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

	/** Marker attribute carrying the finding's category (used by P4 quick-fixes). */
	public static final String ATTR_CATEGORY = "com.humanfactor.emf.emodel.category";

	/** Marker attribute carrying the step copier's project-relative path (the "open copier" quick-fix). */
	public static final String ATTR_COPIER_PATH = "com.humanfactor.emf.emodel.copierPath";

	@Override
	protected IProject[] build(int kind, Map<String, String> args, IProgressMonitor monitor) throws CoreException {
		IProject project = getProject();
		project.deleteMarkers(MARKER_TYPE, true, IResource.DEPTH_INFINITE);
		try {
			EModelProjectContext ctx = EModelProjectContext.of(project);
			List<Finding> findings = ProjectCheckEngine.check(ctx.root(), ctx.settings());
			for (Finding finding : findings) {
				report(project, finding);
			}
		} catch (Exception e) {
			// A check failure must not fail the workspace build; surface it as a project marker.
			IMarker marker = project.createMarker(MARKER_TYPE);
			marker.setAttribute(IMarker.SEVERITY, IMarker.SEVERITY_WARNING);
			marker.setAttribute(IMarker.MESSAGE, "EModel check could not run: " + e.getMessage());
		}
		return null;
	}

	private void report(IProject project, Finding finding) throws CoreException {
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
