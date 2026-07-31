package com.humanfactor.emf.emodel.ui.preferences;

import java.util.LinkedHashMap;
import java.util.Map;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.resources.WorkspaceJob;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.ui.dialogs.PropertyPage;

import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.engine.ProjectCheckEngine;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.Messages;
import com.humanfactor.emf.emodel.ui.nature.EModelBuilder;
import com.humanfactor.emf.emodel.ui.EModelStatus;

/**
 * The per-project <b>Cambium</b> properties page: the front end for the project-level check-severity
 * overrides ({@code severity.<category>} in the project's {@code .settings}) that already win over the
 * workspace preferences. One combo per check; <b>Inherit</b> clears the override (so the workspace
 * default, then the built-in, applies), while Error/Warning/Info/Ignore write the override. On apply it
 * saves {@code .settings} and re-runs the checks on this project.
 */
public class CambiumProjectPropertyPage extends PropertyPage {

	/** Combo indices -> stored severity value; index 0 (Inherit) means "no override". */
	private static final String[] VALUES = { "", "error", "warning", "info", "ignore" };

	private final Map<String, Combo> combos = new LinkedHashMap<String, Combo>();
	private EModelProjectContext ctx;

	@Override
	protected Control createContents(Composite parent) {
		Composite root = new Composite(parent, SWT.NONE);
		root.setLayout(new GridLayout(2, false));
		root.setLayoutData(new GridData(GridData.FILL_BOTH));

		Label description = new Label(root, SWT.WRAP);
		description.setText(Messages.projprop_description);
		GridData descData = new GridData(GridData.FILL_HORIZONTAL);
		descData.horizontalSpan = 2;
		descData.widthHint = 420;
		description.setLayoutData(descData);

		ctx = loadContext();
		EModelSettings settings = ctx != null ? ctx.settings() : new EModelSettings();

		String[] options = { Messages.projprop_severity_inherit, Messages.pref_severity_error,
				Messages.pref_severity_warning, Messages.pref_severity_info, Messages.pref_severity_ignore };
		for (String category : ProjectCheckEngine.CATEGORIES) {
			new Label(root, SWT.NONE).setText(CambiumPreferencePage.checkLabel(category));
			Combo combo = new Combo(root, SWT.READ_ONLY | SWT.DROP_DOWN);
			combo.setItems(options);
			combo.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));
			combo.select(indexOf(settings.get(CambiumPreferences.SEVERITY_PREFIX + category)));
			combos.put(category, combo);
		}
		return root;
	}

	@Override
	protected void performDefaults() {
		for (Combo combo : combos.values()) {
			combo.select(0); // Inherit
		}
		super.performDefaults();
	}

	@Override
	public boolean performOk() {
		if (ctx == null) {
			return true;
		}
		try {
			EModelSettings settings = ctx.settings();
			for (Map.Entry<String, Combo> entry : combos.entrySet()) {
				String key = CambiumPreferences.SEVERITY_PREFIX + entry.getKey();
				int index = entry.getValue().getSelectionIndex();
				String value = index >= 0 ? VALUES[index] : "";
				if (value.isEmpty()) {
					settings.remove(key);
				} else {
					settings.set(key, value);
				}
			}
			ctx.saveSettings();
			recheck(ctx.project());
		} catch (Exception e) {
			setErrorMessage(NLS.bind(Messages.projprop_error_save, EModelStatus.describe(e)));
			return false;
		}
		return true;
	}

	private EModelProjectContext loadContext() {
		IProject project = getElement() == null ? null : getElement().getAdapter(IProject.class);
		if (project == null && getElement() != null) {
			IResource resource = getElement().getAdapter(IResource.class);
			project = resource != null ? resource.getProject() : null;
		}
		try {
			return project != null ? EModelProjectContext.of(project) : null;
		} catch (Exception e) {
			return null;
		}
	}

	/** Re-runs the EModel builder on the project so the severity change takes effect immediately. */
	private static void recheck(IProject project) {
		WorkspaceJob job = new WorkspaceJob(Messages.job_recheck) {
			@Override
			public IStatus runInWorkspace(IProgressMonitor monitor) throws CoreException {
				if (project.isAccessible()) {
					project.refreshLocal(IResource.DEPTH_INFINITE, monitor);
					project.build(IncrementalProjectBuilder.FULL_BUILD, EModelBuilder.BUILDER_ID, null, monitor);
				}
				return Status.OK_STATUS;
			}
		};
		job.setUser(false);
		job.schedule();
	}

	private static int indexOf(String value) {
		if (value != null) {
			for (int i = 1; i < VALUES.length; i++) {
				if (VALUES[i].equalsIgnoreCase(value.trim())) {
					return i;
				}
			}
		}
		return 0; // Inherit
	}
}
