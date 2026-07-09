package com.humanfactor.emf.emodel.ui;

import java.util.LinkedHashMap;
import java.util.Map;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.ui.handlers.HandlerUtil;

import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.RuntimeAdapterScaffold;

/**
 * Command handler for <b>Generate Runtime Adapter</b>: writes {@code <Model>Upgrade} +
 * {@code <Model>BatchUpgradeConfigurer} for the selected EModel project via {@link
 * RuntimeAdapterScaffold}, threading the Strategy-B {@code legacyNsUri} bridge from {@code .settings}
 * so old instances keep loading with no extra input.
 */
public class GenerateRuntimeAdapterHandler extends AbstractHandler {

	public Object execute(ExecutionEvent event) throws ExecutionException {
		IProject project = selectedProject(event);
		if (project == null) {
			return null;
		}
		try {
			EModelProjectContext ctx = EModelProjectContext.of(project);
			EModelSettings s = ctx.settings();
			String model = s.get(EModelSettings.MODEL_NAME);
			String base = s.get(EModelSettings.BASE_PACKAGE);
			if (model == null || base == null) {
				throw new ExecutionException("Project has no EModel settings — adopt or create it first.");
			}
			String prefix = ctx.setting(EModelSettings.NS_URI_BASE, "") + "/" + model;
			String ext = ctx.setting(EModelSettings.MODEL_FILE_BASE_NAME, model.toLowerCase());
			String builderFqn = base + ".builder." + model + "EvolutionBuilder";
			RuntimeAdapterScaffold.generate(model, base, prefix, ext, builderFqn, ctx.outputDir(), false,
					legacyAliases(s.get(EModelSettings.LEGACY_NS_URI)));
			ctx.refresh();
		} catch (Exception e) {
			throw new ExecutionException("Generate runtime adapter failed: " + e.getMessage(), e);
		}
		return null;
	}

	private Map<String, String> legacyAliases(String spec) {
		Map<String, String> aliases = new LinkedHashMap<String, String>();
		if (spec != null && !spec.trim().isEmpty()) {
			int eq = spec.lastIndexOf('=');
			if (eq > 0 && eq < spec.length() - 1) {
				aliases.put(spec.substring(0, eq).trim(), spec.substring(eq + 1).trim());
			}
		}
		return aliases;
	}

	private IProject selectedProject(ExecutionEvent event) {
		Object sel = HandlerUtil.getCurrentSelection(event);
		if (sel instanceof IStructuredSelection) {
			Object first = ((IStructuredSelection) sel).getFirstElement();
			if (first instanceof IResource) {
				return ((IResource) first).getProject();
			}
			if (first instanceof org.eclipse.core.runtime.IAdaptable) {
				IResource res = ((org.eclipse.core.runtime.IAdaptable) first).getAdapter(IResource.class);
				if (res != null) {
					return res.getProject();
				}
			}
		}
		return null;
	}
}
