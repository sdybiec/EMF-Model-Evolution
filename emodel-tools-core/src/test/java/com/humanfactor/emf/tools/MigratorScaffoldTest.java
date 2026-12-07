package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.spec.MigrationScenario;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.spec.VersionSpec;
import com.humanfactor.emf.tools.scaffold.MigratorScaffold;

class MigratorScaffoldTest {

	private MigratorSpec librarySpec(String from, String to) {
		return new MigratorSpec()
				.setModelName("Library")
				.setSourceVersion(from)
				.setTargetVersion(to)
				.setBasePackage("com.humanfactor.emf.emodel.manager.test");
	}

	@Test
	void generatesCopierAndMigratorWithConventionDefaults(@TempDir Path root) throws Exception {
		List<Path> written = MigratorScaffold.generate(librarySpec("2.3.0", "2.4.0"), root, false);
		assertEquals(2, written.size());

		Path copier = root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV2_3_0.java");
		Path migrator = root.resolve("com/humanfactor/emf/emodel/manager/test/migrator/"
				+ "LibraryMigratorV2_3_0.java");
		assertTrue(Files.isRegularFile(copier), "copier written at conventional path");
		assertTrue(Files.isRegularFile(migrator), "migrator written at conventional path");

		String copierSrc = read(copier);
		assertTrue(copierSrc.contains("class LibraryUpgradeNameMatchingCopierV2_3_0 extends BaseLibraryVersionCopier"));
		assertTrue(copierSrc.contains("public void finalize(EObject sourceEObject, EObject copiedEObject)"));

		String migratorSrc = read(migrator);
		assertTrue(migratorSrc.contains("class LibraryMigratorV2_3_0 extends CopierMigrator"));
		assertTrue(migratorSrc.contains(
				"super(\"http://www.humanfactor.com/Library/2.3.0\", \"http://www.humanfactor.com/Library/2.4.0\")"));
		assertTrue(migratorSrc.contains("return new LibraryUpgradeNameMatchingCopierV2_3_0(targetEModel);"));
		assertTrue(migratorSrc.contains("import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;"));
	}

	@Test
	void aPlainSkeletonDeclaresL0(@TempDir Path root) throws Exception {
		MigratorScaffold.generate(librarySpec("2.3.0", "2.4.0"), root, false);
		String migratorSrc = read(root.resolve("com/humanfactor/emf/emodel/manager/test/migrator/LibraryMigratorV2_3_0.java"));
		assertTrue(migratorSrc.contains("import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;"));
		assertTrue(migratorSrc.contains("import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;"));
		assertTrue(migratorSrc.contains("@MigrationLocality(Locality.L0)\npublic class LibraryMigratorV2_3_0"),
				migratorSrc);
		assertTrue(migratorSrc.contains("Locality L0 for out-of-core migration"));
	}

	@Test
	void aLocalScenarioDeclaresL0(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("2.3.0", "2.4.0").setScenario(MigrationScenario.ATTRIBUTE_TRANSFORM)
				.addScenario(MigrationScenario.FEATURE_DELETION);
		MigratorScaffold.generate(spec, root, false);
		assertTrue(read(root.resolve("com/humanfactor/emf/emodel/manager/test/migrator/LibraryMigratorV2_3_0.java"))
				.contains("@MigrationLocality(Locality.L0)"));
	}

	@Test
	void aScenarioThatCanReachFurtherDeclaresNothing(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("1.1.0", "2.0.0").setScenario(MigrationScenario.ATTRIBUTE_TRANSFORM)
				.addScenario(MigrationScenario.CONTAINMENT_RESTRUCTURE);
		assertNull(spec.getLocality());
		MigratorScaffold.generate(spec, root, false);
		String migratorSrc = read(root.resolve("com/humanfactor/emf/emodel/manager/test/migrator/LibraryMigratorV1_1_0.java"));
		assertFalse(migratorSrc.contains("\n@MigrationLocality("), migratorSrc);
		assertFalse(migratorSrc.contains("import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;"));
		assertTrue(migratorSrc.contains("No {@code @MigrationLocality} yet"), migratorSrc);
		assertTrue(migratorSrc.contains("containment-restructure"), migratorSrc);
	}

	@Test
	void anExplicitLocalityWins(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("2.0.0", "2.1.0").setScenario(MigrationScenario.POST_COPY_FIXUP)
				.setLocality("l1");
		assertEquals("L1", spec.getLocality());
		MigratorScaffold.generate(spec, root, false);
		String migratorSrc = read(root.resolve("com/humanfactor/emf/emodel/manager/test/migrator/LibraryMigratorV2_0_0.java"));
		assertTrue(migratorSrc.contains("@MigrationLocality(Locality.L1)"), migratorSrc);
		assertTrue(migratorSrc.contains("as declared when the step was scaffolded"), migratorSrc);
		assertThrows(IllegalArgumentException.class, () -> librarySpec("2.0.0", "2.1.0").setLocality("L4"));
	}

	@Test
	void doesNotClobberExistingFilesUnlessOverwrite(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("1.0.0", "1.1.0");
		MigratorScaffold.generate(spec, root, false);

		Path copier = root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV1_0_0.java");
		Files.write(copier, "// hand-edited".getBytes(StandardCharsets.UTF_8));

		List<Path> second = MigratorScaffold.generate(spec, root, false);
		assertFalse(second.contains(copier.toAbsolutePath()), "existing copier is not rewritten without overwrite");
		assertEquals("// hand-edited", read(copier));

		MigratorScaffold.generate(spec, root, true);
		assertTrue(read(copier).contains("class LibraryUpgradeNameMatchingCopierV1_0_0"), "overwrite regenerates");
	}

	@Test
	void rejectsNonIncreasingTargetVersion(@TempDir Path root) {
		assertThrows(ScaffoldException.class,
				() -> MigratorScaffold.generate(librarySpec("2.1.0", "2.1.0"), root, false));
		assertThrows(ScaffoldException.class,
				() -> MigratorScaffold.generate(librarySpec("2.1.5", "2.1.0"), root, false));
	}

	@Test
	void rejectsMalformedVersion(@TempDir Path root) {
		assertThrows(ScaffoldException.class,
				() -> MigratorScaffold.generate(librarySpec("2.1", "2.2.0"), root, false));
	}

	@Test
	void honoursOverrides(@TempDir Path root) throws IOException, ScaffoldException {
		MigratorSpec spec = librarySpec("2.0.0", "2.1.0")
				.setNsUriBase("http://example.org/models")
				.setCopierPackage("org.acme.copiers")
				.setCopierBaseClass("org.acme.base.AcmeBaseCopier");
		MigratorScaffold.generate(spec, root, false);

		Path copier = root.resolve("org/acme/copiers/LibraryUpgradeNameMatchingCopierV2_0_0.java");
		assertTrue(Files.isRegularFile(copier));
		String src = read(copier);
		assertTrue(src.contains("extends AcmeBaseCopier"));
		assertTrue(src.contains("import org.acme.base.AcmeBaseCopier;"));

		Path migrator = root.resolve("com/humanfactor/emf/emodel/manager/test/migrator/LibraryMigratorV2_0_0.java");
		assertTrue(read(migrator).contains("http://example.org/models/Library/2.0.0"));
	}

	@Test
	void usesAnExplicitNsUriSegmentWhenItDiffersFromTheModelName(@TempDir Path root) throws Exception {
		// Brown-field (the EMF sample): the nsURI segment 'extlibrary.ecore' is not the model name.
		MigratorSpec spec = librarySpec("1.0.0", "1.0.1")
				.setNsUriBase("http:///org/eclipse/emf/examples/library")
				.setNsUriSegment("extlibrary.ecore");
		MigratorScaffold.generate(spec, root, false);

		Path migrator = root.resolve(
				"com/humanfactor/emf/emodel/manager/test/migrator/LibraryMigratorV1_0_0.java");
		assertTrue(read(migrator).contains(
				"super(\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\", "
						+ "\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.1\")"),
				"migrator nsURIs use the explicit segment, not the model name");
	}

	@Test
	void generatesTypeSafeCopierForGeneratedToGeneratedStep(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("1.1.0", "2.0.0")
				.setGeneratedSource(true)
				.setGeneratedTarget(true)
				.setGeneratedBasePackage("com.humanfactor.emf.emodel.manager.test.model");
		MigratorScaffold.generate(spec, root, false);

		Path copier = root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV1_1_0.java");
		String src = read(copier);
		// Source root imported (versioned generated package), target referenced by FQN.
		assertTrue(src.contains("import com.humanfactor.emf.emodel.manager.test.model.library110.Library;"),
				"source generated package imported");
		assertTrue(src.contains("Library source = (Library) sourceEObject;"), "typed source cast");
		assertTrue(src.contains(
				"com.humanfactor.emf.emodel.manager.test.model.library200.Library target = "
						+ "(com.humanfactor.emf.emodel.manager.test.model.library200.Library) copiedEObject;"),
				"typed target cast by fully-qualified name");
		assertTrue(src.contains("Type-safe copier"), "documents the type-safe rationale");
	}

	@Test
	void generatesTypeSafeCopierForDynamicToGeneratedStep(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("1.0.0", "1.1.0")
				.setGeneratedTarget(true) // source stays dynamic/reflective
				.setGeneratedBasePackage("com.humanfactor.emf.emodel.manager.test.model");
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV1_0_0.java"));
		assertFalse(src.contains("Library source ="), "no typed source cast when source is dynamic");
		assertTrue(src.contains(
				"com.humanfactor.emf.emodel.manager.test.model.library110.Library target ="),
				"typed target cast for the generated target");
	}

	@Test
	void typeSafeRequiresGeneratedBasePackage(@TempDir Path root) {
		MigratorSpec spec = librarySpec("1.1.0", "2.0.0").setGeneratedTarget(true); // no generatedBasePackage
		assertThrows(ScaffoldException.class, () -> MigratorScaffold.generate(spec, root, false));
	}

	/**
	 * The package a type-safe copier imports must equal what codegen produces: add-version
	 * names the Ecore package {@code <model><digits>} (VersionScaffold), and codegen puts it
	 * under {@code <basePackage>.<that name>}. new-migrator must derive the same. This locks
	 * the two goals' conventions together without running codegen.
	 */
	@Test
	void containmentRestructureStubsTypedCopyContainment(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("1.1.0", "2.0.0")
				.setGeneratedSource(true).setGeneratedTarget(true)
				.setGeneratedBasePackage("com.humanfactor.emf.emodel.manager.test.model")
				.setScenario(MigrationScenario.CONTAINMENT_RESTRUCTURE);
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV1_1_0.java"));
		assertTrue(src.contains("import org.eclipse.emf.ecore.EReference;"), "imports EReference");
		assertTrue(src.contains(
				"protected void copyContainment(EReference reference, EObject object, EObject copyEObject)"),
				"stubs copyContainment with the EcoreUtil.Copier signature");
		assertTrue(src.contains("object.eClass().getName().equals(\"Library\")"), "guards on the owning class");
		assertTrue(src.contains("Library source = (Library) object;"), "typed source cast on the object param");
		assertTrue(src.contains(
				"com.humanfactor.emf.emodel.manager.test.model.library200.Library target = "
						+ "(com.humanfactor.emf.emodel.manager.test.model.library200.Library) copyEObject;"),
				"typed target cast (FQN) on the copyEObject param");
		assertTrue(src.contains("super.copyContainment(reference, object, copyEObject);"), "delegates the rest");
		// finalize is abstract in VersionCopier, so it must still be implemented — as a no-op here.
		assertTrue(src.contains("public void finalize(EObject sourceEObject, EObject copiedEObject)"),
				"still implements the abstract finalize");
		assertTrue(src.contains("Required override"), "finalize is the required no-op, not the substantive hook");
	}

	@Test
	void attributeTransformStubsReflectiveCopyAttribute(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("0.5.0", "0.6.0").setScenario(MigrationScenario.ATTRIBUTE_TRANSFORM);
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV0_5_0.java"));
		assertTrue(src.contains("import org.eclipse.emf.ecore.EAttribute;"), "imports EAttribute");
		assertTrue(src.contains("protected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject,"
				+ " EObject targetEObject)"), "stubs copyAttribute with the framework signature");
		assertTrue(src.contains("super.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);"),
				"delegates unchanged attributes");
		assertFalse(src.contains("source = (Library)"), "no typed cast when neither side is generated");
	}

	@Test
	void typeRelocationStubsGetTargetEPackage(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("2.1.5", "2.2.0").setScenario(MigrationScenario.TYPE_RELOCATION);
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV2_1_5.java"));
		assertTrue(src.contains("import org.eclipse.emf.ecore.EClass;"), "imports EClass");
		assertTrue(src.contains("import org.eclipse.emf.ecore.EPackage;"), "imports EPackage");
		assertTrue(src.contains("protected EPackage getTargetEPackage(EClass sourceEClass)"),
				"stubs getTargetEPackage with the framework signature");
		assertTrue(src.contains("return super.getTargetEPackage(sourceEClass);"), "delegates the rest");
	}

	@Test
	void postCopyFixupStubsFinalizeWithTypedTarget(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("1.0.0", "1.1.0").setGeneratedTarget(true)
				.setGeneratedBasePackage("com.humanfactor.emf.emodel.manager.test.model")
				.setScenario(MigrationScenario.POST_COPY_FIXUP);
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV1_0_0.java"));
		assertTrue(src.contains("public void finalize(EObject sourceEObject, EObject copiedEObject)"),
				"stubs finalize");
		assertTrue(src.contains(
				"com.humanfactor.emf.emodel.manager.test.model.library110.Library target ="),
				"typed target cast for the generated target");
		assertFalse(src.contains("Library source ="), "no typed source cast when source is dynamic");
		assertFalse(src.contains("copyContainment"), "post-copy-fixup stubs only finalize");
	}

	@Test
	void declaredRenamesAreBakedIntoTheConstructor(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("2.3.0", "2.4.0")
				.addClassRename("Patron", "Member")
				.addFeatureRename("Book", "isbn", "isbnNumber");
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV2_3_0.java"));
		assertTrue(src.contains("declareClassRename(\"Patron\", \"Member\");"), "class rename declared in ctor");
		assertTrue(src.contains("declareFeatureRename(\"Book\", \"isbn\", \"isbnNumber\");"),
				"feature rename declared in ctor");
		// Declared inside the constructor, after the super(...) call.
		assertTrue(src.indexOf("super(targetEModel);") < src.indexOf("declareClassRename"),
				"renames are declared after super()");
	}

	@Test
	void renamesComposeWithAScenario(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("2.3.0", "2.4.0")
				.setScenario(MigrationScenario.POST_COPY_FIXUP)
				.addFeatureRename("Book", "isbn", "isbnNumber");
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV2_3_0.java"));
		assertTrue(src.contains("declareFeatureRename(\"Book\", \"isbn\", \"isbnNumber\");"),
				"rename declared even in a scenario copier");
		assertTrue(src.contains("public void finalize(EObject sourceEObject, EObject copiedEObject)"),
				"the scenario hook is still stubbed alongside the rename");
	}

	@Test
	void rejectsRenameWithBlankName(@TempDir Path root) {
		assertThrows(ScaffoldException.class,
				() -> MigratorScaffold.generate(librarySpec("2.3.0", "2.4.0").addFeatureRename("Book", "", "isbnNumber"),
						root, false));
		assertThrows(ScaffoldException.class,
				() -> MigratorScaffold.generate(librarySpec("2.3.0", "2.4.0").addClassRename("Patron", "a b"),
						root, false));
	}

	@Test
	void enumLiteralRemapStubsReflectiveCopyAttribute(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("0.5.0", "0.6.0").setScenario(MigrationScenario.ENUM_LITERAL_REMAP);
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV0_5_0.java"));
		assertTrue(src.contains("import org.eclipse.emf.ecore.EAttribute;"), "imports EAttribute");
		assertTrue(src.contains("protected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject,"
				+ " EObject targetEObject)"), "stubs copyAttribute");
		assertTrue(src.contains("remap the renamed/removed enum literal"), "guidance names the enum remap");
		assertTrue(src.contains("Required override"), "finalize is the required no-op, not the substantive hook");
	}

	@Test
	void multiplicityChangeStubsReflectiveCopyAttribute(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("0.5.0", "0.6.0").setScenario(MigrationScenario.MULTIPLICITY_CHANGE);
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV0_5_0.java"));
		assertTrue(src.contains("protected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject,"
				+ " EObject targetEObject)"), "stubs copyAttribute");
		assertTrue(src.contains("single -> many"), "guidance names the multiplicity adjustment");
		assertTrue(src.contains("Required override"), "finalize is the required no-op");
	}

	@Test
	void superclassExtractionStubsFinalize(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("1.1.0", "2.0.0").setScenario(MigrationScenario.SUPERCLASS_EXTRACTION);
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV1_1_0.java"));
		assertTrue(src.contains("public void finalize(EObject sourceEObject, EObject copiedEObject)"),
				"stubs finalize as the substantive hook");
		assertTrue(src.contains("Superclass extraction: name-matching already copied the pulled-up features"),
				"guidance explains the inherited-feature transparency");
		assertFalse(src.contains("Required override"), "finalize is the real hook here, not a required no-op");
		assertFalse(src.contains("copyAttribute"), "superclass-extraction stubs only finalize");
	}

	@Test
	void featureMoveStubsFinalizeAndPointsAtRenames(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("1.1.0", "2.0.0").setScenario(MigrationScenario.FEATURE_MOVE);
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV1_1_0.java"));
		assertTrue(src.contains("public void finalize(EObject sourceEObject, EObject copiedEObject)"),
				"stubs finalize as the substantive hook");
		assertTrue(src.contains("pull-up / push-down"), "guidance names the move directions");
		assertTrue(src.contains("declare a rename if it was also"), "points at the rename-map mechanism");
		assertFalse(src.contains("Required override"), "finalize is the real hook here");
	}

	@Test
	void newScenarioStubsCastTypedParamsWhenGenerated(@TempDir Path root) throws Exception {
		// A type-safe enum-remap step casts the copyAttribute params to the generated classes.
		MigratorSpec spec = librarySpec("1.1.0", "2.0.0")
				.setGeneratedSource(true).setGeneratedTarget(true)
				.setGeneratedBasePackage("com.humanfactor.emf.emodel.manager.test.model")
				.setScenario(MigrationScenario.ENUM_LITERAL_REMAP);
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV1_1_0.java"));
		assertTrue(src.contains("Library source = (Library) sourceEObject;"), "typed source cast in the hook");
		assertTrue(src.contains(
				"com.humanfactor.emf.emodel.manager.test.model.library200.Library target = "
						+ "(com.humanfactor.emf.emodel.manager.test.model.library200.Library) targetEObject;"),
				"typed target cast (FQN) in the hook");
	}

	@Test
	void featureDeletionStubsFinalizeWithSalvageGuidance(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("1.1.0", "2.0.0").setScenario(MigrationScenario.FEATURE_DELETION);
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV1_1_0.java"));
		assertTrue(src.contains("public void finalize(EObject sourceEObject, EObject copiedEObject)"),
				"deletion stubs finalize as the substantive hook");
		assertTrue(src.contains("SILENTLY"), "warns that name-matching drops the feature silently");
		assertFalse(src.contains("Required override"), "finalize is the real hook here");
	}

	@Test
	void splitOneToManyStubsCopyContainment(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("1.1.0", "2.0.0").setScenario(MigrationScenario.SPLIT_ONE_TO_MANY);
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV1_1_0.java"));
		assertTrue(src.contains("protected void copyContainment(EReference reference, EObject object, EObject copyEObject)"),
				"split stubs copyContainment");
		assertTrue(src.contains("import org.eclipse.emf.ecore.EReference;"), "imports EReference");
		assertTrue(src.contains("one -> many"), "guidance names the one-to-many fan-out");
		assertTrue(src.contains("Required override"), "finalize is a required no-op alongside the real hook");
	}

	@Test
	void crossModelReferenceRewriteStubsCopyReference(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("1.1.0", "2.0.0")
				.setScenario(MigrationScenario.CROSS_MODEL_REFERENCE_REWRITE);
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV1_1_0.java"));
		assertTrue(src.contains("protected void copyReference(EReference reference, EObject object, EObject copyEObject)"),
				"cross-model rewrite stubs copyReference");
		assertTrue(src.contains("import org.eclipse.emf.ecore.EReference;"), "imports EReference");
		assertTrue(src.contains("across models"), "guidance names the cross-model rewrite");
		assertTrue(src.contains("super.copyReference(reference, object, copyEObject);"), "delegates when not the target ref");
	}

	@Test
	void scenarioParseIsTolerantAndValidated() throws Exception {
		assertEquals(MigrationScenario.UNSPECIFIED, MigrationScenario.parse(null));
		assertEquals(MigrationScenario.UNSPECIFIED, MigrationScenario.parse("  "));
		assertEquals(MigrationScenario.CONTAINMENT_RESTRUCTURE, MigrationScenario.parse("containment-restructure"));
		assertEquals(MigrationScenario.TYPE_RELOCATION, MigrationScenario.parse("Type_Relocation"));
		assertEquals(MigrationScenario.ENUM_LITERAL_REMAP, MigrationScenario.parse("enum-literal-remap"));
		assertEquals(MigrationScenario.MULTIPLICITY_CHANGE, MigrationScenario.parse("multiplicity-change"));
		assertEquals(MigrationScenario.SUPERCLASS_EXTRACTION, MigrationScenario.parse("Superclass_Extraction"));
		assertEquals(MigrationScenario.FEATURE_MOVE, MigrationScenario.parse("feature-move"));
		assertEquals(MigrationScenario.FEATURE_DELETION, MigrationScenario.parse("feature-deletion"));
		assertEquals(MigrationScenario.SPLIT_ONE_TO_MANY, MigrationScenario.parse("split-one-to-many"));
		assertEquals(MigrationScenario.CROSS_MODEL_REFERENCE_REWRITE,
				MigrationScenario.parse("Cross_Model_Reference_Rewrite"));
		assertThrows(ScaffoldException.class, () -> MigrationScenario.parse("no-such-scenario"));
	}

	@Test
	void unspecifiedScenarioIsTheDefault(@TempDir Path root) throws Exception {
		assertEquals(MigrationScenario.UNSPECIFIED, librarySpec("2.3.0", "2.4.0").getScenario());
	}

	@Test
	void generatedPackageMatchesVersionScaffoldConvention() throws Exception {
		String generatedBasePackage = "com.acme.model";
		String ecorePackageName = new VersionSpec().setModelName("Library").setVersion("2.4.0").getPackageName();
		String importedPackage = new MigratorSpec().setModelName("Library").setSourceVersion("2.3.0")
				.setTargetVersion("2.4.0").setGeneratedTarget(true).setGeneratedBasePackage(generatedBasePackage)
				.getTargetGeneratedPackage();
		assertEquals(generatedBasePackage + "." + ecorePackageName, importedPackage);
	}

	private static String read(Path p) throws IOException {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}
}
