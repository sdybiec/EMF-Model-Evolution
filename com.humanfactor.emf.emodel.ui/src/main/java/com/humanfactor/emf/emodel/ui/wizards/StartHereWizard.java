package com.humanfactor.emf.emodel.ui.wizards;

import java.util.function.Supplier;

import org.eclipse.jface.dialogs.IMessageProvider;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.wizard.IWizard;
import org.eclipse.jface.wizard.IWizardNode;
import org.eclipse.jface.wizard.Wizard;
import org.eclipse.jface.wizard.WizardSelectionPage;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.ui.INewWizard;
import org.eclipse.ui.IWorkbench;

import com.humanfactor.emf.tools.spec.EModelProjectSpec;

import com.humanfactor.emf.emodel.ui.EModelImages;
import com.humanfactor.emf.emodel.ui.Messages;

/**
 * The <b>Start Here</b> front door: a single decision page that asks "what do you want to do?" and routes
 * to the right authoring wizard with the paved defaults — the enacted first fork of the
 * <a href="../../../../../../../../../docs/GOLDEN-PATHS.md">Golden Paths</a> decision tree (green-field
 * <i>new</i> vs brown-field <i>adopt</i> vs the <i>evolve</i> loop). Each choice reuses an existing wizard
 * unchanged (via an {@link IWizardNode}); the only nudge is that arriving here pre-selects Adopt's
 * recommended Strategy&nbsp;B. A prototype: it adds a route in front of the wizards, it does not replace them
 * (each stays independently launchable).
 */
public class StartHereWizard extends Wizard implements INewWizard {

	private IWorkbench workbench;
	private IStructuredSelection selection;

	public StartHereWizard() {
		setWindowTitle(Messages.startHere_windowTitle);
		setDefaultPageImageDescriptor(EModelImages.wizardBanner("wizard-new-project.svg"));
		// A one-page selection wizard: force Next/Back so the container can step into the chosen sub-wizard.
		setForcePreviousAndNextButtons(true);
	}

	@Override
	public void init(IWorkbench workbench, IStructuredSelection selection) {
		this.workbench = workbench;
		this.selection = selection;
	}

	@Override
	public void addPages() {
		addPage(new StartHerePage(workbench, selection));
	}

	@Override
	public boolean performFinish() {
		// The real work happens in the routed sub-wizard's performFinish; reaching here means no route was
		// entered, so there is nothing to do.
		return true;
	}
}

/** The single routing page: a radio per journey, each backed by a lazily-created sub-wizard. */
class StartHerePage extends WizardSelectionPage {

	private final IWorkbench workbench;
	private final IStructuredSelection selection;

	StartHerePage(IWorkbench workbench, IStructuredSelection selection) {
		super("cambiumStartHere");
		this.workbench = workbench;
		this.selection = selection;
		setTitle(Messages.startHere_pageTitle);
		setDescription(Messages.startHere_pageDescription);
	}

	@Override
	public void createControl(Composite parent) {
		Composite root = new Composite(parent, SWT.NONE);
		root.setLayout(new GridLayout(1, false));

		// Evaluate first: provision the worked Extended Library example — no commitment, nothing of the
		// developer's own touched. The penalty-free front of the funnel.
		addChoice(root, Messages.startHere_example_label, Messages.startHere_example_blurb,
				node(() -> initNewWizard(new ExtLibraryExampleWizard())));

		// Green-field: a brand-new evolvable model (the selection is irrelevant here), paving the defaults —
		// Maven packaging and a dynamic (.ecore-only) model.
		addChoice(root, Messages.startHere_new_label, Messages.startHere_new_blurb, node(() -> {
			NewEModelProjectWizard w = new NewEModelProjectWizard();
			w.init(workbench, selection);
			w.setRecommendedPackaging(EModelProjectSpec.PackagingStyle.MAVEN);
			w.setRecommendGenerated(false);
			return w;
		}));

		// Brown-field: adopt an existing EMF model, pre-picking the recommended Strategy B (reversion).
		addChoice(root, Messages.startHere_adopt_label, Messages.startHere_adopt_blurb, node(() -> {
			AdoptWizard w = new AdoptWizard();
			w.init(workbench, selection);
			w.setRecommendReversion(true);
			return w;
		}));

		// The evolve loop: cut the next version of an existing Cambium model.
		addChoice(root, Messages.startHere_evolve_label, Messages.startHere_evolve_blurb,
				node(() -> initNewWizard(new FreezeAndBumpWizard())));

		// The remaining journeys are not project-creation steps, so they route nowhere — they point the
		// developer at the coding task (consume) or the action on an existing project (bulk upgrade).
		Label separator = new Label(root, SWT.NONE);
		separator.setText(Messages.startHere_info_separator);
		GridData sepData = new GridData(SWT.FILL, SWT.TOP, true, false);
		sepData.verticalIndent = 8;
		separator.setLayoutData(sepData);

		addInfoChoice(root, Messages.startHere_consume_label, Messages.startHere_consume_blurb);
		addInfoChoice(root, Messages.startHere_bulk_label, Messages.startHere_bulk_blurb);

		setControl(root);
		setPageComplete(false);
	}

	private INewWizard initNewWizard(INewWizard wizard) {
		wizard.init(workbench, selection);
		return wizard;
	}

	/** A labelled radio + wrapped description; selecting it routes the wizard to {@code node} (Next enabled). */
	private void addChoice(Composite parent, String label, String blurb, IWizardNode node) {
		Button radio = new Button(parent, SWT.RADIO);
		radio.setText(label);
		radio.addListener(SWT.Selection, e -> {
			if (radio.getSelection()) {
				setSelectedNode(node);
				setPageComplete(true);
				setMessage(null);
			}
		});
		blurb(parent, blurb);
	}

	/**
	 * A choice for a journey that is <em>not</em> a project-creation step (consume, bulk upgrade): it routes
	 * nowhere, so selecting it leaves Next disabled and surfaces a pointer message; the wrapped description
	 * carries the paved sequence to follow, then Cancel.
	 */
	private void addInfoChoice(Composite parent, String label, String blurb) {
		Button radio = new Button(parent, SWT.RADIO);
		radio.setText(label);
		radio.addListener(SWT.Selection, e -> {
			if (radio.getSelection()) {
				setSelectedNode(null); // no route → Next stays disabled
				setPageComplete(false);
				setMessage(Messages.startHere_info_message, IMessageProvider.INFORMATION);
			}
		});
		blurb(parent, blurb);
	}

	/** The wrapped, indented description shown under a choice's radio. */
	private static void blurb(Composite parent, String text) {
		Label desc = new Label(parent, SWT.WRAP);
		desc.setText(text);
		GridData gd = new GridData(SWT.FILL, SWT.TOP, true, false);
		gd.horizontalIndent = 22;
		gd.widthHint = 460;
		desc.setLayoutData(gd);
	}

	private static IWizardNode node(Supplier<IWizard> factory) {
		return new JourneyNode(factory);
	}

	/** Wraps a lazily-created (and cached) sub-wizard so {@link WizardSelectionPage} can step into it. */
	private static final class JourneyNode implements IWizardNode {

		private final Supplier<IWizard> factory;
		private IWizard wizard;

		JourneyNode(Supplier<IWizard> factory) {
			this.factory = factory;
		}

		@Override
		public IWizard getWizard() {
			if (wizard == null) {
				wizard = factory.get();
			}
			return wizard;
		}

		@Override
		public boolean isContentCreated() {
			return wizard != null;
		}

		@Override
		public Point getExtent() {
			return new Point(-1, -1); // unknown; the container sizes to the sub-wizard's pages
		}

		@Override
		public void dispose() {
			if (wizard != null) {
				wizard.dispose();
			}
		}
	}
}
