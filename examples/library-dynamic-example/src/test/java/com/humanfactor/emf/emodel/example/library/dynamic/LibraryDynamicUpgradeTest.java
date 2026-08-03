package com.humanfactor.emf.emodel.example.library.dynamic;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.Diagnostic;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.util.Diagnostician;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.junit.jupiter.api.Test;

import com.humanfactor.emf.emodel.example.library.dynamic.runtime.LibraryUpgrade;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;

/**
 * Acceptance for the all-dynamic Library example: through the {@link LibraryUpgrade} facade, load the 0.5.0
 * gutenberg golden and upgrade it across the whole lineage to the 2.4.0 tip with the reflective copier series,
 * then validate the result. No generated Java is on the classpath — the whole chain, including the nested
 * Person subpackage steps, runs on dynamic {@code EObject}s.
 */
class LibraryDynamicUpgradeTest {

	@Test
	void upgradesEarliestGoldenToTerminalAndValidates() throws Exception {
		LibraryUpgrade upgrade = new LibraryUpgrade();
		String terminalNsURI = upgrade.getTerminalContentType();
		assertNotNull(upgrade.getResourceSet().getPackageRegistry().getEPackage(terminalNsURI),
				"the 2.4.0 tip package is registered");

		UpgradingURIConverter converter = upgrade.createConverter(ValidationPolicy.WARN);
		upgrade.getResourceSet().setURIConverter(converter);

		URI sourceURI = URI.createFileURI(new File("instances/gutenberg-0.5.0.library").getAbsolutePath());
		Map<String, Object> options = new HashMap<String, Object>();
		options.put(UpgradingURIConverter.OPTION_TARGET_MODEL_CONTENT_TYPE, terminalNsURI);
		options.put(UpgradingURIConverter.OPTION_PROGRESS_MONITOR, new BasicMonitor.Printing(System.out));
		InputStream in = converter.createInputStream(sourceURI, options);

		Resource upgraded = upgrade.getResourceSet().createResource(
				URI.createURI("upgraded:/2.4.0/gutenberg.library"), terminalNsURI);
		upgraded.load(in, null);
		EcoreUtil.resolveAll(upgraded);

		assertFalse(upgraded.getContents().isEmpty(), "upgrade to 2.4.0 produced a root object");
		EObject root = upgraded.getContents().get(0);
		assertTrue(root.eClass().getEPackage().getNsURI().endsWith("/2.4.0"),
				"root is a 2.4.0 object, got " + root.eClass().getEPackage().getNsURI());

		Diagnostic d = Diagnostician.INSTANCE.validate(root);
		assertTrue(d.getSeverity() < Diagnostic.ERROR, "upgraded 2.4.0 instance validates clean: " + d);

		// Content-verify against the committed 2.4.0 golden (produced by the corpus's type-safe series): the
		// reflective series must produce a data-equivalent terminal graph — same object counts per class and
		// identical attribute values at every containment position. Reference-target identity is not required
		// (see GoldenComparison#firstDataDifference: after writer de-dup the graph has attribute-identical
		// nodes the two copy paths may wire differently — benign). The generated example asserts strict
		// EqualityHelper identity against the same golden, so together they pin the pair as equivalent.
		EObject golden = GoldenComparison.loadGolden(upgrade.getResourceSet(), "instances/gutenberg-2.4.0.library");
		String difference = GoldenComparison.firstDataDifference(golden, root);
		assertTrue(difference == null,
				"the reflectively-upgraded 2.4.0 graph is data-equivalent to the committed golden. First difference: "
						+ difference);
	}
}
