package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.spec.FreezeAndBumpSpec;
import com.humanfactor.emf.tools.engine.CopierTargetGuardEngine;
import com.humanfactor.emf.tools.engine.FreezeAndBumpEngine;

class CopierTargetGuardEngineTest {

	/** A minimal generated living Ecore: nsURI 1.0.0, version-free root package name "widget". */
	private static final String LIVING =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\""
			+ " xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
			+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\""
			+ " name=\"widget\" nsURI=\"http://acme.com/Widget/1.0.0\" nsPrefix=\"widget\">\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Widget\">\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"label\""
			+ " eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n"
			+ "  </eClassifiers>\n"
			+ "</ecore:EPackage>\n";

	/** Builds a freeze-and-bump spec over a fresh living Ecore under {@code root}. */
	private FreezeAndBumpSpec spec(Path root, String newVersion) throws IOException {
		Path living = root.resolve("model/widget.ecore");
		if (!Files.exists(living)) {
			Files.createDirectories(living.getParent());
			Files.write(living, LIVING.getBytes(StandardCharsets.UTF_8));
		}
		return new FreezeAndBumpSpec().setModelName("Widget").setNewVersion(newVersion)
				.setBasePackage("com.acme.model").setLivingEcore(living)
				.setModelDirectory(root.resolve("corpus")).setOutputDirectory(root.resolve("java"));
	}

	private CopierTargetGuardEngine.Result audit(Path root, Path living) throws Exception {
		return CopierTargetGuardEngine.audit(living, "com.acme.model", root.resolve("java"));
	}

	@Test
	void aTerminalOnlyChainIsClean(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = spec(root, "2.0.0");
		FreezeAndBumpEngine.run(spec); // one step; its copier IS the terminal (target == living 2.0.0)

		CopierTargetGuardEngine.Result result = audit(root, spec.getLivingEcore());
		assertTrue(result.isClean(), "the only copier is the terminal one, which may target the living package");
		assertEquals("http://acme.com/Widget/2.0.0", result.getTerminalNsUri());
		assertEquals("com.acme.model.widget", result.getLivingPackage());
	}

	@Test
	void flagsANonTerminalCopierLeftPinnedToTheLivingPackage(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = spec(root, "2.0.0");
		FreezeAndBumpEngine.run(spec); // 1.0.0 -> 2.0.0

		// Second bump WITHOUT re-point: the 1.0.0 -> 2.0.0 copier is left pinned to the living
		// package, which just moved to 3.0.0 — exactly the stale case the guard exists to catch.
		spec.setNewVersion("3.0.0").setRepointPrevious(false);
		FreezeAndBumpEngine.run(spec);

		CopierTargetGuardEngine.Result result = audit(root, spec.getLivingEcore());
		assertFalse(result.isClean(), "the stale 1.0.0 -> 2.0.0 copier is a violation");
		assertEquals(1, result.getViolations().size());
		CopierTargetGuardEngine.Violation v = result.getViolations().get(0);
		assertTrue(v.getCopier().toString().endsWith("WidgetUpgradeNameMatchingCopierV1_0_0.java"),
				"the offending copier is the non-terminal 1.0.0 -> 2.0.0 one");
		assertEquals("http://acme.com/Widget/2.0.0", v.getStepTargetNsUri(),
				"it produces 2.0.0, which now lives in the frozen snapshot, not the living package");
	}

	@Test
	void autoRepointKeepsTheGuardGreenAcrossBumps(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = spec(root, "2.0.0");
		FreezeAndBumpEngine.run(spec);
		spec.setNewVersion("3.0.0"); // re-point on by default
		FreezeAndBumpEngine.run(spec);

		assertTrue(audit(root, spec.getLivingEcore()).isClean(),
				"freeze-and-bump's automatic re-point keeps the invariant, so the guard passes");
	}

	@Test
	void noMigratorPackageIsClean(@TempDir Path root) throws Exception {
		Path living = root.resolve("model/widget.ecore");
		Files.createDirectories(living.getParent());
		Files.write(living, LIVING.getBytes(StandardCharsets.UTF_8));

		assertTrue(audit(root, living).isClean(), "a project with no migrators yet has nothing to violate");
	}

	@Test
	void rejectsMissingLivingEcore(@TempDir Path root) {
		assertThrows(ScaffoldException.class,
				() -> CopierTargetGuardEngine.audit(root.resolve("nope.ecore"), "com.acme.model", root));
	}
}
