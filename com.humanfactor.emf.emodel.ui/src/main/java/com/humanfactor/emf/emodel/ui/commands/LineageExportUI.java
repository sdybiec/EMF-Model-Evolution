package com.humanfactor.emf.emodel.ui.commands;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.osgi.util.NLS;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IDE;

import com.humanfactor.emf.tools.engine.LineageDocEngine;
import com.humanfactor.emf.tools.engine.LineageOverviewEngine;
import com.humanfactor.emf.tools.engine.LineageOverviewEngine.Overview;
import com.humanfactor.emf.tools.engine.LineageSvgEngine;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.EModelStatus;
import com.humanfactor.emf.emodel.ui.EngineProgress;
import com.humanfactor.emf.emodel.ui.Messages;

/**
 * The lineage <b>export</b> actions (Mermaid, SVG), shared by the Lineage view's toolbar and the
 * {@code exportMermaid}/{@code exportSvg} command handlers so there is one implementation. Renders the
 * project's lineage to a generated file at the project root and opens it. A thin renderer over the tested
 * {@link LineageDocEngine} / {@link LineageSvgEngine}.
 */
public final class LineageExportUI {

	private LineageExportUI() {
	}

	/** Renders an overview to a document, possibly throwing a checked exception (unlike {@code Function}). */
	@FunctionalInterface
	private interface OverviewRenderer {
		String render(Overview overview) throws Exception;
	}

	public static void exportMermaid(IWorkbenchPage page, IProject project) {
		export(page, project, "-Lineage.generated.md", Messages.progress_exportMermaid, Messages.lineage_error_mermaid,
				o -> LineageDocEngine.generate(o.getModelName(), o.getOrderedEcores()));
	}

	public static void exportSvg(IWorkbenchPage page, IProject project) {
		export(page, project, "-Lineage.generated.svg", Messages.progress_exportSvg, Messages.lineage_error_svg,
				LineageSvgEngine::generate);
	}

	private static void export(IWorkbenchPage page, IProject project, String suffix, String task, String errorKey,
			OverviewRenderer renderer) {
		if (project == null) {
			return;
		}
		Overview overview;
		try {
			EModelProjectContext ctx = EModelProjectContext.of(project);
			overview = LineageOverviewEngine.build(ctx.root(), ctx.settings());
		} catch (Exception e) {
			EModelStatus.error(NLS.bind(errorKey, EModelStatus.describe(e)), e);
			return;
		}
		if (overview == null) {
			return; // not an EModel project
		}
		AtomicReference<IFile> fileRef = new AtomicReference<>();
		Throwable t = EngineProgress.runUndoable(PlatformUI.getWorkbench().getProgressService(), project, task, task,
				monitor -> {
			String doc = renderer.render(overview);
			IFile file = project.getFile(overview.getModelName() + suffix);
			byte[] bytes = doc.getBytes(StandardCharsets.UTF_8);
			if (file.exists()) {
				file.setContents(new ByteArrayInputStream(bytes), true, true, null);
			} else {
				file.create(new ByteArrayInputStream(bytes), true, null);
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
		if (page != null) {
			try {
				IDE.openEditor(page, fileRef.get());
			} catch (Exception e) {
				// the file was written; failing to open it is non-fatal
			}
		}
	}
}
