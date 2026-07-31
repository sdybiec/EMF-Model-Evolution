package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.engine.LineageOverviewEngine.Overview;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.engine.LineageOverviewEngine;
import com.humanfactor.emf.tools.engine.LineageSvgEngine;

class LineageSvgEngineTest {

	private void ecore(Path dir, String nsUri) throws Exception {
		Files.createDirectories(dir);
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\" "
				+ "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" "
				+ "xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"widget\" nsURI=\"" + nsUri
				+ "\" nsPrefix=\"widget\">\n"
				+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Widget\"/>\n"
				+ "</ecore:EPackage>\n";
		Files.write(dir.resolve("widget.ecore"), xml.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void rendersAWellFormedSvgWithVersionsAndBadges(@TempDir Path root) throws Exception {
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");
		EModelSettings settings = new EModelSettings().set(EModelSettings.MODEL_NAME, "Widget")
				.set(EModelSettings.BASE_PACKAGE, "com.acme.widgets").set(EModelSettings.HOST, "acme.com")
				.set(EModelSettings.MODEL_FILE_BASE_NAME, "widget").set(EModelSettings.MODEL_DIRECTORY, "model")
				.set(EModelSettings.OUTPUT_DIRECTORY, "src");

		Overview overview = LineageOverviewEngine.build(root, settings);
		String svg = LineageSvgEngine.generate(overview);

		assertTrue(svg.startsWith("<?xml"), "xml prolog");
		assertTrue(svg.contains("<svg"), "svg root");
		assertTrue(svg.trim().endsWith("</svg>"), "closed svg");
		assertTrue(svg.contains("Widget lineage"), "title");
		assertTrue(svg.contains(">1.0.0<") && svg.contains(">2.0.0<"), "version nodes");
		assertTrue(svg.contains("MISSING"), "step badge label (no migrator scaffolded)");
	}
}
