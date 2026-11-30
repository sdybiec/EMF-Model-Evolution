package com.humanfactor.emf.emodel.outofcore;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.xmi.XMLResource;

import com.humanfactor.emf.emodel.outofcore.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;
import com.humanfactor.emf.partitioning.store.ManifestCommit;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * The out-of-core driver of the design's §5.2, for a model in Tessera's default directory layout
 * ({@code <base>/partitions/<fragmentRootId>.xmi}). It migrates one partition at a time, each in its own
 * {@link ResourceSet} with a {@link PartitionScopedVersionCopier} per step, writes the result to a work directory
 * and drops it, and publishes the staged partitions only when every one has migrated. The original files are not
 * touched before that.
 * <p>
 * The chain runs in <em>passes</em>. A pass takes every partition through a run of consecutive steps; an L1 step
 * starts a new pass, because it reads neighbouring partitions and needs them at its own source version, which is
 * the version the previous pass left them at. A chain of L0 steps is one pass, and so is an L1 step followed by L0
 * steps. Steps of class L2 and L3, and undeclared steps, are refused.
 * <p>
 * A run that dies leaves the model as it was, or, if it dies while publishing by {@link #directorySwap}, in a
 * state {@link #recover} completes or undoes; every run recovers first.
 * <p>
 * Spike code. Not covered: mixed-version models (refused), dry run, a dead-letter directory, the audit file,
 * cancellation, and a per-partition {@code ResourceBudget}.
 */
public final class PartitionedMigrationDriver {

	private static final Pattern NS_URI = Pattern
			.compile("xmlns:[\\w.-]+=\"(" + Pattern.quote(ExtLibraryEvolution.NS_PREFIX) + "[0-9.]+)\"");

	/** Options for one run. */
	public static final class Options {
		/** How many neighbouring partitions an L1 step may hold resident. */
		public int neighbourBudget = 4;
		/**
		 * Read neighbours through a plain LRU resource set ({@link LruNeighbourReader}) instead of Tessera's own
		 * {@code PartitionManager} ({@link TesseraNeighbourReader}, the default). Same results and, since Tessera
		 * 1.1.2, the same memory; kept as a baseline.
		 */
		public boolean lruReader;
		/** Keep partitions the work directory's journal records as done, instead of migrating them again. */
		public boolean resume;
		/** Test hook: fail the run after this many partitions have been written in it. Negative: never. */
		public int failAfter = -1;
		/** Told of each partition staged, after its journal entry is written. May be {@code null}. */
		public Progress progress;
	}

	/** Progress, partition by partition. */
	public interface Progress {
		/**
		 * @param pass      the pass, from 0
		 * @param partition the partition's file name
		 * @param migrated  partitions migrated so far in this run, over all passes
		 */
		void staged(int pass, String partition, int migrated);
	}

	/** What {@link #recover} found and did. */
	public enum Recovery {
		/** No publish was interrupted. */
		NONE,
		/** A swap died between its two renames; the original partitions were put back. */
		ROLLED_BACK,
		/** A swap died after its second rename; the leftover original partitions were deleted. */
		COMPLETED
	}

	/** What a run did. */
	public static final class Report {
		public int partitions;
		public final List<String> passes = new ArrayList<String>();
		public int partitionsMigrated;
		public int partitionsSkippedOnResume;
		public long objectsCopied;
		public long proxiesTranslated;
		public int maxResourcesPerPartition;
		public long neighbourReads;
		public long neighbourLoads;
		public int maxNeighboursResident;
		public long millis;

		@Override
		public String toString() {
			return "partitions=" + partitions + " passes=" + passes + " migrated=" + partitionsMigrated
					+ " skippedOnResume=" + partitionsSkippedOnResume + " objectsCopied=" + objectsCopied
					+ " proxiesTranslated=" + proxiesTranslated + " maxResourcesPerPartition="
					+ maxResourcesPerPartition + " neighbourReads=" + neighbourReads + " neighbourLoads="
					+ neighbourLoads + " maxNeighboursResident=" + maxNeighboursResident + " millis=" + millis;
		}
	}

	/** Publishes the staged partitions, all or nothing. */
	public interface Publisher {
		void publish(Path stagedPartitions) throws IOException;
	}

	private final ExtLibraryEvolution extLibrary;

	public PartitionedMigrationDriver(ExtLibraryEvolution extLibrary) {
		this.extLibrary = extLibrary;
	}

	/**
	 * Migrates the model at {@code base} to {@code targetNsURI}, staging in {@code work}, then publishes with
	 * {@code publisher} and deletes {@code work}. On failure {@code work} is kept, for a run with
	 * {@link Options#resume}, or for {@link #abort}; the model at {@code base} is unchanged.
	 */
	public Report migrate(Path base, String targetNsURI, Path work, Publisher publisher, Options options)
			throws IOException, ModelEvolutionException {
		long start = System.nanoTime();
		Report report = new Report();
		recover(base);
		List<Path> partitions = listPartitions(base);
		report.partitions = partitions.size();
		String sourceNsURI = detectVersion(partitions);
		List<List<CopierMigrator>> passes = planPasses(extLibrary.chain(sourceNsURI, targetNsURI));
		if (passes.isEmpty()) {
			// Already at the target: nothing to publish, and any staged work is stale.
			deleteRecursively(work);
			report.millis = (System.nanoTime() - start) / 1_000_000;
			return report;
		}
		Path input = base;
		for (int p = 0; p < passes.size(); p++) {
			List<CopierMigrator> pass = passes.get(p);
			report.passes.add(describe(pass));
			Path passDir = work.resolve("pass-" + p);
			runPass(p, pass, input, passDir, report, options);
			input = passDir;
		}
		publisher.publish(input.resolve("partitions"));
		deleteRecursively(work);
		report.millis = (System.nanoTime() - start) / 1_000_000;
		return report;
	}

	/** Discards a failed run's staged work. */
	public static void abort(Path work) throws IOException {
		deleteRecursively(work);
	}

	/**
	 * Groups the chain into passes, refusing L2, L3 and undeclared steps: an L1 step starts a new pass, an L0 step
	 * joins the current one.
	 */
	public static List<List<CopierMigrator>> planPasses(List<CopierMigrator> chain) {
		List<List<CopierMigrator>> passes = new ArrayList<List<CopierMigrator>>();
		List<CopierMigrator> current = null;
		for (CopierMigrator step : chain) {
			MigrationLocality declared = step.getClass().getAnnotation(MigrationLocality.class);
			Locality locality = declared == null ? Locality.L3 : declared.value();
			if (locality == Locality.L2 || locality == Locality.L3) {
				throw new IllegalStateException("The step " + step.getSourceEModelPackageURI() + " -> "
						+ step.getTargetEModelPackageURI() + " (" + step.getClass().getSimpleName() + ") is "
						+ locality + (declared == null ? " (it declares no @MigrationLocality)" : "")
						+ ", which the out-of-core path does not run");
			}
			if (current == null || locality == Locality.L1) {
				current = new ArrayList<CopierMigrator>();
				passes.add(current);
			}
			current.add(step);
		}
		return passes;
	}

	private void runPass(int passIndex, List<CopierMigrator> pass, Path input, Path passDir, Report report,
			Options options) throws IOException, ModelEvolutionException {
		Path staged = passDir.resolve("partitions");
		Path journal = passDir.resolve("journal.txt");
		Set<String> done = new HashSet<String>();
		if (options.resume && Files.exists(journal)) {
			// A partition is done if the journal names it and its staged file is there. A run killed while
			// appending can leave a partial last line; rewriting the journal from the entries that hold drops it.
			for (String name : Files.readAllLines(journal, StandardCharsets.UTF_8)) {
				if (Files.isRegularFile(staged.resolve(name))) {
					done.add(name);
				}
			}
			List<String> entries = new ArrayList<String>(done);
			Collections.sort(entries);
			Files.write(journal, entries, StandardCharsets.UTF_8);
		} else {
			deleteRecursively(passDir);
		}
		Files.createDirectories(staged);
		copySidecars(input, passDir);

		CopierMigrator first = pass.get(0);
		boolean readsNeighbours = first.getClass().getAnnotation(MigrationLocality.class).value() == Locality.L1;
		NeighbourReader reader = null;
		if (readsNeighbours) {
			reader = options.lruReader
					? new LruNeighbourReader(extLibrary.newResourceSet(), options.neighbourBudget)
					: new TesseraNeighbourReader(input, extLibrary.getEPackage(first.getSourceEModelPackageURI()),
							options.neighbourBudget);
		}

		for (Path partition : listPartitions(input)) {
			String name = partition.getFileName().toString();
			if (done.contains(name)) {
				report.partitionsSkippedOnResume++;
				continue;
			}
			Path temp = staged.resolve(name + ".tmp");
			migratePartition(partition, pass, reader, temp, report);
			Files.move(temp, staged.resolve(name), StandardCopyOption.ATOMIC_MOVE,
					StandardCopyOption.REPLACE_EXISTING);
			Files.write(journal, Collections.singletonList(name), StandardCharsets.UTF_8, StandardOpenOption.CREATE,
					StandardOpenOption.APPEND);
			report.partitionsMigrated++;
			if (options.progress != null) {
				options.progress.staged(passIndex, name, report.partitionsMigrated);
			}
			if (options.failAfter >= 0 && report.partitionsMigrated >= options.failAfter) {
				throw new IOException("Injected failure after " + report.partitionsMigrated + " partitions");
			}
		}
		if (reader != null) {
			report.neighbourReads += reader.getResolves();
			report.neighbourLoads += reader.getLoads();
			report.maxNeighboursResident = Math.max(report.maxNeighboursResident, reader.getMaxResident());
		}
	}

	/** Migrates one partition through the pass's steps and saves it to {@code target}. */
	private void migratePartition(Path partition, List<CopierMigrator> pass, NeighbourReader reader, Path target,
			Report report) throws IOException, ModelEvolutionException {
		ResourceSet resourceSet = extLibrary.newResourceSet();
		URI uri = URI.createFileURI(partition.toAbsolutePath().toString());
		Resource input;
		try {
			input = resourceSet.getResource(uri, true);
		} catch (RuntimeException e) {
			throw new IOException("Could not read the partition " + partition.getFileName() + ": " + e.getMessage(),
					e);
		}
		if (input.getContents().size() != 1) {
			throw new IOException("The partition " + partition.getFileName() + " holds "
					+ input.getContents().size() + " roots, not one");
		}
		EObject current = input.getContents().get(0);
		for (CopierMigrator step : pass) {
			BasicMonitor monitor = new BasicMonitor();
			VersionCopier copier = step.prepare(current, monitor);
			if (!(copier instanceof PartitionScopedVersionCopier)) {
				throw new ModelEvolutionException("The step " + step.getClass().getSimpleName()
						+ " does not create a PartitionScopedVersionCopier");
			}
			PartitionScopedVersionCopier scoped = (PartitionScopedVersionCopier) copier;
			scoped.enterPartitionScope(step == pass.get(0) ? reader : null);
			EObject migrated = step.upgrade(current, copier, monitor);
			step.finalize(current, migrated, copier, monitor);
			if (!copier.getErrors().isEmpty()) {
				throw new ModelEvolutionException("Migrating " + partition.getFileName() + " with "
						+ step.getClass().getSimpleName() + ": " + copier.getErrors());
			}
			report.objectsCopied += copier.size();
			report.proxiesTranslated += scoped.getTranslatedProxyCount();
			if (step == pass.get(0)) {
				// §5.1's guard: copying this partition loaded no other.
				int resources = resourceSet.getResources().size();
				report.maxResourcesPerPartition = Math.max(report.maxResourcesPerPartition, resources);
				if (resources != 1) {
					throw new IllegalStateException("Migrating " + partition.getFileName() + " loaded " + resources
							+ " resources: " + resourceSet.getResources());
				}
				// The source is no longer needed: later steps read the previous step's copy.
				input.unload();
			}
			current = migrated;
		}
		// Under the partition's own URI, so every href is written relative to it, as in the input.
		Resource output = current.eResource();
		output.setURI(uri);
		Map<Object, Object> saveOptions = new HashMap<Object, Object>();
		saveOptions.put(XMLResource.OPTION_ENCODING, "UTF-8");
		try (OutputStream out = Files.newOutputStream(target)) {
			output.save(out, saveOptions);
		}
		output.unload();
	}

	/** The single version every partition is at. Peeks at each file's namespace declarations. */
	static String detectVersion(List<Path> partitions) throws IOException {
		Set<String> versions = new HashSet<String>();
		byte[] head = new byte[4096];
		for (Path partition : partitions) {
			int read;
			try (InputStream in = Files.newInputStream(partition)) {
				read = in.readNBytes(head, 0, head.length);
			}
			Matcher m = NS_URI.matcher(new String(head, 0, read, StandardCharsets.UTF_8));
			if (!m.find()) {
				throw new IOException("No ExtLibrary namespace in " + partition);
			}
			versions.add(m.group(1));
		}
		if (versions.size() != 1) {
			throw new IOException("The partitions are at " + versions.size() + " versions " + versions
					+ "; the spike migrates a single-version model only");
		}
		return versions.iterator().next();
	}

	public static List<Path> listPartitions(Path base) throws IOException {
		List<Path> partitions = new ArrayList<Path>();
		try (DirectoryStream<Path> files = Files.newDirectoryStream(base.resolve("partitions"), "*.xmi")) {
			for (Path file : files) {
				partitions.add(file);
			}
		}
		Collections.sort(partitions);
		return partitions;
	}

	/** Tessera's catalog and reference-index sidecars hold only IDs, so they carry over unchanged. */
	private static void copySidecars(Path from, Path to) throws IOException {
		if (from.equals(to)) {
			return;
		}
		try (DirectoryStream<Path> files = Files.newDirectoryStream(from, "*.properties")) {
			for (Path file : files) {
				Files.copy(file, to.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
			}
		}
	}

	private static String describe(List<CopierMigrator> pass) {
		StringBuilder s = new StringBuilder();
		for (CopierMigrator step : pass) {
			if (s.length() == 0) {
				s.append(version(step.getSourceEModelPackageURI()));
			}
			s.append(" -> ").append(version(step.getTargetEModelPackageURI())).append(" (")
					.append(step.getClass().getAnnotation(MigrationLocality.class).value()).append(')');
		}
		return s.toString();
	}

	private static String version(String nsURI) {
		return nsURI.substring(nsURI.lastIndexOf('/') + 1);
	}

	/**
	 * Swaps the staged {@code partitions/} directory in for the live one: two renames, then the old partitions,
	 * moved aside to {@code partitions.previous}, are deleted. A process that dies part way leaves a state
	 * {@link #recover} recognises.
	 */
	public static Publisher directorySwap(final Path base) {
		return directorySwap(base, null, null);
	}

	/** {@link #directorySwap(Path)} with test hooks run between the two renames and after the second. */
	static Publisher directorySwap(final Path base, final Runnable betweenRenames, final Runnable afterSwap) {
		return new Publisher() {
			@Override
			public void publish(Path stagedPartitions) throws IOException {
				Path live = base.resolve("partitions");
				Path previous = base.resolve(PREVIOUS);
				deleteRecursively(previous);
				Files.move(live, previous, StandardCopyOption.ATOMIC_MOVE);
				if (betweenRenames != null) {
					betweenRenames.run();
				}
				Files.move(stagedPartitions, live, StandardCopyOption.ATOMIC_MOVE);
				if (afterSwap != null) {
					afterSwap.run();
				}
				deleteRecursively(previous);
			}
		};
	}

	private static final String PREVIOUS = "partitions.previous";

	/**
	 * Finishes or undoes a {@link #directorySwap} that a dead process interrupted, so the model under {@code base}
	 * is whole: at its old version if the swap died between its renames (the staged work is kept, so a run with
	 * {@link Options#resume} publishes it again), at its new one if it died after them. Safe to call at any time;
	 * {@link #migrate} calls it first.
	 */
	public static Recovery recover(Path base) throws IOException {
		Path live = base.resolve("partitions");
		Path previous = base.resolve(PREVIOUS);
		if (!Files.exists(previous)) {
			return Recovery.NONE;
		}
		if (!Files.exists(live)) {
			// Died between the renames: the live directory was moved aside and nothing replaced it.
			Files.move(previous, live, StandardCopyOption.ATOMIC_MOVE);
			return Recovery.ROLLED_BACK;
		}
		// Died after the second rename, perhaps while deleting the old partitions: finish deleting them.
		deleteRecursively(previous);
		return Recovery.COMPLETED;
	}

	/** Stages every partition into a Tessera {@link ManifestCommit} and commits once, or aborts. */
	public static Publisher manifestCommit(final ManifestCommit commit) {
		return new Publisher() {
			@Override
			public void publish(Path stagedPartitions) throws IOException {
				try {
					for (Path partition : listPartitions(stagedPartitions.getParent())) {
						commit.stage(URI.createFileURI(partition.toAbsolutePath().toString()),
								Files.readAllBytes(partition));
					}
					commit.commit();
				} catch (IOException | RuntimeException e) {
					commit.abort();
					throw e;
				}
			}
		};
	}

	static void deleteRecursively(Path path) throws IOException {
		if (!Files.exists(path)) {
			return;
		}
		Files.walkFileTree(path, new SimpleFileVisitor<Path>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
				Files.delete(file);
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult postVisitDirectory(Path dir, IOException e) throws IOException {
				Files.delete(dir);
				return FileVisitResult.CONTINUE;
			}
		});
	}
}
