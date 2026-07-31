package com.humanfactor.emf.emodel.ui;

import org.eclipse.core.expressions.PropertyTester;
import org.eclipse.core.resources.IProject;

/**
 * The core-expressions property tester the Cambium menu contributions use to gate their visibility, so
 * the project actions do not clutter the <b>Configure</b> menu of every project in the workspace.
 *
 * <p>Property {@code isEModelProject}: the project <b>owns a living model</b>
 * ({@link EModelProjects#isEModelProject(IProject)}). The model-authoring actions (Generate Runtime Adapter,
 * Generate Migration Tests, Write Evolution, Split, freeze-and-bump) are hidden when this is false, so they do
 * not appear on a split's legacy/migration siblings where they are meaningless.
 *
 * <p>Property {@code isManagedProject}: the project belongs to a Cambium-managed group — living, legacy or
 * migration ({@link EModelProjects#isManaged(IProject)}) — the broader predicate the project-label decorator
 * answers through, used to gate group-level actions (e.g. Reconcile Project) that apply to any member. Deeper,
 * per-action preconditions (e.g. Split needs a live-model lineage) are left to each handler's runtime check,
 * which can explain <i>why</i> it cannot run — more helpful than a greyed item with no reason.
 */
public class EModelPropertyTester extends PropertyTester {

	@Override
	public boolean test(Object receiver, String property, Object[] args, Object expectedValue) {
		if (!(receiver instanceof IProject)) {
			return false;
		}
		IProject project = (IProject) receiver;
		if ("isEModelProject".equals(property)) {
			return EModelProjects.isEModelProject(project);
		}
		if ("isManagedProject".equals(property)) {
			return EModelProjects.isManaged(project);
		}
		return false;
	}
}
