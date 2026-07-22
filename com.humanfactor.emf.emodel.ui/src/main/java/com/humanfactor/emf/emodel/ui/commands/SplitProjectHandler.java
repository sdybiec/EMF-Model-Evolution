package com.humanfactor.emf.emodel.ui.commands;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import javax.xml.parsers.DocumentBuilderFactory;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.IAdaptable;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.handlers.HandlerUtil;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import com.humanfactor.emf.tools.EModelProjectSpec;
import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.LegacySplitExtractEngine;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.EngineProgress;
import com.humanfactor.emf.emodel.ui.Messages;

/**
 * Command handler for <b>Split into living/legacy/migration</b>: extracts the selected single (live-model)
 * EModel project into an Option B three-module reactor at a directory the developer picks, via
 * {@link LegacySplitExtractEngine}. Non-destructive — the source project is preserved; the developer
 * reviews the generated reactor and then replaces the old project. See
 * {@code docs/EModel-Living-Legacy-Split-Design.md}.
 */
public class SplitProjectHandler extends AbstractHandler {

	public Object execute(ExecutionEvent event) throws ExecutionException {
		Shell shell = HandlerUtil.getActiveShell(event);
		IProject project = selectedProject(event);
		if (project == null) {
			return null;
		}

		EModelProjectContext ctx;
		try {
			ctx = EModelProjectContext.of(project);
		} catch (Exception e) {
			throw new ExecutionException("Split failed reading the project: " + e.getMessage(), e);
		}
		EModelSettings settings = ctx.settings();
		String modelName = settings.get(EModelSettings.MODEL_NAME);
		String basePackage = settings.get(EModelSettings.BASE_PACKAGE);
		if (modelName == null || basePackage == null) {
			MessageDialog.openError(shell, "Cambium: Split", "'" + project.getName() + "' is not an EModel project "
					+ "(no model settings). Adopt or create it first.");
			return null;
		}
		if (alreadySplit(settings)) {
			MessageDialog.openInformation(shell, "Cambium: Split", "'" + project.getName() + "' is already a "
					+ "living/legacy/migration split project.");
			return null;
		}

		// Choose where to write the reactor (a new directory; the source is left intact).
		String artifactId = firstNonBlank(settings.get(EModelSettings.PROJECT_NAME), project.getName());
		DirectoryDialog dialog = new DirectoryDialog(shell, SWT.SAVE);
		dialog.setText("Cambium: Split into living/legacy/migration");
		dialog.setMessage("Choose an empty directory to write the " + artifactId
				+ " living/legacy/migration reactor into. The current project is left untouched.");
		File parent = ctx.root().getParent() == null ? null : ctx.root().getParent().toFile();
		if (parent != null) {
			dialog.setFilterPath(parent.getAbsolutePath());
		}
		String chosen = dialog.open();
		if (chosen == null) {
			return null; // cancelled
		}
		final Path targetRoot = new File(chosen).toPath();

		String[] coords = readCoordinates(ctx.root());
		EModelProjectSpec spec = new EModelProjectSpec()
				.setGroupId(firstNonBlank(coords[0], "com.example"))
				.setArtifactId(firstNonBlank(coords[1], artifactId))
				.setBasePackage(basePackage)
				.setModelName(modelName)
				.setNsUriBase(firstNonBlank(settings.get(EModelSettings.NS_URI_BASE), "http://www.example.com"))
				.setHost(ctx.host())
				.setModelFileBaseName(firstNonBlank(settings.get(EModelSettings.MODEL_FILE_BASE_NAME),
						modelName.toLowerCase()))
				.setEmodelVersion(firstNonBlank(coords[2], new EModelProjectSpec().getEmodelVersion()));

		final AtomicReference<LegacySplitExtractEngine.Result> result =
				new AtomicReference<LegacySplitExtractEngine.Result>();
		Throwable failure = EngineProgress.run(
				PlatformUI.getWorkbench().getProgressService(), Messages.progress_split,
				monitor -> result.set(LegacySplitExtractEngine.extract(ctx.root(), spec, targetRoot)));
		if (failure != null) {
			throw new ExecutionException("Split failed: " + failure.getMessage(), failure);
		}

		try {
			project.getWorkspace().getRoot().refreshLocal(IResource.DEPTH_INFINITE, null);
		} catch (Exception ignored) {
			// best-effort refresh; the reactor is written outside the workspace project anyway
		}
		LegacySplitExtractEngine.Result r = result.get();
		MessageDialog.openInformation(shell, "Cambium: Split",
				"Wrote a living/legacy/migration reactor to:\n" + targetRoot + "\n\n"
						+ "  living (model/): the tip + " + r.getLivingPackages() + "\n"
						+ "  legacy (legacy/): " + r.getLegacyPackages() + " + the frozen corpus + plugin.xml\n"
						+ "  migration (migration/): " + r.getMigrationPackages() + "\n\n"
						+ r.getWritten().size() + " files written. '" + project.getName() + "' is preserved — import "
						+ "the new modules (File > Import > Existing Projects), verify, then remove the old project.");
		return null;
	}

	/** Whether the settings already describe a split (a legacy/migration directory is recorded). */
	private static boolean alreadySplit(EModelSettings settings) {
		return isSet(settings.get(EModelSettings.LEGACY_MODEL_DIRECTORY))
				|| isSet(settings.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY));
	}

	/** Reads {@code [groupId, artifactId, emodelVersion]} from the project's pom.xml, any element null if absent. */
	private static String[] readCoordinates(Path root) {
		String[] coords = new String[3];
		Path pom = root.resolve("pom.xml");
		if (!Files.isRegularFile(pom)) {
			return coords;
		}
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(false);
			Document doc = factory.newDocumentBuilder().parse(pom.toFile());
			Element project = doc.getDocumentElement();
			coords[0] = firstNonBlank(childText(project, "groupId"), parentChildText(project, "groupId"));
			coords[1] = childText(project, "artifactId");
			coords[2] = propertyText(project, "emodelVersion");
		} catch (Exception ignored) {
			// unreadable pom — fall back to defaults
		}
		return coords;
	}

	private static String childText(Element parent, String name) {
		for (org.w3c.dom.Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
			if (n instanceof Element && name.equals(n.getNodeName())) {
				return ((Element) n).getTextContent().trim();
			}
		}
		return null;
	}

	private static String parentChildText(Element project, String name) {
		for (org.w3c.dom.Node n = project.getFirstChild(); n != null; n = n.getNextSibling()) {
			if (n instanceof Element && "parent".equals(n.getNodeName())) {
				return childText((Element) n, name);
			}
		}
		return null;
	}

	private static String propertyText(Element project, String name) {
		NodeList props = project.getElementsByTagName("properties");
		if (props.getLength() > 0 && props.item(0) instanceof Element) {
			return childText((Element) props.item(0), name);
		}
		return null;
	}

	private static boolean isSet(String s) {
		return s != null && !s.trim().isEmpty();
	}

	private static String firstNonBlank(String a, String b) {
		return isSet(a) ? a.trim() : b;
	}

	private IProject selectedProject(ExecutionEvent event) {
		Object sel = HandlerUtil.getCurrentSelection(event);
		if (sel instanceof IStructuredSelection) {
			Object first = ((IStructuredSelection) sel).getFirstElement();
			if (first instanceof IResource) {
				return ((IResource) first).getProject();
			}
			if (first instanceof IAdaptable) {
				IResource res = ((IAdaptable) first).getAdapter(IResource.class);
				if (res != null) {
					return res.getProject();
				}
			}
		}
		return null;
	}
}
