package com.humanfactor.emf.emodel.outofcore;

import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertDumpsEqual;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.eclipse.emf.common.util.TreeIterator;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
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
import com.humanfactor.emf.partitioning.store.InMemoryS3Api;
import com.humanfactor.emf.partitioning.store.S3Api;
import com.humanfactor.emf.partitioning.store.S3PartitionStore;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * Upgrade on load of a model kept in an object store: the upgrade finds the partitions, reads their versions,
 * upgrades them as they load and drains them, all through the manager's store, with nothing of the model on the
 * local disk but the upgrade's own state.
 */
public class OnLoadUpgradeStoreTest {

	private static final String PREFIX = "models/lib/";
	private static final String ORIGINALS = PREFIX + OnLoadUpgrade.STATE + "/originals/";

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final ExtLibraryEvolution extLibrary = ExtLibraryEvolution.get();
	private final InMemoryS3Api s3 = new InMemoryS3Api("tessera");
	private final URI base = URI.createURI("s3://tessera/" + PREFIX.substring(0, PREFIX.length() - 1));
	/** The same model, migrated to 2.1.0 offline: what on load and the drain must arrive at. */
	private List<String> offlineDump;
	private int partitions;

	@Before
	public void storeAModelAt100() throws Exception {
		Path model = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(model, 31, 6);
		partitions = PartitionedMigrationDriver.listPartitions(model).size();
		Path offline = OutOfCoreAssertions.copy(model, temp.getRoot().toPath().resolve("offline"));
		extLibrary.driver().migrate(offline, ExtLibraryEvolution.V2_1_0, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.directorySwap(offline), new Options());
		offlineDump = ExtLibraryModels.dump(ExtLibraryModels.allObjects(ExtLibraryModels.loadAll(offline)));
		try (Stream<Path> files = Files.walk(model)) {
			for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
				String key = PREFIX + model.relativize(file).toString().replace('\\', '/');
				s3.put(key, Files.readAllBytes(file), S3Api.Precondition.none());
			}
		}
		OutOfCoreAssertions.deleteRecursively(model); // the store holds the only copy
	}

	/** 1.0.0 to 2.1.0 holds two L1 steps: they read the partitions they look into through the store too. */
	@Test
	public void aModelInAStoreLoadsAtTheTargetAndDrainsThere() throws Exception {
		Path state = temp.newFolder("state").toPath();
		DefaultPartitionManager manager = newManager();
		OnLoadUpgrade upgrade = OnLoadUpgrade.install(manager, state, extLibrary.getEvolution(),
				extLibrary.getEModel(ExtLibraryEvolution.V2_1_0));
		OnLoadUpgrade.Status status = upgrade.status();
		assertEquals(status.toString(), partitions, status.partitions);
		assertEquals(status.toString(), partitions, status.remaining);

		assertDumpsEqual(offlineDump, ExtLibraryModels.dump(loadAll(manager)));
		assertEquals(partitions, upgrade.getPartitionsUpgradedOnLoad());

		// Half the partitions saved at 2.1.0: their originals are kept in the store, beside the model.
		org.eclipse.emf.common.util.BasicMonitor monitor = new org.eclipse.emf.common.util.BasicMonitor();
		OnLoadUpgrade.DrainReport half = upgrade.drain((partition, count) -> monitor.setCanceled(
				count >= partitions / 2), monitor);
		assertTrue(half.toString(), half.cancelled);
		assertEquals(half.drained, s3.list(ORIGINALS).size());
		assertFalse("nothing is kept on the local disk", Files.exists(state.resolve(OnLoadUpgrade.STATE)));

		// Another process, with its own local state, finds them there: its L1 steps read what the first one saved
		// as it was, and it loads the model as the driver migrates it.
		DefaultPartitionManager other = newManager();
		OnLoadUpgrade elsewhere = OnLoadUpgrade.install(other, temp.newFolder("elsewhere").toPath(),
				extLibrary.getEvolution(), extLibrary.getEModel(ExtLibraryEvolution.V2_1_0));
		assertEquals(partitions - half.drained, elsewhere.status().remaining);
		assertDumpsEqual(offlineDump, ExtLibraryModels.dump(loadAll(other)));

		OnLoadUpgrade.DrainReport report = elsewhere.drain(null, null);
		assertEquals(report.toString(), partitions - half.drained, report.drained);
		assertTrue(elsewhere.status().isComplete());
		assertEquals("the originals go once every partition is at the target", 0, s3.list(ORIGINALS).size());
		for (String key : s3.list(PREFIX + PartitionedMigrationDriver.PARTITIONS + "/")) {
			String content = new String(s3.get(key), StandardCharsets.UTF_8);
			assertTrue(key + " is stored at 2.1.0", content.contains(ExtLibraryEvolution.V2_1_0));
		}

		// Another manager over the store, as another process would open it, loads what was drained as it is.
		DefaultPartitionManager reopened = newManager();
		OnLoadUpgrade again = OnLoadUpgrade.install(reopened, temp.newFolder("state2").toPath(),
				extLibrary.getEvolution(), extLibrary.getEModel(ExtLibraryEvolution.V2_1_0));
		assertDumpsEqual(offlineDump, ExtLibraryModels.dump(loadAll(reopened)));
		assertEquals(0, again.getPartitionsUpgradedOnLoad());
	}

	@Test
	public void anL2StepIsRefusedForAModelInAStore() throws Exception {
		try {
			OnLoadUpgrade.install(newManager(), temp.newFolder("state").toPath(), extLibrary.getEvolution(),
					extLibrary.getEModel(ExtLibraryEvolution.V2_2_0));
			fail("the driver run that L2 needs works on the local file system");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("is L2"));
			assertTrue(expected.getMessage(), expected.getMessage().contains("on the local file system"));
		}
	}

	private DefaultPartitionManager newManager() {
		DefaultPartitionManager manager = new DefaultPartitionManager(base);
		manager.installStore(new S3PartitionStore(s3));
		for (String nsURI : new String[] { ExtLibraryEvolution.V2_1_0, ExtLibraryEvolution.V2_2_0 }) {
			manager.resourceSet().getPackageRegistry().put(nsURI, extLibrary.getEPackage(nsURI));
		}
		return manager;
	}

	/** Loads every partition the store holds through {@code manager}, resolving every link; returns every object. */
	private static List<EObject> loadAll(DefaultPartitionManager manager) {
		List<EObject> objects = new ArrayList<EObject>();
		try (DefaultEvictionManager.Operation operation = manager.operation()) {
			ResourceSet resourceSet = manager.resourceSet();
			for (URI partition : manager.storedPartitions()) {
				resourceSet.getResource(partition, true);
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
}
