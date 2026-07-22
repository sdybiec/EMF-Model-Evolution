package com.humanfactor.emf.emodel.ui;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.core.expressions.PropertyTester;
import org.eclipse.core.resources.IProject;

import com.humanfactor.emf.tools.EModelSettings;

/**
 * The core-expressions property tester the Cambium menu contributions use to gate their visibility, so
 * the project actions do not clutter the <b>Configure</b> menu of every project in the workspace.
 *
 * <p>Property {@code isEModelProject}: the project carries Cambium settings that name a model — a
 * {@code .settings/<qualifier>.prefs} with a {@code modelName} and {@code basePackage} — i.e. it has been
 * created or adopted as an EModel project. The project actions (Generate Runtime Adapter, Generate
 * Migration Tests, Write Evolution, Split) are hidden when this is false. Deeper, per-action preconditions
 * (e.g. Split needs a live-model lineage) are left to each handler's runtime check, which can explain
 * <i>why</i> it cannot run — more helpful than a greyed item with no reason.
 */
public class EModelPropertyTester extends PropertyTester {

	@Override
	public boolean test(Object receiver, String property, Object[] args, Object expectedValue) {
		if (!"isEModelProject".equals(property) || !(receiver instanceof IProject)) {
			return false;
		}
		IProject project = (IProject) receiver;
		if (!project.isAccessible() || project.getLocation() == null) {
			return false;
		}
		try {
			Path prefs = new File(project.getLocation().toOSString()).toPath().resolve(EModelSettings.SETTINGS_PATH);
			if (!Files.isRegularFile(prefs)) {
				return false;
			}
			EModelSettings settings = EModelSettings.parse(
					new String(Files.readAllBytes(prefs), StandardCharsets.UTF_8));
			return isSet(settings.get(EModelSettings.MODEL_NAME)) && isSet(settings.get(EModelSettings.BASE_PACKAGE));
		} catch (Exception e) {
			return false;
		}
	}

	private static boolean isSet(String s) {
		return s != null && !s.trim().isEmpty();
	}
}
