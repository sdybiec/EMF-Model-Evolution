package com.humanfactor.emf.emodel.ui;

import org.eclipse.core.expressions.PropertyTester;
import org.eclipse.core.resources.IProject;

/**
 * The core-expressions property tester the Cambium menu contributions use to gate their visibility, so
 * the project actions do not clutter the <b>Configure</b> menu of every project in the workspace.
 *
 * <p>Property {@code isEModelProject}: the project has been created or adopted as an EModel project, as
 * decided by {@link EModelProjects#isEModelProject(IProject)} — the same predicate the project-label
 * decorator answers through, so the visible mark and the available actions never disagree. The project
 * actions (Generate Runtime Adapter, Generate Migration Tests, Write Evolution, Split) are hidden when
 * this is false. Deeper, per-action preconditions (e.g. Split needs a live-model lineage) are left to
 * each handler's runtime check, which can explain <i>why</i> it cannot run — more helpful than a greyed
 * item with no reason.
 */
public class EModelPropertyTester extends PropertyTester {

	@Override
	public boolean test(Object receiver, String property, Object[] args, Object expectedValue) {
		if (!"isEModelProject".equals(property) || !(receiver instanceof IProject)) {
			return false;
		}
		return EModelProjects.isEModelProject((IProject) receiver);
	}
}
