package com.humanfactor.emf.emodel.ui;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.jface.action.Action;
import org.eclipse.jface.action.IToolBarManager;
import org.eclipse.jface.viewers.DoubleClickEvent;
import org.eclipse.jface.viewers.IDoubleClickListener;
import org.eclipse.jface.viewers.ILabelProvider;
import org.eclipse.jface.viewers.IStructuredContentProvider;
import org.eclipse.jface.viewers.ITreeContentProvider;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.jface.viewers.TreeViewer;
import org.eclipse.jface.wizard.WizardDialog;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.ui.ISelectionListener;
import org.eclipse.ui.ISharedImages;
import org.eclipse.ui.IWorkbenchPart;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IDE;
import org.eclipse.ui.part.ViewPart;

import com.humanfactor.emf.tools.LineageDocEngine;
import com.humanfactor.emf.tools.LineageOverviewEngine;
import com.humanfactor.emf.tools.LineageOverviewEngine.Overview;
import com.humanfactor.emf.tools.LineageOverviewEngine.Step;

/**
 * The EModel <b>Lineage view</b>: a native-SWT status dashboard for the selected project. It renders
 * the model, its version steps badged OK/STUB/GAP/MISSING, and the integrity summary
 * ({@link LineageOverviewEngine}), with an action toolbar (refresh, the authoring wizards, generate
 * runtime adapter, generate migration tests, export Mermaid) and double-click navigation. The view is a thin renderer; the
 * overview it shows is computed by the tested tools-core engine.
 */
public class LineageView extends ViewPart {

	public static final String VIEW_ID = "com.humanfactor.emf.emodel.ui.lineageView";

	private TreeViewer viewer;
	private IProject currentProject;
	private ISelectionListener selectionListener;

	@Override
	public void createPartControl(Composite parent) {
		viewer = new TreeViewer(parent, SWT.SINGLE | SWT.H_SCROLL | SWT.V_SCROLL);
		viewer.setContentProvider(new LineageContentProvider());
		viewer.setLabelProvider(new LineageLabelProvider());
		viewer.addDoubleClickListener(new IDoubleClickListener() {
			public void doubleClick(DoubleClickEvent event) {
				onDoubleClick(((StructuredSelection) event.getSelection()).getFirstElement());
			}
		});

		selectionListener = new ISelectionListener() {
			public void selectionChanged(IWorkbenchPart part, org.eclipse.jface.viewers.ISelection selection) {
				IProject project = projectOf(selection);
				if (project != null && !project.equals(currentProject)) {
					currentProject = project;
					refresh();
				}
			}
		};
		getSite().getWorkbenchWindow().getSelectionService().addSelectionListener(selectionListener);

		buildToolbar();
		refresh();
	}

	private void buildToolbar() {
		IToolBarManager bar = getViewSite().getActionBars().getToolBarManager();
		bar.add(action(Messages.lineage_action_refresh, ISharedImages.IMG_ELCL_SYNCED, this::refresh));
		bar.add(action(Messages.lineage_action_addVersion, ISharedImages.IMG_OBJ_ADD, () -> openWizard(new AddVersionWizard())));
		bar.add(action(Messages.lineage_action_newMigrator, ISharedImages.IMG_OBJ_ADD, () -> openWizard(new NewMigratorWizard())));
		bar.add(action(Messages.lineage_action_freezeAndBump, ISharedImages.IMG_OBJ_ADD, () -> openWizard(new FreezeAndBumpWizard())));
		bar.add(action(Messages.lineage_action_adopt, ISharedImages.IMG_OBJ_ADD, () -> openWizard(new AdoptWizard())));
		bar.add(action(Messages.lineage_action_generateRuntimeAdapter, ISharedImages.IMG_OBJ_ELEMENT, this::generateRuntimeAdapter));
		bar.add(action(Messages.lineage_action_generateMigrationTests, ISharedImages.IMG_OBJ_ELEMENT, this::generateMigrationTests));
		bar.add(action(Messages.lineage_action_batchUpgrade, ISharedImages.IMG_OBJ_FOLDER, this::batchUpgrade));
		bar.add(action(Messages.lineage_action_exportMermaid, ISharedImages.IMG_OBJ_FILE, this::exportMermaid));
	}

	private Action action(String text, String sharedImageId, Runnable body) {
		Action action = new Action(text) {
			@Override
			public void run() {
				body.run();
			}
		};
		action.setToolTipText(text);
		action.setImageDescriptor(PlatformUI.getWorkbench().getSharedImages().getImageDescriptor(sharedImageId));
		return action;
	}

	private void refresh() {
		List<Overview> input = new ArrayList<Overview>();
		if (currentProject != null && currentProject.isAccessible()) {
			try {
				EModelProjectContext ctx = EModelProjectContext.of(currentProject);
				Overview overview = LineageOverviewEngine.build(ctx.root(), ctx.settings());
				if (overview != null) {
					input.add(overview);
				}
			} catch (Exception e) {
				// leave empty
			}
		}
		setPartName(currentProject == null ? Messages.lineage_partName
				: NLS.bind(Messages.lineage_partName_project, currentProject.getName()));
		if (viewer != null && !viewer.getControl().isDisposed()) {
			viewer.setInput(input);
			viewer.expandAll();
		}
	}

	private void openWizard(EModelWizardBase wizard) {
		if (currentProject == null) {
			return;
		}
		wizard.init(PlatformUI.getWorkbench(), new StructuredSelection(currentProject));
		new WizardDialog(getSite().getShell(), wizard).open();
		refresh();
	}

	private void generateRuntimeAdapter() {
		if (currentProject == null) {
			return;
		}
		Throwable t = EngineProgress.run(PlatformUI.getWorkbench().getProgressService(),
				Messages.progress_generateRuntimeAdapter, monitor -> RuntimeAdapterGenerator.generate(currentProject));
		if (t != null && !(t instanceof InterruptedException)) {
			org.eclipse.jface.dialogs.MessageDialog.openError(getSite().getShell(), Messages.dialogTitle,
					NLS.bind(Messages.lineage_error_generateRuntimeAdapter, EModelWizardBase.describe(t)));
		}
	}

	private void generateMigrationTests() {
		if (currentProject == null) {
			return;
		}
		java.util.concurrent.atomic.AtomicReference<java.util.List<Path>> out = new java.util.concurrent.atomic.AtomicReference<>();
		Throwable t = EngineProgress.run(PlatformUI.getWorkbench().getProgressService(),
				Messages.progress_generateMigrationTests,
				monitor -> out.set(MigrationTestGeneratorUI.generateMissing(currentProject)));
		refresh();
		if (t instanceof InterruptedException) {
			return;
		}
		if (t != null) {
			org.eclipse.jface.dialogs.MessageDialog.openError(getSite().getShell(), Messages.dialogTitle,
					NLS.bind(Messages.lineage_error_generateMigrationTests, EModelWizardBase.describe(t)));
			return;
		}
		java.util.List<Path> written = out.get();
		org.eclipse.jface.dialogs.MessageDialog.openInformation(getSite().getShell(), Messages.dialogTitle,
				written.isEmpty() ? Messages.gen_info_noMissingTests
						: NLS.bind(Messages.gen_info_testsGenerated, written.size()));
	}

	private void batchUpgrade() {
		if (currentProject == null) {
			return;
		}
		try {
			EModelProjectContext ctx = EModelProjectContext.of(currentProject);
			String model = ctx.setting(com.humanfactor.emf.tools.EModelSettings.MODEL_NAME, "");
			String base = ctx.setting(com.humanfactor.emf.tools.EModelSettings.BASE_PACKAGE, "");
			String defaultConfigurer = base.isEmpty() ? "" : base + ".runtime." + model + "BatchUpgradeConfigurer";
			String defaultExt = ctx.setting(com.humanfactor.emf.tools.EModelSettings.MODEL_FILE_BASE_NAME,
					model.toLowerCase());
			BatchUpgradeDialog dialog = new BatchUpgradeDialog(getSite().getShell(), defaultConfigurer, defaultExt);
			if (dialog.open() == org.eclipse.jface.window.Window.OK) {
				BatchUpgradeLauncher.launch(currentProject, dialog.configurer(), dialog.input(), dialog.output(),
						dialog.ext(), dialog.strict());
			}
		} catch (Exception e) {
			org.eclipse.jface.dialogs.MessageDialog.openError(getSite().getShell(), Messages.dialogTitle,
					NLS.bind(Messages.lineage_error_batchUpgrade, e.getMessage()));
		}
	}

	private void exportMermaid() {
		Object input = viewer.getInput();
		if (!(input instanceof List) || ((List<?>) input).isEmpty()) {
			return;
		}
		Overview overview = (Overview) ((List<?>) input).get(0);
		java.util.concurrent.atomic.AtomicReference<IFile> fileRef = new java.util.concurrent.atomic.AtomicReference<>();
		Throwable t = EngineProgress.run(PlatformUI.getWorkbench().getProgressService(), Messages.progress_exportMermaid,
				monitor -> {
					String doc = LineageDocEngine.generate(overview.getModelName(), overview.getOrderedEcores());
					IFile file = currentProject.getFile(overview.getModelName() + "-Lineage.generated.md");
					byte[] bytes = doc.getBytes(StandardCharsets.UTF_8);
					if (file.exists()) {
						file.setContents(new java.io.ByteArrayInputStream(bytes), true, true, null);
					} else {
						file.create(new java.io.ByteArrayInputStream(bytes), true, null);
					}
					fileRef.set(file);
				});
		if (t instanceof InterruptedException) {
			return;
		}
		if (t != null) {
			org.eclipse.jface.dialogs.MessageDialog.openError(getSite().getShell(), Messages.dialogTitle,
					NLS.bind(Messages.lineage_error_mermaid, EModelWizardBase.describe(t)));
			return;
		}
		try {
			IDE.openEditor(getSite().getPage(), fileRef.get());
		} catch (Exception e) {
			org.eclipse.jface.dialogs.MessageDialog.openError(getSite().getShell(), Messages.dialogTitle,
					NLS.bind(Messages.lineage_error_mermaid, EModelWizardBase.describe(e)));
		}
	}

	private void onDoubleClick(Object element) {
		if (currentProject == null) {
			return;
		}
		Overview overview = overview();
		if (overview == null) {
			return;
		}
		Path ecore = null;
		if (element instanceof Step) {
			ecore = ecoreForVersion(overview, ((Step) element).getTo());
		} else if (element instanceof Overview && !overview.getOrderedEcores().isEmpty()) {
			ecore = overview.getOrderedEcores().get(overview.getOrderedEcores().size() - 1);
		}
		if (ecore != null) {
			openFile(ecore);
		}
	}

	private Overview overview() {
		Object input = viewer.getInput();
		if (input instanceof List && !((List<?>) input).isEmpty()) {
			return (Overview) ((List<?>) input).get(0);
		}
		return null;
	}

	private Path ecoreForVersion(Overview overview, String version) {
		for (int i = 0; i < overview.getVersions().size() && i < overview.getOrderedEcores().size(); i++) {
			if (overview.getVersions().get(i).equals(version)) {
				return overview.getOrderedEcores().get(i);
			}
		}
		return null;
	}

	private void openFile(Path absolute) {
		try {
			Path base = new File(currentProject.getLocation().toOSString()).toPath();
			String relative = base.relativize(absolute).toString().replace('\\', '/');
			IFile file = currentProject.getFile(relative);
			if (file.exists()) {
				IDE.openEditor(getSite().getPage(), file);
			}
		} catch (Exception ignored) {
		}
	}

	private static IProject projectOf(org.eclipse.jface.viewers.ISelection selection) {
		if (selection instanceof StructuredSelection) {
			Object first = ((StructuredSelection) selection).getFirstElement();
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

	@Override
	public void setFocus() {
		if (viewer != null) {
			viewer.getControl().setFocus();
		}
	}

	@Override
	public void dispose() {
		if (selectionListener != null) {
			getSite().getWorkbenchWindow().getSelectionService().removeSelectionListener(selectionListener);
		}
		super.dispose();
	}

	/** Tree content: model roots -> steps. */
	private static final class LineageContentProvider implements ITreeContentProvider, IStructuredContentProvider {
		public Object[] getElements(Object input) {
			return input instanceof List ? ((List<?>) input).toArray() : new Object[0];
		}

		public Object[] getChildren(Object parent) {
			if (parent instanceof Overview) {
				return ((Overview) parent).getSteps().toArray();
			}
			return new Object[0];
		}

		public Object getParent(Object element) {
			return null;
		}

		public boolean hasChildren(Object element) {
			return element instanceof Overview && !((Overview) element).getSteps().isEmpty();
		}
	}

	/** Labels + shared badge images. */
	private static final class LineageLabelProvider extends LabelProvider implements ILabelProvider {
		@Override
		public String getText(Object element) {
			if (element instanceof Overview) {
				Overview o = (Overview) element;
				String integrity = o.isIntegrityClean() ? Messages.lineage_integrity_ok
						: NLS.bind(Messages.lineage_integrity_violations, o.getIntegrityViolations());
				return NLS.bind(Messages.lineage_overview_label,
						new Object[] { o.getModelName(), o.getVersions().size(), integrity });
			}
			if (element instanceof Step) {
				Step s = (Step) element;
				return NLS.bind(Messages.lineage_step_label,
						new Object[] { s.getFrom(), s.getTo(), s.getBadge() });
			}
			return String.valueOf(element);
		}

		@Override
		public Image getImage(Object element) {
			ISharedImages shared = PlatformUI.getWorkbench().getSharedImages();
			if (element instanceof Overview) {
				return shared.getImage(((Overview) element).isIntegrityClean() ? ISharedImages.IMG_OBJ_ELEMENT
						: ISharedImages.IMG_OBJS_ERROR_TSK);
			}
			if (element instanceof Step) {
				switch (((Step) element).getBadge()) {
				case MISSING:
				case GAP:
					return shared.getImage(ISharedImages.IMG_OBJS_WARN_TSK);
				case STUB:
					return shared.getImage(ISharedImages.IMG_OBJS_INFO_TSK);
				default:
					return shared.getImage(ISharedImages.IMG_OBJ_ELEMENT);
				}
			}
			return null;
		}
	}
}
