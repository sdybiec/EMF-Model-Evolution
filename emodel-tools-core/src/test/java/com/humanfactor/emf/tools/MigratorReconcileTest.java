package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.spec.MigrationScenario;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.scaffold.MigratorScaffold;

class MigratorReconcileTest {

	private static final String COPIER = "com/humanfactor/emf/emodel/manager/test/upgrade/"
			+ "LibraryUpgradeNameMatchingCopierV2_3_0.java";

	private MigratorSpec spec() {
		return new MigratorSpec().setModelName("Library").setSourceVersion("2.3.0").setTargetVersion("2.4.0")
				.setBasePackage("com.humanfactor.emf.emodel.manager.test");
	}

	@Test
	void absentCopierIsCreatedDeltaShaped(@TempDir Path root) throws Exception {
		MigratorSpec spec = spec()
				.setScenario(MigrationScenario.ATTRIBUTE_TRANSFORM)
				.addScenario(MigrationScenario.CONTAINMENT_RESTRUCTURE)
				.addFeatureRename("Book", "isbn", "sku");

		MigratorScaffold.ReconcileResult result = MigratorScaffold.reconcile(spec, root, false);
		assertEquals(MigratorScaffold.ReconcileResult.Kind.CREATED, result.getKind());

		String src = read(root.resolve(COPIER));
		assertTrue(src.contains("protected void copyAttribute("), "one implied hook");
		assertTrue(src.contains("protected void copyContainment("), "the other implied hook");
		assertTrue(src.contains("public void finalize("), "finalize present (required no-op)");
		assertTrue(src.contains("declareFeatureRename(\"Book\", \"isbn\", \"sku\");"), "renames baked in");
		assertTrue(src.contains(">>> declared renames"), "rename block is marker-delimited");
	}

	@Test
	void existingCopierGainsAMissingHookWithoutClobbering(@TempDir Path root) throws Exception {
		// First: create with only the attribute hook.
		MigratorScaffold.reconcile(spec().setScenario(MigrationScenario.ATTRIBUTE_TRANSFORM), root, false);
		Path copier = root.resolve(COPIER);
		// Simulate a hand edit inside the existing copyAttribute body.
		String edited = read(copier).replace("super.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);",
				"// HAND-WRITTEN LOGIC\n\t\tsuper.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);");
		Files.write(copier, edited.getBytes(StandardCharsets.UTF_8));

		// Reconcile with the containment scenario now also implied.
		MigratorScaffold.ReconcileResult result = MigratorScaffold.reconcile(
				spec().setScenario(MigrationScenario.ATTRIBUTE_TRANSFORM)
						.addScenario(MigrationScenario.CONTAINMENT_RESTRUCTURE),
				root, false);

		assertEquals(MigratorScaffold.ReconcileResult.Kind.MERGED, result.getKind());
		assertTrue(result.getAddedHooks().contains("copyContainment"));
		String src = read(copier);
		assertTrue(src.contains("protected void copyContainment("), "the missing hook was appended");
		assertTrue(src.contains("// HAND-WRITTEN LOGIC"), "the hand edit is preserved");
		assertTrue(src.contains("import org.eclipse.emf.ecore.EReference;"), "the appended hook's import was added");
		// Appending the same hook again is a no-op.
		MigratorScaffold.ReconcileResult again = MigratorScaffold.reconcile(
				spec().setScenario(MigrationScenario.ATTRIBUTE_TRANSFORM)
						.addScenario(MigrationScenario.CONTAINMENT_RESTRUCTURE),
				root, false);
		assertEquals(MigratorScaffold.ReconcileResult.Kind.UNCHANGED, again.getKind());
	}

	@Test
	void reconcileRefreshesTheRenameBlockToMatchCurrentDetection(@TempDir Path root) throws Exception {
		MigratorScaffold.reconcile(spec().setScenario(MigrationScenario.POST_COPY_FIXUP)
				.addFeatureRename("Book", "isbn", "sku"), root, false);
		Path copier = root.resolve(COPIER);
		assertTrue(read(copier).contains("\"sku\""));

		// The schema evolved: the rename target changed. Reconcile updates just the managed block.
		MigratorScaffold.ReconcileResult result = MigratorScaffold.reconcile(
				spec().setScenario(MigrationScenario.POST_COPY_FIXUP).addFeatureRename("Book", "isbn", "isbnNumber"),
				root, false);

		assertEquals(MigratorScaffold.ReconcileResult.Kind.MERGED, result.getKind());
		assertTrue(result.isRenamesRefreshed());
		String src = read(copier);
		assertTrue(src.contains("declareFeatureRename(\"Book\", \"isbn\", \"isbnNumber\");"), "new target declared");
		assertFalse(src.contains("\"sku\""), "the stale rename target is gone");
	}

	@Test
	void reconcileIsIdempotent(@TempDir Path root) throws Exception {
		MigratorSpec spec = spec().setScenario(MigrationScenario.ATTRIBUTE_TRANSFORM).addFeatureRename("Book", "a", "b");
		MigratorScaffold.reconcile(spec, root, false);
		MigratorScaffold.ReconcileResult second = MigratorScaffold.reconcile(spec, root, false);
		assertEquals(MigratorScaffold.ReconcileResult.Kind.UNCHANGED, second.getKind());
	}

	private static String read(Path p) throws IOException {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}
}
