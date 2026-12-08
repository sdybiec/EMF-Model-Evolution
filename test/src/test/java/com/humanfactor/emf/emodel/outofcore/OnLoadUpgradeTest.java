package com.humanfactor.emf.emodel.outofcore;

import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertDumpsEqual;
import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertOracleClean;
import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertSnapshotsEqual;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.TreeIterator;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.humanfactor.emf.emodel.partitioning.OnLoadUpgrade;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Options;
import com.humanfactor.emf.partitioning.core.DefaultPartitionManager;
import com.humanfactor.emf.partitioning.eviction.DefaultEvictionManager;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * Upgrade on load: an application loads a partitioned model through Tessera's manager and sees the target version,
 * whatever versions its partitions are at on disk; the drain brings the files there. ExtLibrary's 1.1.0 -> 2.0.0 step
 * is L0, so a model at 1.1.0 (or partly at 2.0.0) can go to 2.0.0 on load; 1.0.0 -> 1.1.0 and 2.0.0 -> 2.1.0 are
 * L1, which on load reads other partitions as they were; 2.1.0 -> 2.2.0 is L2, which install runs with the driver.
 */
public class OnLoadUpgradeTest {

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final ExtLibraryEvolution extLibrary = ExtLibraryEvolution.get();
	private Path base;
	/** The same model, migrated to 2.0.0 offline: what on load and the drain must arrive at. */
	private Path offline;

	@Before
	public void generate() throws Exception {
		base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, 23, 6);
		// 1.0.0 -> 1.1.0 is L1: offline, as on load would require.
		extLibrary.driver().migrate(base, ExtLibraryEvolution.V1_1_0, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), new Options());
		offline = OutOfCoreAssertions.copy(base, temp.getRoot().toPath().resolve("offline"));
		extLibrary.driver().migrate(offline, ExtLibraryEvolution.V2_0_0, temp.getRoot().toPath().resolve("work2"),
				PartitionedMigrationDriver.directorySwap(offline), new Options());
	}

	@Test
	public void aMixedModelLoadsAtTheTargetAndTheDrainBringsItsFilesThere() throws Exception {
		// Half the partitions already at 2.0.0, as an application that saved some of them would leave it.
		List<Path> partitions = PartitionedMigrationDriver.listPartitions(base);
		for (int i = 0; i < partitions.size(); i += 2) {
			Path name = partitions.get(i).getFileName();
			Files.copy(offline.resolve(PartitionedMigrationDriver.PARTITIONS).resolve(name), partitions.get(i),
					StandardCopyOption.REPLACE_EXISTING);
		}
		int atOldVersion = partitions.size() / 2;

		DefaultPartitionManager manager = newManager();
		OnLoadUpgrade upgrade = OnLoadUpgrade.install(manager, base, extLibrary.getEvolution(),
				extLibrary.getEModel(ExtLibraryEvolution.V2_0_0));
		OnLoadUpgrade.Status status = upgrade.status();
		assertEquals(status.toString(), 2, status.partitionsByVersion.size());
		assertEquals(atOldVersion, status.remaining);

		// The application loads the whole model: every object is at 2.0.0, and nothing on disk changed.
		Map<String, byte[]> before = ExtLibraryModels.snapshot(base);
		List<EObject> objects = loadAll(manager, base);
		for (EObject object : objects) {
			assertEquals(object.toString(), ExtLibraryEvolution.V2_0_0, object.eClass().getEPackage().getNsURI());
		}
		assertEquals(atOldVersion, upgrade.getPartitionsUpgradedOnLoad());
		assertDumpsEqual(ExtLibraryModels.dump(ExtLibraryModels.allObjects(ExtLibraryModels.loadAll(offline))),
				ExtLibraryModels.dump(objects));
		assertSnapshotsEqual(before, ExtLibraryModels.snapshot(base));

		// The drain writes what is left, through the manager.
		List<String> drained = new ArrayList<String>();
		OnLoadUpgrade.DrainReport report = upgrade.drain((partition, count) -> drained.add(partition),
				new BasicMonitor());
		assertEquals(report.toString(), atOldVersion, report.drained);
		assertEquals(partitions.size() - atOldVersion, report.alreadyAtTarget);
		assertEquals(atOldVersion, drained.size());
		assertTrue(upgrade.status().toString(), upgrade.status().isComplete());

		// The files are now the offline migration's model: one version, links whole, the same objects and values.
		// The driver, which refuses a model at two versions, finds it at 2.0.0 with nothing to do.
		assertTrue(extLibrary.driver().migrate(base, ExtLibraryEvolution.V2_0_0, temp.getRoot().toPath().resolve("noop"),
				PartitionedMigrationDriver.directorySwap(base), new Options()).passes.isEmpty());
		assertOracleClean(base, temp.getRoot().toPath().resolve("spill"));
		assertDumpsEqual(ExtLibraryModels.dump(ExtLibraryModels.allObjects(ExtLibraryModels.loadAll(offline))),
				ExtLibraryModels.dump(ExtLibraryModels.allObjects(ExtLibraryModels.loadAll(base))));
	}

	@Test
	public void aPartitionTheApplicationChangedIsLeftToItsOwnSave() throws Exception {
		DefaultPartitionManager manager = newManager();
		OnLoadUpgrade upgrade = OnLoadUpgrade.install(manager, base, extLibrary.getEvolution(),
				extLibrary.getEModel(ExtLibraryEvolution.V2_0_0));
		Path changedFile = PartitionedMigrationDriver.listPartitions(base).get(0);
		Resource changed;
		try (DefaultEvictionManager.Operation operation = manager.operation()) {
			changed = manager.resourceSet().getResource(URI.createFileURI(changedFile.toString()), true);
			EObject root = changed.getContents().get(0);
			EStructuralFeature name = root.eClass().getEStructuralFeature("name");
			root.eSet(name, "Renamed while the drain ran");
		}
		OnLoadUpgrade.DrainReport report = upgrade.drain(null, null);
		assertEquals(report.toString(), 1, report.leftToTheApplication.size());
		assertEquals(changedFile.getFileName().toString(), report.leftToTheApplication.get(0));
		assertFalse("the drain did not write it", read(changedFile).contains(ExtLibraryEvolution.V2_0_0));
		assertEquals(1, upgrade.status().remaining);

		manager.save();
		String saved = read(changedFile);
		assertTrue("the application's save writes the target version", saved.contains(ExtLibraryEvolution.V2_0_0));
		assertTrue(saved.contains("Renamed while the drain ran"));
		assertTrue(upgrade.status().isComplete());
	}

	/**
	 * 1.0.0 to 2.1.0 holds two L1 steps, with an L0 step between them: each partition is migrated as it loads, its
	 * L1 steps reading the others as they were, at the step's source version. Saved in part, and loaded again by
	 * another manager, the model still loads as the driver would have migrated it, since the originals of what was
	 * saved are kept; the drain that finishes it removes them.
	 */
	@Test
	public void aChainWithL1StepsLoadsAsTheDriverMigratesIt() throws Exception {
		Path model = temp.getRoot().toPath().resolve("l1");
		ExtLibraryModels.generate(model, 31, 6);
		Path expected = OutOfCoreAssertions.copy(model, temp.getRoot().toPath().resolve("l1-offline"));
		extLibrary.driver().migrate(expected, ExtLibraryEvolution.V2_1_0, temp.getRoot().toPath().resolve("l1-work"),
				PartitionedMigrationDriver.directorySwap(expected), new Options());
		List<String> offlineDump = ExtLibraryModels.dump(ExtLibraryModels.allObjects(ExtLibraryModels.loadAll(expected)));
		int partitions = PartitionedMigrationDriver.listPartitions(model).size();

		DefaultPartitionManager manager = newManager(model, ExtLibraryEvolution.V2_1_0);
		OnLoadUpgrade upgrade = OnLoadUpgrade.install(manager, model, extLibrary.getEvolution(),
				extLibrary.getEModel(ExtLibraryEvolution.V2_1_0));
		assertDumpsEqual(offlineDump, ExtLibraryModels.dump(loadAll(manager, model)));
		assertEquals(partitions, upgrade.getPartitionsUpgradedOnLoad());

		// Half the partitions saved at 2.1.0, by a drain that stops part way.
		BasicMonitor monitor = new BasicMonitor();
		OnLoadUpgrade.DrainReport half = upgrade.drain((partition, count) -> monitor.setCanceled(
				count >= partitions / 2), monitor);
		assertTrue(half.toString(), half.cancelled);
		Path originals = model.resolve(OnLoadUpgrade.STATE).resolve("originals");
		assertEquals(half.drained, Files.list(originals).count());

		DefaultPartitionManager again = newManager(model, ExtLibraryEvolution.V2_1_0);
		OnLoadUpgrade reinstalled = OnLoadUpgrade.install(again, model, extLibrary.getEvolution(),
				extLibrary.getEModel(ExtLibraryEvolution.V2_1_0));
		assertEquals(partitions - half.drained, reinstalled.status().remaining);
		assertDumpsEqual(offlineDump, ExtLibraryModels.dump(loadAll(again, model)));

		OnLoadUpgrade.DrainReport rest = reinstalled.drain(null, null);
		assertEquals(rest.toString(), partitions - half.drained, rest.drained);
		assertTrue(reinstalled.status().isComplete());
		assertFalse("the originals go once every partition is at the target", Files.exists(originals));
		assertOracleClean(model, temp.getRoot().toPath().resolve("l1-spill"));
		assertDumpsEqual(offlineDump,
				ExtLibraryModels.dump(ExtLibraryModels.allObjects(ExtLibraryModels.loadAll(model))));
	}

	@Test
	public void aPartitionSavedWithoutTheUpgradeCannotBeReadByAnL1Step() throws Exception {
		Path model = temp.getRoot().toPath().resolve("unkept");
		ExtLibraryModels.generate(model, 31, 6);
		Path expected = OutOfCoreAssertions.copy(model, temp.getRoot().toPath().resolve("unkept-offline"));
		extLibrary.driver().migrate(expected, ExtLibraryEvolution.V1_1_0, temp.getRoot().toPath().resolve("u-work"),
				PartitionedMigrationDriver.directorySwap(expected), new Options());
		// Every partition but one written at 1.1.0 behind the upgrade's back: the one left, which lends a book of
		// another partition, reads that partition at 1.0.0.
		String reader = partitionLendingABookOfAnother(model);
		for (Path file : PartitionedMigrationDriver.listPartitions(model)) {
			if (!file.getFileName().toString().equals(reader)) {
				Files.copy(expected.resolve(PartitionedMigrationDriver.PARTITIONS).resolve(file.getFileName()), file,
						StandardCopyOption.REPLACE_EXISTING);
			}
		}
		DefaultPartitionManager manager = newManager(model, ExtLibraryEvolution.V1_1_0);
		OnLoadUpgrade.install(manager, model, extLibrary.getEvolution(),
				extLibrary.getEModel(ExtLibraryEvolution.V1_1_0));
		try {
			loadAll(manager, model);
			fail("the loans' books, read at 1.0.0, are gone");
		} catch (RuntimeException expectedFailure) {
			String message = String.valueOf(rootCause(expectedFailure).getMessage());
			assertTrue(message, message.contains("no copy of it as it was is kept"));
		}
	}

	/**
	 * 2.1.0 to 2.2.0 moves loans between partitions, which cannot happen one partition at a time: install migrates
	 * the whole model past the step with the driver first, before the application loads anything.
	 */
	@Test
	public void installMigratesPastAnL2StepWithTheDriver() throws Exception {
		Path model = temp.getRoot().toPath().resolve("l2");
		ExtLibraryModels.generate(model, 31, 6);
		Path expected = OutOfCoreAssertions.copy(model, temp.getRoot().toPath().resolve("l2-offline"));
		extLibrary.driver().migrate(expected, ExtLibraryEvolution.V2_2_0, temp.getRoot().toPath().resolve("l2-work"),
				PartitionedMigrationDriver.directorySwap(expected), new Options());

		DefaultPartitionManager manager = newManager(model, ExtLibraryEvolution.V2_2_0);
		OnLoadUpgrade upgrade = OnLoadUpgrade.install(manager, model, extLibrary.getEvolution(),
				extLibrary.getEModel(ExtLibraryEvolution.V2_2_0));
		assertTrue(upgrade.getDriverReport().published);
		assertTrue(upgrade.getDriverReport().objectsMoved > 0);
		assertTrue(upgrade.status().isComplete());
		assertDumpsEqual(ExtLibraryModels.dump(ExtLibraryModels.allObjects(ExtLibraryModels.loadAll(expected))),
				ExtLibraryModels.dump(loadAll(manager, model)));
		assertEquals(0, upgrade.getPartitionsUpgradedOnLoad());
		assertFalse("the driver's work is gone", Files.exists(model.resolve(OnLoadUpgrade.STATE).resolve("work")));
	}

	@Test
	public void anL2StepIsRefusedOnceTheManagerHasLoadedTheModel() throws Exception {
		extLibrary.driver().migrate(base, ExtLibraryEvolution.V2_1_0, temp.getRoot().toPath().resolve("work3"),
				PartitionedMigrationDriver.directorySwap(base), new Options());
		DefaultPartitionManager manager = newManager(ExtLibraryEvolution.V2_1_0);
		try (DefaultEvictionManager.Operation operation = manager.operation()) {
			manager.resourceSet().getResource(URI.createFileURI(
					PartitionedMigrationDriver.listPartitions(base).get(0).toAbsolutePath().toString()), true);
		}
		try {
			OnLoadUpgrade.install(manager, base, extLibrary.getEvolution(),
					extLibrary.getEModel(ExtLibraryEvolution.V2_2_0));
			fail("the model cannot be migrated past the moves under a manager that has loaded it");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("is L2"));
			assertTrue(expected.getMessage(), expected.getMessage().contains("before loading the model"));
			assertEquals("2.1.0", expected.getFromVersion());
			assertEquals("2.2.0", expected.getToVersion());
		}
	}

	@Test
	public void anL2StepIsRefusedWhilePartitionsAreAtTwoVersionsBeforeIt() throws Exception {
		// Half the partitions at 2.0.0 (the 1.1.0 -> 2.0.0 step is L0), half still at 1.1.0.
		List<Path> partitions = PartitionedMigrationDriver.listPartitions(base);
		for (int i = 0; i < partitions.size(); i += 2) {
			Files.copy(offline.resolve(PartitionedMigrationDriver.PARTITIONS).resolve(partitions.get(i).getFileName()),
					partitions.get(i), StandardCopyOption.REPLACE_EXISTING);
		}
		try {
			OnLoadUpgrade.install(newManager(ExtLibraryEvolution.V2_2_0), base, extLibrary.getEvolution(),
					extLibrary.getEModel(ExtLibraryEvolution.V2_2_0));
			fail("the driver needs every partition at one version");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("is L2"));
			assertTrue(expected.getMessage(), expected.getMessage().contains("drain an upgrade on load to 2.1.0"));
		}
	}

	@Test
	public void uninstallingLoadsPartitionsAsTheyAre() throws Exception {
		DefaultPartitionManager manager = newManager();
		OnLoadUpgrade upgrade = OnLoadUpgrade.install(manager, base, extLibrary.getEvolution(),
				extLibrary.getEModel(ExtLibraryEvolution.V2_0_0));
		upgrade.uninstall();
		DefaultPartitionManager plain = newManager(ExtLibraryEvolution.V1_1_0);
		Path file = PartitionedMigrationDriver.listPartitions(base).get(0);
		try (DefaultEvictionManager.Operation operation = plain.operation()) {
			EObject root = plain.resourceSet().getResource(URI.createFileURI(file.toString()), true).getContents()
					.get(0);
			assertEquals(ExtLibraryEvolution.V1_1_0, root.eClass().getEPackage().getNsURI());
		}
		assertEquals(0, upgrade.getPartitionsUpgradedOnLoad());
	}

	private DefaultPartitionManager newManager() {
		return newManager(ExtLibraryEvolution.V2_0_0);
	}

	private DefaultPartitionManager newManager(String nsURI) {
		return newManager(base, nsURI);
	}

	/** A manager on {@code model}, as an application would make one, knowing the packages of {@code nsURI}. */
	private DefaultPartitionManager newManager(Path model, String nsURI) {
		DefaultPartitionManager manager = new DefaultPartitionManager(
				URI.createFileURI(model.toAbsolutePath().toString()));
		manager.resourceSet().getPackageRegistry().put(nsURI, extLibrary.getEPackage(nsURI));
		return manager;
	}

	/** The file of a partition holding a loan of a book in another partition: its L1 step reads that one. */
	private static String partitionLendingABookOfAnother(Path model) throws Exception {
		for (Resource resource : ExtLibraryModels.loadAll(model).getResources()) {
			for (TreeIterator<EObject> it = EcoreUtil.getAllProperContents(resource, false); it.hasNext();) {
				EObject object = it.next();
				EStructuralFeature item = object.eClass().getEStructuralFeature("item");
				if ("Loan".equals(object.eClass().getName()) && item != null) {
					EObject book = (EObject) object.eGet(item, false);
					if (book != null && (book.eIsProxy() || book.eResource() != resource)) {
						return resource.getURI().lastSegment();
					}
				}
			}
		}
		throw new AssertionError("no loan of a book in another partition in " + model);
	}

	private static Throwable rootCause(Throwable t) {
		while (t.getCause() != null && t.getCause() != t) {
			t = t.getCause();
		}
		return t;
	}

	/** Loads every partition through {@code manager}, resolving every link, and returns every object. */
	private static List<EObject> loadAll(DefaultPartitionManager manager, Path base) throws Exception {
		List<EObject> objects = new ArrayList<EObject>();
		try (DefaultEvictionManager.Operation operation = manager.operation()) {
			ResourceSet resourceSet = manager.resourceSet();
			for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
				resourceSet.getResource(URI.createFileURI(partition.toAbsolutePath().toString()), true);
			}
			EcoreUtil.resolveAll(resourceSet);
			for (Resource resource : new ArrayList<Resource>(resourceSet.getResources())) {
				for (TreeIterator<EObject> it = EcoreUtil.getAllProperContents(resource, false); it.hasNext();) {
					objects.add(it.next());
				}
			}
		}
		return objects;
	}

	private static String read(Path file) throws java.io.IOException {
		return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
	}
}
