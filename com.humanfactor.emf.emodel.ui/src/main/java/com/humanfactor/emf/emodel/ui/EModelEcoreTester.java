package com.humanfactor.emf.emodel.ui;

import org.eclipse.core.expressions.PropertyTester;
import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IFile;

import com.humanfactor.emf.tools.identity.Version;

/**
 * Property tests on a selected {@code .ecore}, gating the Cambium submenu's on-ramp actions so each is
 * offered only where it applies (rather than on every {@code .ecore}, including the frozen version
 * snapshots in a legacy project). A {@code .ecore} whose parent folder is a version — the
 * {@code <host>/<segment>/<version>/} corpus layout — is a <b>frozen snapshot</b>, on which neither action
 * makes sense; the living tip is a version-free Ecore at the corpus root (see {@code SplitLayout}).
 *
 * <ul>
 *   <li>{@code adoptableEcore} — a non-snapshot {@code .ecore} whose project is <em>not yet</em> an EModel
 *       project: the pre-adoption on-ramp for <b>Add EModel Evolution</b>.</li>
 *   <li>{@code freezableEcore} — a non-snapshot {@code .ecore} whose project <em>is</em> an EModel project:
 *       the living tip that <b>Freeze and Bump</b> cuts the next version from.</li>
 * </ul>
 */
public class EModelEcoreTester extends PropertyTester {

	@Override
	public boolean test(Object receiver, String property, Object[] args, Object expectedValue) {
		if (!(receiver instanceof IFile)) {
			return false;
		}
		IFile file = (IFile) receiver;
		if (!"ecore".equalsIgnoreCase(file.getFileExtension())) {
			return false;
		}
		boolean frozenSnapshot = isVersionDirectory(file.getParent());
		boolean adopted = EModelProjects.isEModelProject(file.getProject());
		if ("adoptableEcore".equals(property)) {
			return !frozenSnapshot && !adopted;
		}
		if ("freezableEcore".equals(property)) {
			return !frozenSnapshot && adopted;
		}
		return false;
	}

	/** True when {@code container}'s name parses as a version — i.e. the Ecore is a frozen corpus snapshot. */
	private static boolean isVersionDirectory(IContainer container) {
		if (container == null) {
			return false;
		}
		try {
			Version.parse(container.getName());
			return true;
		} catch (Exception notAVersion) {
			return false;
		}
	}
}
