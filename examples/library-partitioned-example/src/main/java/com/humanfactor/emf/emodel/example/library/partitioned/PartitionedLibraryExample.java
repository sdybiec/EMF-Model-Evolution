package com.humanfactor.emf.emodel.example.library.partitioned;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import com.humanfactor.emf.emodel.example.library.partitioned.data.LibraryGenerator;
import com.humanfactor.emf.emodel.example.library.partitioned.runtime.PartitionedLibrary;
import com.humanfactor.emf.emodel.partitioning.ModelPartitioner;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;

/**
 * The walkthrough in one run: generate an ExtLibrary 1.0.0 model, partition it per branch, and migrate it to 2.1.0
 * one partition at a time, moving each loan to its book's branch on the way, and verifying it before it is published.
 *
 * <pre>
 * java …PartitionedLibraryExample [directory] [branches]
 * </pre>
 */
public final class PartitionedLibraryExample {

	private PartitionedLibraryExample() {
	}

	public static void main(String[] args) throws Exception {
		Path dir = Paths.get(args.length > 0 ? args[0] : "target/partitioned-example");
		int branches = args.length > 1 ? Integer.parseInt(args[1]) : 50;
		PartitionedMigrationDriver.Report report = run(dir, branches);
		System.out.println(report);
	}

	/** Runs the walkthrough under {@code dir}, which must not hold a model yet, and returns the migration report. */
	public static PartitionedMigrationDriver.Report run(Path dir, int branches) throws Exception {
		PartitionedLibrary library = PartitionedLibrary.get();

		// 1. A model that is one XMI file, as most models are before they are partitioned.
		Files.createDirectories(dir);
		Path file = dir.resolve("library-1.0.0.xmi");
		int objects = LibraryGenerator.generate(file, branches, 42);
		System.out.println("Generated " + objects + " objects into " + file);

		// 2. Partitioned by Tessera on the references the metamodel marks: one partition per branch library.
		Path base = dir.resolve("library");
		ModelPartitioner.Result partitioned = library.partition(file, base);
		System.out.println("Partitioned into " + partitioned.partitions + " partitions under " + base);

		// 3. Migrated to 2.1.0 one partition at a time, in passes: 1.0.0 -> 1.1.0 (L1) -> 2.0.0 (L0), then
		// 2.0.0 -> 2.1.0 (L2), whose loans move to their book's branch. Checked, then published all at once.
		PartitionedMigrationDriver.Options options = new PartitionedMigrationDriver.Options();
		options.verifier = library.verifier();
		return library.driver().migrate(base, PartitionedLibrary.V2_1_0, dir.resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), options);
	}
}
