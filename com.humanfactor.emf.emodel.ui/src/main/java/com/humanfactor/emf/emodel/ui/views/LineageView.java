package com.humanfactor.emf.emodel.ui.views;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.commands.Command;
import org.eclipse.core.commands.ParameterizedCommand;
import org.eclipse.core.expressions.EvaluationContext;
import org.eclipse.core.expressions.IEvaluationContext;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.jface.action.Action;
import org.eclipse.jface.action.IAction;
import org.eclipse.jface.action.IMenuManager;
import org.eclipse.jface.action.IToolBarManager;
import org.eclipse.jface.action.MenuManager;
import org.eclipse.jface.viewers.ColumnLabelProvider;
import org.eclipse.jface.viewers.DoubleClickEvent;
import org.eclipse.jface.viewers.IDoubleClickListener;
import org.eclipse.jface.viewers.IStructuredContentProvider;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.ITreeContentProvider;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.jface.viewers.TreeViewer;
import org.eclipse.jface.viewers.TreeViewerColumn;
import org.eclipse.jface.viewers.Viewer;
import org.eclipse.jface.viewers.ViewerComparator;
import org.eclipse.jface.viewers.ViewerFilter;
import org.eclipse.jface.wizard.WizardDialog;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StackLayout;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Link;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.Text;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeColumn;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IFileEditorInput;
import org.eclipse.ui.IPartListener2;
import org.eclipse.ui.ISelectionListener;
import org.eclipse.ui.ISharedImages;
import org.eclipse.ui.ISources;
import org.eclipse.ui.IWorkbenchPart;
import org.eclipse.ui.IWorkbenchPartReference;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.commands.ICommandService;
import org.eclipse.ui.handlers.IHandlerService;
import org.eclipse.ui.ide.IDE;
import org.eclipse.ui.part.ViewPart;
import org.eclipse.ui.wizards.newresource.BasicNewResourceWizard;

import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.LineageDocEngine;
import com.humanfactor.emf.tools.LineageOverviewEngine;
import com.humanfactor.emf.tools.LineageOverviewEngine.Overview;
import com.humanfactor.emf.tools.LineageOverviewEngine.Step;
import com.humanfactor.emf.tools.LineageSvgEngine;
import com.humanfactor.emf.tools.MigratorSpec;
import com.humanfactor.emf.tools.Version;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.SelectionProjects;
import com.humanfactor.emf.emodel.ui.EModelStatus;
import com.humanfactor.emf.emodel.ui.EngineProgress;
import com.humanfactor.emf.emodel.ui.Messages;
import com.humanfactor.emf.emodel.ui.commands.BatchUpgradeDialog;
import com.humanfactor.emf.emodel.ui.commands.BatchUpgradeLauncher;
import com.humanfactor.emf.emodel.ui.commands.MigrationTestGeneratorUI;
import com.humanfactor.emf.emodel.ui.commands.RuntimeAdapterGenerator;
import com.humanfactor.emf.emodel.ui.wizards.AddVersionWizard;
import com.humanfactor.emf.emodel.ui.wizards.AdoptWizard;
import com.humanfactor.emf.emodel.ui.wizards.EModelWizardBase;
import com.humanfactor.emf.emodel.ui.wizards.FreezeAndBumpWizard;
import com.humanfactor.emf.emodel.ui.wizards.NewMigratorWizard;
import com.humanfactor.emf.emodel.ui.wizards.StartHereWizard;

/**
 * The EModel <b>Lineage view</b>: a native-SWT status dashboard for the selected project (or the whole
 * workspace). It renders each model's version steps in a sortable, filterable table — step, target
 * {@code nsURI}, status badge (OK/STUB/GAP/MISSING), and test coverage — from the tested
 * {@link LineageOverviewEngine}. The toolbar drives the authoring wizards and the generate/export
 * actions; a step's context menu opens its copier/migrator or reveals it in the explorer; the view menu
 * toggles link-with-editor and a workspace-wide mode. A thin renderer over the engine.
 */
public class LineageView extends ViewPart {

	public static final String VIEW_ID = "com.humanfactor.emf.emodel.ui.lineageView";

	private Composite root;
	private StackLayout stack;
	private Composite content;
	private Composite emptyPage;
	private TreeViewer viewer;
	private Text filterText;
	private IProject currentProject;
	private ISelectionListener selectionListener;
	private IPartListener2 partListener;

	private boolean linkWithEditor;
	private boolean workspaceWide;
	private int sortColumn = 2; // Status, by default
	private boolean sortAscending = true;

	@Override
	public void createPartControl(Composite parent) {
		// A stack: the lineage table (content) when there is something to show, otherwise a getting-started
		// hint (emptyPage). refresh() picks the top control, so opening the view as the workflow home base
		// greets you with what to do next rather than a blank grid.
		root = new Composite(parent, SWT.NONE);
		stack = new StackLayout();
		root.setLayout(stack);

		content = new Composite(root, SWT.NONE);
		GridLayout layout = new GridLayout(1, false);
		layout.marginWidth = 0;
		layout.marginHeight = 0;
		layout.verticalSpacing = 2;
		content.setLayout(layout);

		filterText = new Text(content, SWT.SEARCH | SWT.ICON_SEARCH | SWT.ICON_CANCEL | SWT.BORDER);
		filterText.setMessage(Messages.lineage_filter_message);
		filterText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		filterText.addModifyListener(e -> {
			viewer.refresh();
			viewer.expandAll();
		});

		viewer = new TreeViewer(content, SWT.SINGLE | SWT.FULL_SELECTION | SWT.H_SCROLL | SWT.V_SCROLL | SWT.BORDER);
		viewer.getTree().setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		viewer.getTree().setHeaderVisible(true);
		viewer.getTree().setLinesVisible(true);
		viewer.setContentProvider(new LineageContentProvider());
		buildColumns();
		viewer.setComparator(new LineageComparator());
		viewer.addFilter(new StepFilter());
		viewer.addDoubleClickListener(new IDoubleClickListener() {
			public void doubleClick(DoubleClickEvent event) {
				onDoubleClick(((IStructuredSelection) event.getSelection()).getFirstElement());
			}
		});
		createContextMenu();

		selectionListener = new ISelectionListener() {
			public void selectionChanged(IWorkbenchPart part, org.eclipse.jface.viewers.ISelection selection) {
				if (linkWithEditor || workspaceWide) {
					return;
				}
				IProject project = SelectionProjects.fromSelection(selection);
				if (project != null && !project.equals(currentProject)) {
					currentProject = project;
					refresh();
				}
			}
		};
		getSite().getWorkbenchWindow().getSelectionService().addSelectionListener(selectionListener);

		partListener = new EditorLinkListener();
		getSite().getWorkbenchWindow().getPartService().addPartListener(partListener);

		emptyPage = createEmptyPage(root);
		stack.topControl = content;

		buildToolbar();
		buildViewMenu();
		refresh();
	}

	/** The getting-started page shown when there is no lineage to display — the view's home-base greeting. */
	private Composite createEmptyPage(Composite parent) {
		Composite page = new Composite(parent, SWT.NONE);
		GridLayout gl = new GridLayout(1, false);
		gl.marginWidth = 24;
		gl.marginHeight = 24;
		page.setLayout(gl);
		Link hint = new Link(page, SWT.WRAP);
		hint.setText(Messages.lineage_empty_hint);
		GridData gd = new GridData(SWT.FILL, SWT.TOP, true, false);
		gd.widthHint = 420;
		hint.setLayoutData(gd);
		hint.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				openStartHere();
			}
		});
		return page;
	}

	/** Open the Start Here front door (from the empty-state link) — create or adopt a model, then refresh. */
	private void openStartHere() {
		StartHereWizard wizard = new StartHereWizard();
		wizard.init(PlatformUI.getWorkbench(), StructuredSelection.EMPTY);
		new WizardDialog(getSite().getShell(), wizard).open();
		refresh();
	}

	// --- columns ---

	private void buildColumns() {
		column(Messages.lineage_col_step, 190, new ColumnLabelProvider() {
			@Override
			public String getText(Object element) {
				if (element instanceof ProjectOverview) {
					return ((ProjectOverview) element).overview.getModelName();
				}
				Step s = (Step) element;
				return s.getFrom() + " -> " + s.getTo();
			}

			@Override
			public Image getImage(Object element) {
				ISharedImages shared = PlatformUI.getWorkbench().getSharedImages();
				if (element instanceof ProjectOverview) {
					return shared.getImage(((ProjectOverview) element).overview.isIntegrityClean()
							? ISharedImages.IMG_OBJ_ELEMENT : ISharedImages.IMG_OBJS_ERROR_TSK);
				}
				return null;
			}
		});
		column(Messages.lineage_col_nsUri, 260, new ColumnLabelProvider() {
			@Override
			public String getText(Object element) {
				if (element instanceof ProjectOverview) {
					return NLS.bind(Messages.lineage_overview_versions,
							((ProjectOverview) element).overview.getVersions().size());
				}
				return ((Step) element).getNsUri();
			}
		});
		column(Messages.lineage_col_status, 90, new ColumnLabelProvider() {
			@Override
			public String getText(Object element) {
				if (element instanceof ProjectOverview) {
					Overview o = ((ProjectOverview) element).overview;
					return o.isIntegrityClean() ? Messages.lineage_integrity_ok
							: NLS.bind(Messages.lineage_integrity_violations, o.getIntegrityViolations());
				}
				return ((Step) element).getBadge().name();
			}

			@Override
			public Image getImage(Object element) {
				return element instanceof Step ? badgeImage(((Step) element)) : null;
			}
		});
		column(Messages.lineage_col_tests, 90, new ColumnLabelProvider() {
			@Override
			public String getText(Object element) {
				if (element instanceof ProjectOverview) {
					List<Step> steps = ((ProjectOverview) element).overview.getSteps();
					long tested = steps.stream().filter(Step::isTestExists).count();
					return NLS.bind(Messages.lineage_tests_summary, tested, steps.size());
				}
				return ((Step) element).isTestExists() ? Messages.lineage_tests_yes : Messages.lineage_tests_no;
			}
		});
	}

	private void column(String header, int width, ColumnLabelProvider provider) {
		TreeViewerColumn col = new TreeViewerColumn(viewer, SWT.NONE);
		final TreeColumn tc = col.getColumn();
		tc.setText(header);
		tc.setWidth(width);
		tc.setMoveable(true);
		col.setLabelProvider(provider);
		final int index = viewer.getTree().getColumnCount() - 1;
		tc.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				sortAscending = sortColumn == index ? !sortAscending : true;
				sortColumn = index;
				viewer.getTree().setSortColumn(tc);
				viewer.getTree().setSortDirection(sortAscending ? SWT.UP : SWT.DOWN);
				viewer.refresh();
			}
		});
	}

	private static Image badgeImage(Step step) {
		ISharedImages shared = PlatformUI.getWorkbench().getSharedImages();
		switch (step.getBadge()) {
		case MISSING:
		case GAP:
			return shared.getImage(ISharedImages.IMG_OBJS_WARN_TSK);
		case STUB:
			return shared.getImage(ISharedImages.IMG_OBJS_INFO_TSK);
		default:
			return shared.getImage(ISharedImages.IMG_OBJ_ELEMENT);
		}
	}

	// --- toolbar + view menu ---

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
		bar.add(action(Messages.lineage_action_exportSvg, ISharedImages.IMG_OBJ_FILE, this::exportSvg));
	}

	private void buildViewMenu() {
		IMenuManager menu = getViewSite().getActionBars().getMenuManager();
		Action link = new Action(Messages.lineage_action_linkWithEditor, IAction.AS_CHECK_BOX) {
			@Override
			public void run() {
				linkWithEditor = isChecked();
				if (linkWithEditor) {
					syncToActiveEditor();
				}
			}
		};
		Action wide = new Action(Messages.lineage_action_workspaceWide, IAction.AS_CHECK_BOX) {
			@Override
			public void run() {
				workspaceWide = isChecked();
				refresh();
			}
		};
		menu.add(link);
		menu.add(wide);

		// The whole-project actions that also live in the Cambium context submenu — hosted here too so the
		// view is the complete workflow home base. They run the same commands (no logic duplicated), scoped
		// to the view's target project.
		menu.add(new org.eclipse.jface.action.Separator());
		menu.add(action(Messages.lineage_action_generateModelCode, ISharedImages.IMG_OBJ_ELEMENT,
				() -> runProjectCommand("com.humanfactor.emf.emodel.ui.generateModelCode")));
		menu.add(action(Messages.lineage_action_writeEvolutionResource, ISharedImages.IMG_OBJ_ELEMENT,
				() -> runProjectCommand("com.humanfactor.emf.emodel.ui.writeEvolutionResource")));
		menu.add(action(Messages.lineage_action_split, ISharedImages.IMG_OBJ_FOLDER,
				() -> runProjectCommand("com.humanfactor.emf.emodel.ui.splitProject")));
	}

	/**
	 * Run one of the project-scoped Cambium commands against the view's {@link #targetProject()}, reusing the
	 * command's existing handler by supplying that project as the selection in a snapshot evaluation context
	 * (so the handler's {@code HandlerUtil.getCurrentSelection} resolves to it). Keeps a single implementation
	 * shared with the context-menu contribution.
	 */
	private void runProjectCommand(String commandId) {
		IProject project = targetProject();
		if (project == null) {
			return;
		}
		try {
			IHandlerService handlers = getSite().getService(IHandlerService.class);
			ICommandService commands = getSite().getService(ICommandService.class);
			Command command = commands.getCommand(commandId);
			IEvaluationContext context = new EvaluationContext(handlers.createContextSnapshot(false), project);
			StructuredSelection selection = new StructuredSelection(project);
			context.addVariable(ISources.ACTIVE_CURRENT_SELECTION_NAME, selection);
			context.addVariable(ISources.ACTIVE_MENU_SELECTION_NAME, selection);
			handlers.executeCommandInContext(new ParameterizedCommand(command, null), null, context);
			refresh();
		} catch (Exception e) {
			EModelStatus.error(EModelStatus.describe(e), e);
		}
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

	// --- context menu ---

	private void createContextMenu() {
		MenuManager manager = new MenuManager();
		manager.setRemoveAllWhenShown(true);
		manager.addMenuListener(this::fillContextMenu);
		Menu menu = manager.createContextMenu(viewer.getControl());
		viewer.getControl().setMenu(menu);
		getSite().registerContextMenu(manager, viewer);
	}

	private void fillContextMenu(IMenuManager manager) {
		Object element = ((IStructuredSelection) viewer.getSelection()).getFirstElement();
		if (!(element instanceof Step)) {
			return;
		}
		Step step = (Step) element;
		manager.add(new Action(Messages.lineage_action_openCopier) {
			@Override
			public void run() {
				openStepFile(step, true);
			}
		});
		manager.add(new Action(Messages.lineage_action_openMigrator) {
			@Override
			public void run() {
				openStepFile(step, false);
			}
		});
		manager.add(new Action(Messages.lineage_action_reveal) {
			@Override
			public void run() {
				revealStep(step);
			}
		});
	}

	/** The copier ({@code copier=true}) or migrator source file for a step, by the scaffold convention. */
	private IFile stepJavaFile(Step step, boolean copier) {
		try {
			EModelProjectContext ctx = EModelProjectContext.of(projectOf(step));
			String model = ctx.setting(EModelSettings.MODEL_NAME, "");
			// Copiers/migrators live in the migration project (under its base package) on a split — the same
			// location freeze-and-bump / new-migrator write to, via the shared EModelProjectContext derivations.
			String basePackage = ctx.migrationBasePackage();
			if (model.isEmpty() || basePackage == null || basePackage.isEmpty()) {
				return null;
			}
			MigratorSpec spec = new MigratorSpec().setModelName(model).setSourceVersion(step.getFrom())
					.setTargetVersion(step.getTo()).setBasePackage(basePackage);
			String suffix = Version.parse(step.getFrom()).classSuffix();
			String pkg = copier ? spec.getCopierPackage() : spec.getMigratorPackage();
			String cls = (copier ? spec.getCopierClassPrefix() : spec.getMigratorClassPrefix()) + suffix;
			// copierOutputDir() is absolute (the migration project's src on a split), so resolve the file by
			// workspace location — it may live in a sibling project, not the one the step belongs to.
			java.nio.file.Path javaFile = ctx.copierOutputDir().resolve(pkg.replace('.', '/') + "/" + cls + ".java");
			return ResourcesPlugin.getWorkspace().getRoot()
					.getFileForLocation(new org.eclipse.core.runtime.Path(javaFile.toString()));
		} catch (Exception e) {
			return null;
		}
	}

	private void openStepFile(Step step, boolean copier) {
		IFile file = stepJavaFile(step, copier);
		if (file != null && file.exists()) {
			try {
				IDE.openEditor(getSite().getPage(), file);
			} catch (Exception e) {
				// ignore — nothing to open
			}
		} else {
			org.eclipse.jface.dialogs.MessageDialog.openInformation(getSite().getShell(), Messages.dialogTitle,
					NLS.bind(Messages.lineage_open_notFound,
							copier ? Messages.lineage_action_openCopier : Messages.lineage_action_openMigrator));
		}
	}

	private void revealStep(Step step) {
		IFile copier = stepJavaFile(step, true);
		IResource target = copier != null && copier.exists() ? copier : ecoreResource(step);
		if (target != null) {
			BasicNewResourceWizard.selectAndReveal(target, getSite().getWorkbenchWindow());
		}
	}

	private IFile ecoreResource(Step step) {
		Overview overview = overviewOf(step);
		if (overview == null) {
			return null;
		}
		Path ecore = ecoreForVersion(overview, step.getTo());
		return ecore == null ? null : fileFor(projectOf(step), ecore);
	}

	// --- refresh / model ---

	private void refresh() {
		List<ProjectOverview> input = new ArrayList<ProjectOverview>();
		if (workspaceWide) {
			for (IProject project : ResourcesPlugin.getWorkspace().getRoot().getProjects()) {
				addOverview(input, project);
			}
		} else {
			addOverview(input, currentProject);
		}
		setPartName(!workspaceWide && currentProject != null
				? NLS.bind(Messages.lineage_partName_project, currentProject.getName())
				: Messages.lineage_partName);
		if (viewer != null && !viewer.getControl().isDisposed()) {
			viewer.setInput(input);
			viewer.expandAll();
		}
		if (stack != null && root != null && !root.isDisposed()) {
			stack.topControl = input.isEmpty() ? emptyPage : content;
			root.layout();
		}
	}

	private void addOverview(List<ProjectOverview> input, IProject project) {
		if (project == null || !project.isAccessible()) {
			return;
		}
		try {
			EModelProjectContext ctx = EModelProjectContext.of(project);
			Overview overview = LineageOverviewEngine.build(ctx.root(), ctx.settings());
			if (overview != null) {
				input.add(new ProjectOverview(project, overview));
			}
		} catch (Exception e) {
			// skip a project that can't be read
		}
	}

	private void syncToActiveEditor() {
		IEditorPart editor = getSite().getPage().getActiveEditor();
		if (editor != null) {
			IProject project = projectOfEditor(editor);
			if (project != null && !project.equals(currentProject)) {
				currentProject = project;
				refresh();
			}
		}
	}

	// --- actions (wizards, generate, export) ---

	private void openWizard(EModelWizardBase wizard) {
		if (targetProject() == null) {
			return;
		}
		wizard.init(PlatformUI.getWorkbench(), new StructuredSelection(targetProject()));
		new WizardDialog(getSite().getShell(), wizard).open();
		refresh();
	}

	private void generateRuntimeAdapter() {
		IProject project = targetProject();
		if (project == null) {
			return;
		}
		// Snapshot the project the generation writes into (the MIGRATION project for a split) so Undo takes back
		// exactly the generated files rather than falling through to the previous command.
		IProject undoTarget;
		try {
			undoTarget = RuntimeAdapterGenerator.prepareTargetProject(project);
		} catch (Exception e) {
			EModelStatus.error(NLS.bind(Messages.lineage_error_generateRuntimeAdapter, EModelStatus.describe(e)), e);
			return;
		}
		Throwable t = EngineProgress.runUndoable(PlatformUI.getWorkbench().getProgressService(), undoTarget,
				Messages.progress_generateRuntimeAdapter, Messages.progress_generateRuntimeAdapter,
				monitor -> RuntimeAdapterGenerator.generate(project));
		if (t != null && !(t instanceof InterruptedException)) {
			EModelStatus.error(NLS.bind(Messages.lineage_error_generateRuntimeAdapter, EModelStatus.describe(t)), t);
		}
	}

	private void generateMigrationTests() {
		IProject project = targetProject();
		if (project == null) {
			return;
		}
		java.util.concurrent.atomic.AtomicReference<java.util.List<Path>> out = new java.util.concurrent.atomic.AtomicReference<>();
		Throwable t = EngineProgress.runUndoable(PlatformUI.getWorkbench().getProgressService(), project,
				Messages.progress_generateMigrationTests, Messages.progress_generateMigrationTests,
				monitor -> out.set(MigrationTestGeneratorUI.generateMissing(project)));
		refresh();
		if (t instanceof InterruptedException) {
			return;
		}
		if (t != null) {
			EModelStatus.error(NLS.bind(Messages.lineage_error_generateMigrationTests, EModelStatus.describe(t)), t);
			return;
		}
		java.util.List<Path> written = out.get();
		org.eclipse.jface.dialogs.MessageDialog.openInformation(getSite().getShell(), Messages.dialogTitle,
				written.isEmpty() ? Messages.gen_info_noMissingTests
						: NLS.bind(Messages.gen_info_testsGenerated, written.size()));
	}

	private void batchUpgrade() {
		IProject project = targetProject();
		if (project == null) {
			return;
		}
		try {
			EModelProjectContext ctx = EModelProjectContext.of(project);
			// The configurer lives in the split's dedicated runtime project (under its own package for native
			// PDE) — resolve where + how it's named, so the preflight + launch address the right project.
			RuntimeAdapterGenerator.RuntimeCoordinates coords = RuntimeAdapterGenerator.coordinates(project);
			String defaultConfigurer = coords.configurerFqn();
			IProject classpathProject = coords.classpathProject;
			String defaultExt = ctx.modelFileBaseName();
			BatchUpgradeDialog dialog = new BatchUpgradeDialog(getSite().getShell(), defaultConfigurer, defaultExt);
			if (dialog.open() == org.eclipse.jface.window.Window.OK) {
				String configurer = dialog.configurer();
				// Preflight the configurer the launched CLI will load, so a "not generated yet" case is caught
				// with a fixable dialog instead of a console-only failure (mirrors Write Evolution).
				if (com.humanfactor.emf.emodel.ui.commands.JdtTypeCheck.missing(classpathProject, configurer)) {
					offerToGenerateConfigurer(project, configurer, defaultConfigurer);
					return;
				}
				BatchUpgradeLauncher.launch(classpathProject, configurer, dialog.input(), dialog.output(),
						dialog.ext(), dialog.strict());
			}
		} catch (Exception e) {
			EModelStatus.error(NLS.bind(Messages.lineage_error_batchUpgrade, e.getMessage()), e);
		}
	}

	/**
	 * The configurer the Batch Upgrade would load is not on the classpath. If it is the default (generatable)
	 * {@code <Model>BatchUpgradeConfigurer}, offer to generate the runtime adapter; otherwise (a custom class)
	 * explain that it was not found. Either way the launch is not run — the developer fixes the cause first.
	 */
	private void offerToGenerateConfigurer(IProject project, String configurer, String defaultConfigurer) {
		org.eclipse.swt.widgets.Shell shell = getSite().getShell();
		if (!configurer.isEmpty() && configurer.equals(defaultConfigurer)) {
			if (org.eclipse.jface.dialogs.MessageDialog.openQuestion(shell, "Cambium: Batch Upgrade",
					"The batch-upgrade configurer\n    " + configurer + "\nhas not been generated, so Batch Upgrade "
							+ "cannot run yet.\n\nGenerate the runtime adapter now? (You will then need to build the "
							+ "project before running Batch Upgrade.)")) {
				try {
					IProject undoTarget = RuntimeAdapterGenerator.prepareTargetProject(project);
					Throwable t = EngineProgress.runUndoable(PlatformUI.getWorkbench().getProgressService(), undoTarget,
							Messages.progress_generateRuntimeAdapter, Messages.progress_generateRuntimeAdapter,
							monitor -> RuntimeAdapterGenerator.generate(project));
					if (t != null && !(t instanceof InterruptedException)) {
						EModelStatus.error("Could not generate the runtime adapter: " + EModelStatus.describe(t), t);
						return;
					}
					org.eclipse.jface.dialogs.MessageDialog.openInformation(shell, "Cambium: Batch Upgrade",
							"Generated the runtime adapter (" + configurer + ").\n\nBuild the project, then run Batch "
									+ "Upgrade again.");
				} catch (Exception e) {
					EModelStatus.error("Could not generate the runtime adapter: " + EModelStatus.describe(e), e);
				}
			}
		} else {
			org.eclipse.jface.dialogs.MessageDialog.openError(shell, "Cambium: Batch Upgrade",
					"The configurer\n    " + configurer + "\nwas not found on the project's classpath. Generate the "
							+ "runtime adapter (its default is " + defaultConfigurer + "), or correct the class name, "
							+ "then run Batch Upgrade again.");
		}
	}

	private void exportMermaid() {
		ProjectOverview selected = firstOverview();
		if (selected == null) {
			return;
		}
		export(selected, "-Lineage.generated.md", Messages.progress_exportMermaid, Messages.lineage_error_mermaid,
				o -> LineageDocEngine.generate(o.getModelName(), o.getOrderedEcores()));
	}

	private void exportSvg() {
		ProjectOverview selected = firstOverview();
		if (selected == null) {
			return;
		}
		export(selected, "-Lineage.generated.svg", Messages.progress_exportSvg, Messages.lineage_error_svg,
				LineageSvgEngine::generate);
	}

	/** Renders an overview to a document, possibly throwing a checked exception (unlike {@code Function}). */
	@FunctionalInterface
	private interface OverviewRenderer {
		String render(Overview overview) throws Exception;
	}

	private void export(ProjectOverview selected, String suffix, String task, String errorKey,
			OverviewRenderer renderer) {
		IProject project = selected.project;
		Overview overview = selected.overview;
		java.util.concurrent.atomic.AtomicReference<IFile> fileRef = new java.util.concurrent.atomic.AtomicReference<>();
		Throwable t = EngineProgress.runUndoable(PlatformUI.getWorkbench().getProgressService(), project, task, task,
				monitor -> {
			String doc = renderer.render(overview);
			IFile file = project.getFile(overview.getModelName() + suffix);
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
			EModelStatus.error(NLS.bind(errorKey, EModelStatus.describe(t)), t);
			return;
		}
		try {
			IDE.openEditor(getSite().getPage(), fileRef.get());
		} catch (Exception e) {
			// the file was written; failing to open it is non-fatal
		}
	}

	// --- navigation ---

	private void onDoubleClick(Object element) {
		if (element instanceof Step) {
			Overview overview = overviewOf((Step) element);
			Path ecore = overview == null ? null : ecoreForVersion(overview, ((Step) element).getTo());
			if (ecore != null) {
				openFile(projectOf((Step) element), ecore);
			}
		} else if (element instanceof ProjectOverview) {
			ProjectOverview po = (ProjectOverview) element;
			if (!po.overview.getOrderedEcores().isEmpty()) {
				openFile(po.project, po.overview.getOrderedEcores().get(po.overview.getOrderedEcores().size() - 1));
			}
		}
	}

	private Path ecoreForVersion(Overview overview, String version) {
		for (int i = 0; i < overview.getVersions().size() && i < overview.getOrderedEcores().size(); i++) {
			if (overview.getVersions().get(i).equals(version)) {
				return overview.getOrderedEcores().get(i);
			}
		}
		return null;
	}

	private void openFile(IProject project, Path absolute) {
		IFile file = fileFor(project, absolute);
		try {
			if (file != null && file.exists()) {
				IDE.openEditor(getSite().getPage(), file);
			}
		} catch (Exception ignored) {
		}
	}

	private static IFile fileFor(IProject project, Path absolute) {
		if (project == null || absolute == null) {
			return null;
		}
		try {
			Path base = new File(project.getLocation().toOSString()).toPath();
			String relative = base.relativize(absolute).toString().replace('\\', '/');
			return project.getFile(relative);
		} catch (Exception e) {
			return null;
		}
	}

	// --- selection helpers ---

	/** The project a step belongs to (its owning ProjectOverview's project). */
	private IProject projectOf(Step step) {
		Object[] roots = ((LineageContentProvider) viewer.getContentProvider()).roots();
		for (Object root : roots) {
			ProjectOverview po = (ProjectOverview) root;
			if (po.overview.getSteps().contains(step)) {
				return po.project;
			}
		}
		return currentProject;
	}

	private Overview overviewOf(Step step) {
		Object[] roots = ((LineageContentProvider) viewer.getContentProvider()).roots();
		for (Object root : roots) {
			ProjectOverview po = (ProjectOverview) root;
			if (po.overview.getSteps().contains(step)) {
				return po.overview;
			}
		}
		return null;
	}

	/** The project the toolbar actions act on: the selected project, or the single visible one. */
	private IProject targetProject() {
		if (currentProject != null) {
			return currentProject;
		}
		Object[] roots = ((LineageContentProvider) viewer.getContentProvider()).roots();
		return roots.length == 1 ? ((ProjectOverview) roots[0]).project : null;
	}

	private ProjectOverview firstOverview() {
		Object selected = ((IStructuredSelection) viewer.getSelection()).getFirstElement();
		if (selected instanceof ProjectOverview) {
			return (ProjectOverview) selected;
		}
		if (selected instanceof Step) {
			for (Object root : ((LineageContentProvider) viewer.getContentProvider()).roots()) {
				if (((ProjectOverview) root).overview.getSteps().contains(selected)) {
					return (ProjectOverview) root;
				}
			}
		}
		Object[] roots = ((LineageContentProvider) viewer.getContentProvider()).roots();
		return roots.length > 0 ? (ProjectOverview) roots[0] : null;
	}

	private static IProject projectOfEditor(IEditorPart editor) {
		if (editor != null && editor.getEditorInput() instanceof IFileEditorInput) {
			return ((IFileEditorInput) editor.getEditorInput()).getFile().getProject();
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
		if (partListener != null) {
			getSite().getWorkbenchWindow().getPartService().removePartListener(partListener);
		}
		super.dispose();
	}

	// --- link-with-editor ---

	private final class EditorLinkListener implements IPartListener2 {
		@Override
		public void partActivated(IWorkbenchPartReference ref) {
			if (!linkWithEditor || workspaceWide) {
				return;
			}
			IWorkbenchPart part = ref.getPart(false);
			if (part instanceof IEditorPart) {
				IProject project = projectOfEditor((IEditorPart) part);
				if (project != null && !project.equals(currentProject)) {
					currentProject = project;
					refresh();
				}
			}
		}

		@Override
		public void partBroughtToTop(IWorkbenchPartReference ref) {
			partActivated(ref);
		}
	}

	// --- filter + sort + content ---

	/** Keeps steps whose text matches the filter box; project roots always show. */
	private final class StepFilter extends ViewerFilter {
		@Override
		public boolean select(Viewer viewer, Object parentElement, Object element) {
			String needle = filterText == null ? "" : filterText.getText().trim().toLowerCase();
			if (needle.isEmpty() || !(element instanceof Step)) {
				return true;
			}
			Step s = (Step) element;
			String hay = (s.getFrom() + " " + s.getTo() + " " + s.getNsUri() + " " + s.getBadge().name() + " "
					+ (s.isTestExists() ? "tested" : "no test")).toLowerCase();
			return hay.contains(needle);
		}
	}

	/** Sorts step siblings by the header-selected column; project roots by model name. */
	private final class LineageComparator extends ViewerComparator {
		@Override
		public int compare(Viewer viewer, Object e1, Object e2) {
			if (e1 instanceof ProjectOverview && e2 instanceof ProjectOverview) {
				return ((ProjectOverview) e1).overview.getModelName()
						.compareToIgnoreCase(((ProjectOverview) e2).overview.getModelName());
			}
			if (e1 instanceof Step && e2 instanceof Step) {
				int cmp = compareSteps((Step) e1, (Step) e2);
				return sortAscending ? cmp : -cmp;
			}
			return 0;
		}

		private int compareSteps(Step a, Step b) {
			switch (sortColumn) {
			case 1:
				return a.getNsUri().compareToIgnoreCase(b.getNsUri());
			case 2:
				return a.getBadge().compareTo(b.getBadge());
			case 3:
				return Boolean.compare(a.isTestExists(), b.isTestExists());
			default:
				try {
					return Version.parse(a.getFrom()).compareTo(Version.parse(b.getFrom()));
				} catch (Exception e) {
					return a.getFrom().compareTo(b.getFrom());
				}
			}
		}
	}

	/** Tree content: project overviews -> steps. */
	private static final class LineageContentProvider implements ITreeContentProvider, IStructuredContentProvider {
		private Object[] roots = new Object[0];

		Object[] roots() {
			return roots;
		}

		@Override
		public void inputChanged(Viewer viewer, Object oldInput, Object newInput) {
			roots = newInput instanceof List ? ((List<?>) newInput).toArray() : new Object[0];
		}

		public Object[] getElements(Object input) {
			return input instanceof List ? ((List<?>) input).toArray() : new Object[0];
		}

		public Object[] getChildren(Object parent) {
			return parent instanceof ProjectOverview ? ((ProjectOverview) parent).overview.getSteps().toArray()
					: new Object[0];
		}

		public Object getParent(Object element) {
			return null;
		}

		public boolean hasChildren(Object element) {
			return element instanceof ProjectOverview && !((ProjectOverview) element).overview.getSteps().isEmpty();
		}
	}

	/** A model overview paired with the project it came from (so workspace-wide rows know their project). */
	private static final class ProjectOverview {
		final IProject project;
		final Overview overview;

		ProjectOverview(IProject project, Overview overview) {
			this.project = project;
			this.overview = overview;
		}
	}
}
