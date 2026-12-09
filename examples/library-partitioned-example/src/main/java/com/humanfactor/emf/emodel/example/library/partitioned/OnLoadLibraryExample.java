package com.humanfactor.emf.emodel.example.library.partitioned;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.partitioned.data.LibraryGenerator;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v2_0_0.extlib.Library;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v2_0_0.extlib.Loan;
import com.humanfactor.emf.emodel.example.library.partitioned.runtime.PartitionedLibrary;
import com.humanfactor.emf.emodel.partitioning.ModelPartitioner;
import com.humanfactor.emf.emodel.partitioning.OnLoadUpgrade;
import com.humanfactor.emf.emodel.partitioning.PartitionVerifier;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.partitioning.core.DefaultPartitionManager;
import com.humanfactor.emf.partitioning.eviction.DefaultEvictionManager;
import com.humanfactor.emf.partitioning.store.InMemoryS3Api;
import com.humanfactor.emf.partitioning.store.S3Api;
import com.humanfactor.emf.partitioning.store.S3PartitionStore;

/**
 * Upgrade on load, in one run: an application opens a partitioned ExtLibrary 1.0.0 model through Tessera and works
 * with it at 2.0.0 straight away, each partition migrated as it loads; a drain brings the files there, and survives
 * a restart part way; and a later release, whose 2.0.0 → 2.1.0 step moves objects between partitions, is migrated at
 * install by the driver.
 *
 * <pre>
 * java …OnLoadLibraryExample [directory] [branches] [--store]
 * </pre>
 *
 * With {@code --store}, the model is kept in an object store (Tessera's in-memory S3, standing in for a bucket) and
 * nothing of it is on the local disk: the upgrade lists, reads, writes and drains it through the store.
 */
public final class OnLoadLibraryExample {

	private OnLoadLibraryExample() {
	}

	/** What a run did. */
	public static final class Result {
		/** How many partitions the model has. */
		public int partitions;
		/** How many the application's work loaded, and so upgraded, before the drain. */
		public int upgradedByTheApplication;
		/** How many the first drain saved before it was stopped, and the drain after the restart. */
		public int drainedBeforeTheRestart;
		public int drainedAfterTheRestart;
		/** The model on disk, or in the store, once drained. */
		public OnLoadUpgrade.Status status;
		/** The check of the drained model: links, versions, and each loan's title against its book. */
		public PartitionVerifier.Result verification;
		/** The driver run that the install to 2.1.0 made for its L2 step; {@code null} in a store. */
		public PartitionedMigrationDriver.Report movesAtInstall;

		@Override
		public String toString() {
			return partitions + " partitions; " + upgradedByTheApplication + " upgraded as the application loaded them; "
					+ drainedBeforeTheRestart + " drained before a restart, " + drainedAfterTheRestart + " after; "
					+ status + "; " + verification.problemCount + " problems"
					+ (movesAtInstall == null ? "" : "; at install to 2.1.0, " + movesAtInstall.objectsMoved
							+ " loans moved by the driver");
		}
	}

	public static void main(String[] args) throws Exception {
		Path dir = Paths.get(args.length > 0 ? args[0] : "target/on-load-example");
		int branches = args.length > 1 ? Integer.parseInt(args[1]) : 50;
		boolean store = args.length > 2 && "--store".equals(args[2]);
		System.out.println(store ? runInStore(dir, branches) : run(dir, branches));
	}

	/** Runs the example on a model on the local disk, under {@code dir}, which must not hold a model yet. */
	public static Result run(Path dir, int branches) throws Exception {
		PartitionedLibrary library = PartitionedLibrary.get();
		Path base = dir.resolve("library");
		String rootId = partitionedModel(dir, base, branches);
		URI baseUri = URI.createFileURI(base.toAbsolutePath().toString());
		Result result = new Result();

		// 1. The application opens the model as it always does, through Tessera, but installs the upgrade first.
		// It works with 2.0.0, so the manager knows only the 2.0.0 package.
		DefaultPartitionManager manager = newManager(baseUri, library, PartitionedLibrary.V2_0_0);
		OnLoadUpgrade upgrade = OnLoadUpgrade.install(manager, base, library.getEvolution(),
				eModel(library, PartitionedLibrary.V2_0_0));
		System.out.println("Installed: " + upgrade.status());
		result.partitions = upgrade.status().partitions;

		// 2. It works: the root and one branch load, each migrated through 1.0.0 -> 1.1.0 (L1) -> 2.0.0 (L0) as it
		// does. The L1 step reads the books its loans lend, in other branches, as they were before the upgrade.
		workWithTheModel(manager, rootId);
		result.upgradedByTheApplication = upgrade.getPartitionsUpgradedOnLoad();
		System.out.println("The application upgraded " + result.upgradedByTheApplication + " partitions as it worked;"
				+ " on disk: " + upgrade.status());

		// 3. A drain writes the rest at 2.0.0, one partition at a time; stopped half way, as by a shutdown.
		result.drainedBeforeTheRestart = drainHalf(upgrade, result.partitions);

		// 4. After a restart, a new manager and upgrade carry on where it stopped.
		DefaultPartitionManager restarted = newManager(baseUri, library, PartitionedLibrary.V2_0_0);
		OnLoadUpgrade again = OnLoadUpgrade.install(restarted, base, library.getEvolution(),
				eModel(library, PartitionedLibrary.V2_0_0));
		System.out.println("After the restart: " + again.status());
		result.drainedAfterTheRestart = again.drain(null, null).drained;
		result.status = again.status();
		result.verification = library.verifier().check(base, dir.resolve("verify-spill"));

		// 5. A later release targets 2.1.0, whose step moves each loan to its book's branch (L2). That cannot happen
		// one partition at a time, so install runs the driver over the whole model first, before anything loads.
		DefaultPartitionManager next = newManager(baseUri, library, PartitionedLibrary.V2_1_0);
		OnLoadUpgrade moved = OnLoadUpgrade.install(next, base, library.getEvolution(),
				eModel(library, PartitionedLibrary.V2_1_0));
		result.movesAtInstall = moved.getDriverReport();
		System.out.println("Install to 2.1.0 migrated the model with the driver: " + result.movesAtInstall.objectsMoved
				+ " loans moved; " + moved.status());
		return result;
	}

	/**
	 * Runs the example on a model kept in an object store: Tessera's in-memory S3 here, where an application would
	 * use {@code HttpS3Api} on a bucket. {@code dir} holds only the one-file model it starts from, and the upgrade's
	 * local state, which stays empty.
	 */
	public static Result runInStore(Path dir, int branches) throws Exception {
		PartitionedLibrary library = PartitionedLibrary.get();
		Path local = dir.resolve("library");
		String rootId = partitionedModel(dir, local, branches);
		InMemoryS3Api s3 = new InMemoryS3Api("library-bucket");
		upload(local, s3, "models/library/");
		deleteRecursively(local); // the store holds the only copy
		URI baseUri = URI.createURI("s3://library-bucket/models/library");
		Path state = Files.createDirectories(dir.resolve("upgrade-state"));
		Result result = new Result();

		DefaultPartitionManager manager = newManager(baseUri, library, PartitionedLibrary.V2_0_0);
		manager.installStore(new S3PartitionStore(s3)); // before the upgrade, which reads through it
		OnLoadUpgrade upgrade = OnLoadUpgrade.install(manager, state, library.getEvolution(),
				eModel(library, PartitionedLibrary.V2_0_0));
		result.partitions = upgrade.status().partitions;
		System.out.println("Installed on s3://library-bucket/models/library: " + upgrade.status());

		workWithTheModel(manager, rootId);
		result.upgradedByTheApplication = upgrade.getPartitionsUpgradedOnLoad();
		// The originals the L1 steps read are kept in the store too, beside the partitions, for every process.
		result.drainedBeforeTheRestart = drainHalf(upgrade, result.partitions);
		System.out.println(s3.list("models/library/.cambium/originals/").size() + " originals kept in the store");

		DefaultPartitionManager restarted = newManager(baseUri, library, PartitionedLibrary.V2_0_0);
		restarted.installStore(new S3PartitionStore(s3));
		OnLoadUpgrade again = OnLoadUpgrade.install(restarted, Files.createDirectories(dir.resolve("other-state")),
				library.getEvolution(), eModel(library, PartitionedLibrary.V2_0_0));
		result.drainedAfterTheRestart = again.drain(null, null).drained;
		result.status = again.status();

		// Checked as the driver would: a copy of the store, verified on disk.
		Path copy = dir.resolve("downloaded");
		download(s3, "models/library/", copy);
		result.verification = library.verifier().check(copy, dir.resolve("verify-spill"));
		return result;
	}

	/** Generates an ExtLibrary 1.0.0 model of {@code branches} branches and partitions it under {@code base}. */
	private static String partitionedModel(Path dir, Path base, int branches) throws Exception {
		Files.createDirectories(dir);
		Path file = dir.resolve("library-1.0.0.xmi");
		LibraryGenerator.generate(file, branches, 42);
		ModelPartitioner.Result partitioned = PartitionedLibrary.get().partition(file, base);
		System.out.println("Partitioned a 1.0.0 model into " + partitioned.partitions + " partitions");
		return partitioned.rootPartition;
	}

	/** A Tessera manager on the model, as an application makes one, knowing the package of the version it uses. */
	private static DefaultPartitionManager newManager(URI base, PartitionedLibrary library, String nsURI) {
		DefaultPartitionManager manager = new DefaultPartitionManager(base);
		EPackage ePackage = eModel(library, nsURI).getRootEPackage().getEPackage();
		manager.resourceSet().getPackageRegistry().put(nsURI, ePackage);
		return manager;
	}

	/** What an application does: opens the model at its root, and reads the loans of its first branch. */
	private static void workWithTheModel(DefaultPartitionManager manager, String rootId) {
		try (DefaultEvictionManager.Operation operation = manager.operation()) {
			Library system = (Library) manager.attachModel(rootId).root();
			Library branch = system.getBranches().get(0); // loads that branch's partition, at 2.0.0
			for (Loan loan : branch.getLoans()) {
				System.out.println("  " + branch.getName() + " lends \"" + loan.getBookTitle() + "\" for "
						+ loan.getDurationDays() + " days");
			}
		}
	}

	/** Drains until half the partitions are drained, then stops, as a shutdown would; returns how many it saved. */
	private static int drainHalf(OnLoadUpgrade upgrade, int partitions) throws IOException {
		BasicMonitor monitor = new BasicMonitor();
		OnLoadUpgrade.DrainReport report = upgrade.drain((partition, drained) -> {
			if (drained >= partitions / 2) {
				monitor.setCanceled(true);
			}
		}, monitor);
		System.out.println("Drain stopped part way: " + report + "; " + upgrade.status());
		return report.drained;
	}

	private static EModel eModel(PartitionedLibrary library, String nsURI) {
		for (EModel eModel : library.getEvolution().getModels()) {
			if (nsURI.equals(eModel.getRootEPackage().getNsURI())) {
				return eModel;
			}
		}
		throw new IllegalArgumentException(nsURI);
	}

	/** Puts every file under {@code from} into {@code s3} under {@code prefix}: partitions and Tessera's sidecars. */
	private static void upload(Path from, S3Api s3, String prefix) throws IOException {
		try (Stream<Path> files = Files.walk(from)) {
			for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
				s3.put(prefix + from.relativize(file).toString().replace('\\', '/'), Files.readAllBytes(file),
						S3Api.Precondition.none());
			}
		}
	}

	private static void deleteRecursively(Path path) throws IOException {
		try (Stream<Path> paths = Files.walk(path)) {
			for (Path each : (Iterable<Path>) paths.sorted(java.util.Comparator.reverseOrder())::iterator) {
				Files.delete(each);
			}
		}
	}

	/** Copies every object under {@code prefix} in {@code s3} to {@code to}, but the upgrade's own state. */
	private static void download(S3Api s3, String prefix, Path to) throws IOException {
		for (String key : s3.list(prefix)) {
			String path = key.substring(prefix.length());
			if (!path.startsWith(OnLoadUpgrade.STATE + "/")) {
				Path file = to.resolve(path);
				Files.createDirectories(file.getParent());
				Files.write(file, s3.get(key));
			}
		}
	}
}
