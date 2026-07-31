package com.humanfactor.emf.emodel.ui.decorators;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IResourceChangeEvent;
import org.eclipse.core.resources.IResourceChangeListener;
import org.eclipse.core.resources.IResourceDelta;
import org.eclipse.core.resources.IResourceDeltaVisitor;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.jface.resource.ImageDescriptor;
import org.eclipse.jface.viewers.IDecoration;
import org.eclipse.jface.viewers.ILightweightLabelDecorator;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.LabelProviderChangedEvent;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.widgets.Display;

import com.humanfactor.emf.emodel.ui.EModelImages;
import com.humanfactor.emf.emodel.ui.EModelProjects;
import com.humanfactor.emf.emodel.ui.Messages;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.EModelSettings.Role;

/**
 * The at-a-glance mark that a workspace project has adopted the EModel framework: a small Cambium badge
 * overlaid on the project's icon in the Project/Package Explorer and Navigator, followed by a
 * {@code [Cambium · v<tip>]} suffix naming the lineage's latest version. A lightweight decorator — so it
 * honors the user's <b>Preferences &rsaquo; General &rsaquo; Appearance &rsaquo; Label Decorations</b>
 * toggle for free — that decorates exactly the projects {@link EModelProjects#isEModelProject(IProject)
 * the tooling considers EModel projects}, the same predicate that gates the Cambium menu, so the mark and
 * the available actions always agree.
 *
 * <p>The badge sits in the <b>bottom-right</b> quadrant — the only free corner: the platform overlays its
 * error/warning ticks bottom-left, M2E marks Maven top-left, and Eclipse puts the project-type overlay
 * top-right. These carry different information — identity here, health/type there — and must not collide.
 * The tip version comes from the living tip Ecore's nsURI, so it is cached per project (keyed by the
 * project, {@code ""} standing for "computed, no version yet") rather than recomputed on every paint.
 *
 * <p>To stay live, the decorator listens for workspace changes and refreshes — evicting the cached tip
 * and firing a label update — only the projects whose adoption signal or lineage could have moved: a
 * project opening, closing, or being created/removed; an edit under its {@code .settings/} folder (where
 * the Cambium {@code .prefs} that {@link EModelSettings#namesAModel() names the model} lives); or an
 * {@code .ecore} added or removed (a new version, so the tip moves).
 */
public class EModelProjectDecorator extends LabelProvider implements ILightweightLabelDecorator {

	/** Must match the {@code org.eclipse.ui.decorators} id in {@code plugin.xml}. */
	public static final String ID = "com.humanfactor.emf.emodel.ui.projectDecorator";

	/** Per-project cached tip version; {@code ""} means "computed: no versioned corpus"; absent means unknown. */
	private final Map<IProject, String> tipCache = new ConcurrentHashMap<IProject, String>();

	private final IResourceChangeListener listener = new AdoptionListener();

	public EModelProjectDecorator() {
		ResourcesPlugin.getWorkspace().addResourceChangeListener(listener, IResourceChangeEvent.POST_CHANGE);
	}

	@Override
	public void decorate(Object element, IDecoration decoration) {
		if (!(element instanceof IProject)) {
			return;
		}
		IProject project = (IProject) element;
		Role role = EModelProjects.role(project);
		if (role == null) {
			return; // not part of a Cambium-managed group
		}
		ImageDescriptor overlay = EModelImages.descriptor("icons/cambium-ovr.svg");
		if (overlay != null) {
			decoration.addOverlay(overlay, IDecoration.BOTTOM_RIGHT);
		}
		// The living project shows the lineage tip version; a legacy/migration sibling shows its role (it has no
		// tip of its own), so all three wear the Cambium badge and read as one group with each project's part named.
		if (role == Role.LEGACY) {
			decoration.addSuffix(Messages.decorator_legacySuffix);
			return;
		}
		if (role == Role.MIGRATION) {
			decoration.addSuffix(Messages.decorator_migrationSuffix);
			return;
		}
		String tip = tipCache.get(project);
		if (tip == null) {
			String computed = EModelProjects.tipVersion(project);
			tip = computed == null ? "" : computed;
			tipCache.put(project, tip);
		}
		// Always name the framework, so the mark is visible even before a tip version is resolvable (a
		// freshly-adopted, still version-free tip); append the version once there is one.
		decoration.addSuffix(tip.isEmpty() ? Messages.decorator_suffix
				: NLS.bind(Messages.decorator_tipSuffix, tip));
	}

	@Override
	public void dispose() {
		ResourcesPlugin.getWorkspace().removeResourceChangeListener(listener);
		tipCache.clear();
		super.dispose();
	}

	/** Refreshes the label of every project whose adoption signal or lineage a delta could have changed. */
	private final class AdoptionListener implements IResourceChangeListener {

		@Override
		public void resourceChanged(IResourceChangeEvent event) {
			IResourceDelta root = event.getDelta();
			if (root == null) {
				return;
			}
			final List<IProject> affected = new ArrayList<IProject>();
			try {
				root.accept(new IResourceDeltaVisitor() {
					@Override
					public boolean visit(IResourceDelta delta) {
						IResource resource = delta.getResource();
						if (resource.getType() == IResource.PROJECT) {
							// Open/close/create/remove all move the signal; always re-evaluate the project.
							if (delta.getKind() != IResourceDelta.CHANGED
									|| (delta.getFlags() & (IResourceDelta.OPEN | IResourceDelta.DESCRIPTION)) != 0) {
								add(affected, (IProject) resource);
							}
							return true; // descend to catch .settings / .ecore changes below
						}
						if (resource.getType() == IResource.FILE) {
							String ext = resource.getFileExtension();
							// A .settings/*.prefs edit can add or clear the Cambium .prefs (adoption + identity).
							if ("prefs".equals(ext) && resource.getParent() != null
									&& ".settings".equals(resource.getParent().getName())) {
								add(affected, resource.getProject());
							} else if ("ecore".equals(ext) && (delta.getKind() == IResourceDelta.ADDED
									|| delta.getKind() == IResourceDelta.REMOVED)) {
								// A version added or removed moves the tip.
								add(affected, resource.getProject());
							}
						}
						return true;
					}
				});
			} catch (Exception e) {
				return; // a best-effort refresh; a failed visit simply leaves labels until the next event
			}
			if (!affected.isEmpty()) {
				fireRefresh(affected);
			}
		}

		private void add(List<IProject> affected, IProject project) {
			if (project != null && !affected.contains(project)) {
				affected.add(project);
			}
		}

		private void fireRefresh(final List<IProject> affected) {
			Display.getDefault().asyncExec(new Runnable() {
				@Override
				public void run() {
					for (IProject project : affected) {
						tipCache.remove(project); // recompute the tip on the next decorate()
					}
					fireLabelProviderChanged(new LabelProviderChangedEvent(EModelProjectDecorator.this,
							affected.toArray()));
				}
			});
		}
	}
}
