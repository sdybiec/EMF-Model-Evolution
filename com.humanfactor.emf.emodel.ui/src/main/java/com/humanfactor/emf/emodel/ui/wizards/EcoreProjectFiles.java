package com.humanfactor.emf.emodel.ui.wizards;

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
import org.eclipse.jface.viewers.ITreeContentProvider;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.Viewer;
import org.eclipse.jface.viewers.ViewerFilter;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.ISharedImages;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.dialogs.ElementTreeSelectionDialog;

import com.humanfactor.emf.emodel.ui.Messages;

/**
 * Shared helpers for the wizard pages that take a project-relative {@code .ecore} path — Adopt and
 * Freeze-and-Bump. Instead of each page hard-coding a default like
 * {@code src/main/resources/model/model.ecore}, they {@link #scan} the project for candidate models and
 * offer a {@link #browse} dialog scoped to the project. (New Migrator does not use these: it resolves
 * its source/target Ecores from the discovered corpus versions, not a free-text path.)
 */
final class EcoreProjectFiles {

	private EcoreProjectFiles() {
	}

	/**
	 * All {@code .ecore} files in the project (skipping build output), best candidate first: paths under
	 * a {@code model} folder — where the living schema conventionally lives — sort ahead of the rest,
	 * then shorter paths, then alphabetically.
	 */
	static List<String> scan(IProject project) {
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
		ecores.sort(Comparator.comparingInt(EcoreProjectFiles::modelFolderRank).thenComparingInt(String::length)
				.thenComparing(Function.identity()));
		return ecores;
	}

	/**
	 * Opens a project-scoped tree dialog filtered to {@code .ecore} files and returns the chosen
	 * project-relative path, or {@code null} if the dialog was cancelled.
	 */
	static String browse(Shell shell, IProject project) {
		ElementTreeSelectionDialog dialog = new ElementTreeSelectionDialog(shell, new ResourceLabelProvider(),
				new ResourceContentProvider());
		dialog.setTitle(Messages.ecore_browse_title);
		dialog.setMessage(Messages.ecore_browse_message);
		dialog.setInput(project);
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
				: new Status(IStatus.ERROR, "com.humanfactor.emf.emodel.ui", Messages.ecore_browse_selectEcore));
		if (dialog.open() == Window.OK && dialog.getFirstResult() instanceof IFile) {
			return ((IFile) dialog.getFirstResult()).getProjectRelativePath().toString();
		}
		return null;
	}

	/**
	 * The project-relative path of the project's {@code plugin.xml}, so the wiring targets the file that
	 * actually exists rather than a hard-coded default. Honours {@code preferred} when it points at an
	 * existing file; otherwise detects the {@code plugin.xml} the project ships — a Maven-bundle project
	 * keeps it under {@code src/main/resources/}, a classic PDE plugin at the root — falling back to
	 * {@code preferred} (which the user can still edit in the field) when none is found. A Maven project (a
	 * {@code pom.xml} and no bundle manifest at its root) falls back to {@code src/main/resources/plugin.xml}
	 * instead of the default root path, which is not on its runtime classpath.
	 */
	static String pluginXml(IProject project, String preferred) {
		if (project == null) {
			return preferred;
		}
		if (preferred != null && !preferred.trim().isEmpty() && project.getFile(preferred).exists()) {
			return preferred;
		}
		for (String candidate : new String[] { "src/main/resources/plugin.xml", "plugin.xml" }) {
			if (project.getFile(candidate).exists()) {
				return candidate;
			}
		}
		boolean maven = project.getFile("pom.xml").exists() && !project.getFile("META-INF/MANIFEST.MF").exists();
		if (maven && "plugin.xml".equals(preferred == null ? null : preferred.trim())) {
			return "src/main/resources/plugin.xml";
		}
		return preferred;
	}

	/** 0 for paths under a {@code model} folder (the likely living model), 1 otherwise. */
	private static int modelFolderRank(String path) {
		String p = path.replace('\\', '/').toLowerCase();
		return p.contains("/model/") || p.startsWith("model/") ? 0 : 1;
	}

	/**
	 * A minimal {@link IResource} tree content provider for the browse dialog. Deliberately does NOT use
	 * {@code org.eclipse.ui.model.WorkbenchContentProvider}: that package is a plain export in the real
	 * Eclipse platform but is marked a mandatory split package in the Maven-Central workbench jar, so
	 * bnd stamps the generated import with a {@code ui.workbench=split} attribute that never wires at
	 * runtime (NoClassDefFoundError on Browse). Walking {@link IContainer#members()} needs only
	 * {@code org.eclipse.core.resources}, which wires cleanly.
	 */
	private static final class ResourceContentProvider implements ITreeContentProvider {

		public Object[] getElements(Object inputElement) {
			return getChildren(inputElement);
		}

		public Object[] getChildren(Object parentElement) {
			if (parentElement instanceof IContainer) {
				try {
					return ((IContainer) parentElement).members();
				} catch (CoreException e) {
					// unreadable container — no children
				}
			}
			return new Object[0];
		}

		public Object getParent(Object element) {
			return element instanceof IResource ? ((IResource) element).getParent() : null;
		}

		public boolean hasChildren(Object element) {
			return getChildren(element).length > 0;
		}
	}

	/** Resource name + a shared folder/file icon; the workbench-free counterpart to WorkbenchLabelProvider. */
	private static final class ResourceLabelProvider extends LabelProvider {

		@Override
		public String getText(Object element) {
			return element instanceof IResource ? ((IResource) element).getName() : String.valueOf(element);
		}

		@Override
		public Image getImage(Object element) {
			ISharedImages images = PlatformUI.getWorkbench().getSharedImages();
			if (element instanceof IContainer) {
				return images.getImage(ISharedImages.IMG_OBJ_FOLDER);
			}
			if (element instanceof IFile) {
				return images.getImage(ISharedImages.IMG_OBJ_FILE);
			}
			return null;
		}
	}
}
