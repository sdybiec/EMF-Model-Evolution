package com.humanfactor.emf.emodel.ui.decorators;

import java.util.ArrayList;
import java.util.List;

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
import org.eclipse.swt.widgets.Display;

import com.humanfactor.emf.emodel.ui.EModelImages;
import com.humanfactor.emf.emodel.ui.EModelProjects;
import com.humanfactor.emf.tools.EModelSettings;

/**
 * The at-a-glance mark that a workspace project has adopted the EModel framework: a small Cambium badge
 * overlaid on the project's icon in the Project/Package Explorer and Navigator. A lightweight decorator —
 * so it honors the user's <b>Preferences &rsaquo; General &rsaquo; Appearance &rsaquo; Label Decorations</b>
 * toggle for free — that decorates exactly the projects {@link EModelProjects#isEModelProject(IProject)
 * the tooling considers EModel projects}, the same predicate that gates the Cambium menu, so the mark and
 * the available actions always agree.
 *
 * <p>The badge sits in the <b>bottom-left</b> quadrant, leaving the bottom-right free for the platform's
 * error/warning marker overlays: the two carry different information — identity here, health there — and
 * must not collide. To stay live without a per-paint file read, the decorator listens for workspace
 * changes and refreshes only the projects whose adoption signal could have moved: a project opening,
 * closing, or being created/removed, or an edit under its {@code .settings/} folder (where the Cambium
 * {@code .prefs} that {@link EModelSettings#namesAModel() names the model} lives).
 */
public class EModelProjectDecorator extends LabelProvider implements ILightweightLabelDecorator {

	/** Must match the {@code org.eclipse.ui.decorators} id in {@code plugin.xml}. */
	public static final String ID = "com.humanfactor.emf.emodel.ui.projectDecorator";

	private final IResourceChangeListener listener = new AdoptionListener();

	public EModelProjectDecorator() {
		ResourcesPlugin.getWorkspace().addResourceChangeListener(listener, IResourceChangeEvent.POST_CHANGE);
	}

	@Override
	public void decorate(Object element, IDecoration decoration) {
		if (element instanceof IProject && EModelProjects.isEModelProject((IProject) element)) {
			ImageDescriptor overlay = EModelImages.descriptor("icons/cambium-ovr.svg");
			if (overlay != null) {
				decoration.addOverlay(overlay, IDecoration.BOTTOM_LEFT);
			}
		}
	}

	@Override
	public void dispose() {
		ResourcesPlugin.getWorkspace().removeResourceChangeListener(listener);
		super.dispose();
	}

	/** Refreshes the label of every project whose adoption signal a delta could have changed. */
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
							return true; // descend to catch .settings edits below
						}
						// An edit under .settings/ can add or clear the Cambium .prefs — re-evaluate the owner.
						if (resource.getType() == IResource.FILE && "prefs".equals(resource.getFileExtension())
								&& resource.getParent() != null && ".settings".equals(resource.getParent().getName())) {
							add(affected, resource.getProject());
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
			final Display display = Display.getDefault();
			display.asyncExec(new Runnable() {
				@Override
				public void run() {
					fireLabelProviderChanged(new LabelProviderChangedEvent(EModelProjectDecorator.this,
							affected.toArray()));
				}
			});
		}
	}
}
