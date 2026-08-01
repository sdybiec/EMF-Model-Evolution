package com.humanfactor.emf.emodel.ui;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.core.expressions.PropertyTester;
import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IFile;

import com.humanfactor.emf.tools.identity.PackageCoordinate;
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
 *   <li>{@code freezableEcore} — a non-snapshot {@code .ecore} whose project <em>is</em> an EModel project
 *       <em>and whose nsURI carries a version</em>: the living tip that <b>Freeze and Bump</b> cuts the next
 *       version from. A version-free tip is deliberately excluded — freeze-and-bump has no baseline version to
 *       bump, so offering it there only leads to a failure; the {@code reversionableEcore} on-ramp covers it.</li>
 *   <li>{@code reversionableEcore} — a freezable tip whose nsURI is <em>version-free</em> (a Strategy-A
 *       baseline kept unchanged on adopt, e.g. {@code http://www.eclipse.org/emf/2002/Java}): freeze-and-bump
 *       cannot bump it in place, so this gates the <b>Assign a Version (Strategy B)</b> on-ramp — the only way back
 *       to an evolvable, versioned baseline once the project is already adopted.</li>
 * </ul>
 */
public class EModelEcoreTester extends PropertyTester {

	private static final Pattern NS_URI = Pattern.compile("nsURI\\s*=\\s*\"([^\"]*)\"");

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
			// Only a versioned living tip can freeze-and-bump; a version-free tip routes to reversionableEcore
			// instead (Assign a Version / Strategy B). Reading the nsURI is gated behind the cheap checks first.
			return !frozenSnapshot && adopted && !isVersionFree(file);
		}
		if ("reversionableEcore".equals(property)) {
			// The stuck case: an adopted living tip whose nsURI has no version segment, so freeze-and-bump can't
			// bump it. Reading the nsURI is gated behind the cheap adopted/non-snapshot checks so it runs rarely.
			return !frozenSnapshot && adopted && isVersionFree(file);
		}
		return false;
	}

	/** Whether the {@code .ecore}'s root nsURI carries no {@code major.minor.patch} version segment. */
	private static boolean isVersionFree(IFile file) {
		try {
			if (file.getLocation() == null) {
				return false;
			}
			String xml = new String(Files.readAllBytes(file.getLocation().toFile().toPath()), StandardCharsets.UTF_8);
			Matcher m = NS_URI.matcher(xml);
			return m.find() && PackageCoordinate.isVersionFree(m.group(1));
		} catch (Exception unreadable) {
			return false; // if we can't read the nsURI, don't offer the re-version on-ramp
		}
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
