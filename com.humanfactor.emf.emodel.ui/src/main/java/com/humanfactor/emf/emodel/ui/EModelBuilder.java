package com.humanfactor.emf.emodel.ui;

import java.util.Map;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;

/**
 * The EModel incremental builder. P1 stub: it does no checking yet. In P3 it will run the
 * {@code emodel-tools-core} engines (coverage / copier-targets / lineage / status) on the resource
 * delta and create Problem markers. Kept as a no-op now so the nature/builder plumbing ships first.
 */
public class EModelBuilder extends IncrementalProjectBuilder {

	public static final String BUILDER_ID = "com.humanfactor.emf.emodel.builder";

	@Override
	protected IProject[] build(int kind, Map<String, String> args, IProgressMonitor monitor) throws CoreException {
		// P1: no-op. P3 runs the engines here and reports markers.
		return null;
	}
}
