package com.humanfactor.emf.emodel.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;
import org.eclipse.jface.viewers.Viewer;
import org.eclipse.jface.viewers.ViewerFilter;
import org.eclipse.jface.window.Window;
import org.eclipse.jface.wizard.WizardPage;
import org.eclipse.osgi.util.NLS;
import org.eclipse.ui.dialogs.ElementTreeSelectionDialog;
import org.eclipse.ui.model.WorkbenchContentProvider;
import org.eclipse.ui.model.WorkbenchLabelProvider;

import com.humanfactor.emf.tools.AdoptionScaffold;
import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.ModelIntrospector;
import com.humanfactor.emf.tools.ModelIntrospector.ModelFacts;

/**
 * The <b>Adopt (Add EModel Evolution)</b> wizard — the brown-field on-ramp. It detects an existing
 * model, presents the Strategy A/B baseline decision, and additively scaffolds (base copier +
 * evolution builder) — re-versioning the nsURI under Strategy B. Thin over {@link ModelIntrospector}
 * and {@link AdoptionScaffold}; the same engines the {@code adopt} goal uses.
 */
public class AdoptWizard extends EModelWizardBase {

	private AdoptPage page;

	public AdoptWizard() {
		setWindowTitle(Messages.adopt_windowTitle);
		setDefaultPageImageDescriptor(EModelImages.wizardBanner("wizard-adopt.svg"));
	}

	@Override
	public void addPages() {
		page = new AdoptPage(context());
		addPage(page);
	}

	@Override
	public boolean performFinish() {
		if (context() == null) {
			return false;
		}
		try {
			Path ecore = context().root().resolve(page.livingEcore());
			Path genmodel = ecore.resolveSibling(page.livingEcore()
					.substring(page.livingEcore().lastIndexOf('/') + 1).replaceAll("\\.ecore$", ".genmodel"));
			Path genmodelOrNull = Files.isRegularFile(genmodel) ? genmodel : null;

			ModelFacts facts = ModelIntrospector.introspect(ecore, genmodelOrNull);
			String baseline = page.baselineVersion();
			boolean reversion = page.reversion();
			String legacyNsUri = null;

			if (reversion) {
				String oldNsUri = facts.getNsURI();
				String newNsUri = AdoptionScaffold.conventionalNsUri(oldNsUri, baseline);
				if (AdoptionScaffold.rewriteEcoreNsUri(ecore, oldNsUri, newNsUri)) {
					legacyNsUri = oldNsUri;
					facts = ModelIntrospector.introspect(ecore, genmodelOrNull);
				}
			}

			String versionPrefix = isVersionFree(facts.getNsURI())
					? stripSlash(facts.getNsURI()) : facts.getNsUriBase();
			String model = facts.getModelName();
			String base = facts.getBasePackage();
			String project = page.projectName().isEmpty() ? AdoptionScaffold.lastSegment(versionPrefix)
					: page.projectName();

			AdoptionScaffold.generateBaseCopier(model, base, versionPrefix, context().outputDir(), false);
			AdoptionScaffold.generateEvolutionBuilder(model, base, versionPrefix, facts.getModelFileBaseName(),
					baseline, project, context().outputDir(), false);

			EModelSettings s = context().settings();
			s.set(EModelSettings.MODEL_NAME, model).set(EModelSettings.BASE_PACKAGE, base)
					.set(EModelSettings.NS_URI_BASE, facts.getNsUriBase())
					.set(EModelSettings.HOST, facts.getHost())
					.set(EModelSettings.MODEL_FILE_BASE_NAME, facts.getModelFileBaseName())
					.set(EModelSettings.BASELINE_VERSION, baseline)
					.set(EModelSettings.NS_URI_STRATEGY, reversion ? "reversion" : "keep")
					.set(EModelSettings.PROJECT_NAME, project);
			if (legacyNsUri != null) {
				s.set(EModelSettings.LEGACY_NS_URI, legacyNsUri + "=" + baseline);
			}
			context().saveSettings();
			addNature(context().project(), EModelNature.NATURE_ID);
			context().refresh();

			if (legacyNsUri != null) {
				page.setMessage(NLS.bind(Messages.adopt_warn_reversioned, facts.getNsURI()), WizardPage.WARNING);
			}
			return true;
		} catch (Exception e) {
			page.setErrorMessage(NLS.bind(Messages.adopt_error_failed, describe(e)));
			return false;
		}
	}

	private static boolean isVersionFree(String nsUri) {
		String t = stripSlash(nsUri);
		String last = t.substring(t.lastIndexOf('/') + 1);
		return !last.matches("\\d+\\.\\d+\\.\\d+");
	}

	private static String stripSlash(String s) {
		return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
	}
}

class AdoptPage extends WizardPage {

	private final EModelProjectContext context;
	private Text livingEcore;
	private Text baselineVersion;
	private Text projectName;
	private Button keep;
	private Button reversion;
	private boolean noEcoreCandidate;

	AdoptPage(EModelProjectContext context) {
		super("adopt");
		this.context = context;
		setTitle(Messages.adopt_pageTitle);
		setDescription(Messages.adopt_pageDescription);
	}

	public void createControl(Composite parent) {
		Composite root = new Composite(parent, SWT.NONE);
		root.setLayout(new GridLayout(2, false));
		if (context == null) {
			setErrorMessage(Messages.adopt_validate_selectProject);
			setControl(root);
			setPageComplete(false);
			return;
		}
		new Label(root, SWT.NONE).setText(Messages.adopt_field_existingEcore);
		Composite ecoreRow = new Composite(root, SWT.NONE);
		ecoreRow.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		GridLayout ecoreLayout = new GridLayout(2, false);
		ecoreLayout.marginWidth = 0;
		ecoreLayout.marginHeight = 0;
		ecoreRow.setLayout(ecoreLayout);
		livingEcore = new Text(ecoreRow, SWT.BORDER);
		livingEcore.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		livingEcore.addModifyListener(e -> validate());
		Button browse = new Button(ecoreRow, SWT.PUSH);
		browse.setText(Messages.adopt_browse_button);
		browse.addListener(SWT.Selection, e -> browseForEcore());

		new Label(root, SWT.NONE).setText(Messages.adopt_field_baselineVersion);
		baselineVersion = new Text(root, SWT.BORDER);
		baselineVersion.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		baselineVersion.setText("1.0.0");
		baselineVersion.addModifyListener(e -> validate());

		new Label(root, SWT.NONE).setText(Messages.adopt_field_projectToScan);
		projectName = new Text(root, SWT.BORDER);
		projectName.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		projectName.setText(context.project().getName());

		new Label(root, SWT.NONE).setText(Messages.adopt_field_baselineIdentity);
		Composite radios = new Composite(root, SWT.NONE);
		radios.setLayout(new GridLayout(1, false));
		keep = new Button(radios, SWT.RADIO);
		keep.setText(Messages.adopt_radio_keep);
		keep.setToolTipText(Messages.adopt_radio_keep_tooltip);
		keep.setSelection(true);
		reversion = new Button(radios, SWT.RADIO);
		reversion.setText(Messages.adopt_radio_reversion);
		reversion.setToolTipText(Messages.adopt_radio_reversion_tooltip);

		// A fuller explanation of the two baseline-identity strategies, wrapped under the radios.
		new Label(root, SWT.NONE); // column-1 spacer
		Label help = new Label(root, SWT.WRAP);
		help.setText(Messages.adopt_baselineIdentity_help);
		GridData helpData = new GridData(SWT.FILL, SWT.TOP, true, false);
		helpData.widthHint = 420;
		help.setLayoutData(helpData);

		// Seed the Ecore field by scanning the project for a candidate (error if none is found). Done
		// after every widget exists, so the livingEcore modify listener's validate() sees them all.
		List<String> candidates = findEcores(context.project());
		if (candidates.isEmpty()) {
			noEcoreCandidate = true;
		} else {
			livingEcore.setText(candidates.get(0));
		}

		setControl(root);
		validate();
	}

	private void validate() {
		boolean hasEcore = !livingEcore.getText().trim().isEmpty();
		boolean hasBaseline = !baselineVersion.getText().trim().isEmpty();
		if (!hasEcore && noEcoreCandidate) {
			setErrorMessage(Messages.adopt_error_noEcore);
			setPageComplete(false);
			return;
		}
		boolean ok = hasEcore && hasBaseline;
		setErrorMessage(ok ? null : Messages.adopt_validate_required);
		setPageComplete(ok);
	}

	/** Opens a project-scoped tree dialog filtered to {@code .ecore} files and sets the chosen path. */
	private void browseForEcore() {
		ElementTreeSelectionDialog dialog = new ElementTreeSelectionDialog(getShell(),
				new WorkbenchLabelProvider(), new WorkbenchContentProvider());
		dialog.setTitle(Messages.adopt_browse_title);
		dialog.setMessage(Messages.adopt_browse_message);
		dialog.setInput(context.project());
		dialog.setAllowMultiple(false);
		dialog.addFilter(new ViewerFilter() {
			@Override
			public boolean select(Viewer viewer, Object parentElement, Object element) {
				if (element instanceof IContainer) {
					return !((IContainer) element).isDerived();
				}
				if (element instanceof IFile) {
					return "ecore".equalsIgnoreCase(((IFile) element).getFileExtension());
				}
				return false;
			}
		});
		dialog.setValidator(selection -> selection.length == 1 && selection[0] instanceof IFile ? Status.OK_STATUS
				: new Status(IStatus.ERROR, "com.humanfactor.emf.emodel.ui", Messages.adopt_browse_selectEcore));
		if (dialog.open() == Window.OK && dialog.getFirstResult() instanceof IFile) {
			livingEcore.setText(((IFile) dialog.getFirstResult()).getProjectRelativePath().toString());
		}
	}

	/**
	 * All {@code .ecore} files in the project (skipping build output), best candidate first: paths under
	 * a {@code model} folder — where the living schema conventionally lives — sort ahead of the rest,
	 * then shorter paths, then alphabetically.
	 */
	private static List<String> findEcores(IProject project) {
		List<String> ecores = new ArrayList<String>();
		try {
			project.accept(resource -> {
				if (resource.isDerived()) {
					return false; // skip target/, bin/, and other generated output
				}
				if (resource.getType() == IResource.FILE && "ecore".equalsIgnoreCase(resource.getFileExtension())) {
					ecores.add(resource.getProjectRelativePath().toString());
				}
				return true;
			});
		} catch (CoreException e) {
			// return whatever was collected before the failure
		}
		ecores.sort(Comparator.comparingInt(AdoptPage::modelFolderRank).thenComparingInt(String::length)
				.thenComparing(Function.identity()));
		return ecores;
	}

	/** 0 for paths under a {@code model} folder (the likely living model), 1 otherwise. */
	private static int modelFolderRank(String path) {
		String p = path.replace('\\', '/').toLowerCase();
		return p.contains("/model/") || p.startsWith("model/") ? 0 : 1;
	}

	String livingEcore() {
		return livingEcore.getText().trim();
	}

	String baselineVersion() {
		return baselineVersion.getText().trim();
	}

	String projectName() {
		return projectName.getText().trim();
	}

	boolean reversion() {
		return reversion.getSelection();
	}
}
