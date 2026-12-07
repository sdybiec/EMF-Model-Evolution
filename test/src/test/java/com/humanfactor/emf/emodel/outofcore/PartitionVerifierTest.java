package com.humanfactor.emf.emodel.outofcore;

import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertOracleClean;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Options;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.partitioning.PartitionVerifier;

/**
 * The partition-by-partition oracle fails on the damage it is meant to find. Each test breaks a migrated 2.1.0
 * model in one place, by editing one partition file as text, and expects the oracle to name it.
 */
public class PartitionVerifierTest {

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private Path base;
	private Path rootFile;
	private PartitionVerifier.Result clean;

	@Before
	public void migrateAModel() throws Exception {
		base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, 3, 5);
		ExtLibraryEvolution.get().driver().migrate(base, ExtLibraryEvolution.V2_1_0,
				temp.getRoot().toPath().resolve("work"), PartitionedMigrationDriver.directorySwap(base), new Options());
		for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
			if (read(partition).contains("name=\"Central System\"")) {
				rootFile = partition;
			}
		}
		clean = assertOracleClean(base, spill());
		assertTrue(clean.joinsChecked > 0);
	}

	@Test
	public void aMissingPartitionIsDangling() throws Exception {
		Path branch = aBranch();
		Files.delete(branch);
		assertProblem("dangling", branch.getFileName().toString());
	}

	@Test
	public void aValueThatNoLongerMatchesItsSourceBreaksAJoin() throws Exception {
		// Rename a system-wide writer, in the root: books in other partitions still carry the old authorName.
		replaceFirst(rootFile, "(<writers [^>]*name=\")([^\"]*)(\")", "$1Nobody, Noone$3");
		assertProblem("authorName", "'Nobody, Noone'");
	}

	@Test
	public void aLinkWhoseOppositeIsGoneIsNotMirrored() throws Exception {
		// Drop one entry of a root writer's Writer.books; the book, in a branch, still names the writer.
		replaceFirst(rootFile, "<books href=\"[^\"]*\"/>", "");
		assertProblem("Book.author", "is not mirrored by books");
	}

	@Test
	public void aPartitionLeftAtAnOlderVersionIsCaught() throws Exception {
		Path branch = aBranch();
		String xml = read(branch);
		assertTrue(xml.contains(ExtLibraryEvolution.V2_1_0));
		// The same partition as 2.0.0 would have it: older nsURI, and without the attribute 2.1.0 added.
		Files.write(branch, xml.replace(ExtLibraryEvolution.V2_1_0, ExtLibraryEvolution.V2_0_0)
				.replaceAll(" authorName=\"[^\"]*\"", "").getBytes(StandardCharsets.UTF_8));
		assertProblem("but", "is at " + ExtLibraryEvolution.V2_0_0);
	}

	@Test
	public void anIdInTwoPartitionsIsADuplicate() throws Exception {
		// Give an object in one branch the ID of an object in another, as a step copying an object across would.
		List<Path> branches = new java.util.ArrayList<Path>(PartitionedMigrationDriver.listPartitions(base));
		branches.remove(rootFile);
		Matcher taken = Pattern.compile("<books [^>]*xmi:id=\"([^\"]*)\"").matcher(read(branches.get(0)));
		assertTrue(taken.find());
		// Rename one of its books' IDs throughout its own file, so that the file still loads.
		String xml = read(branches.get(1));
		Matcher renamed = Pattern.compile("<books [^>]*xmi:id=\"([^\"]*)\"").matcher(xml);
		assertTrue(renamed.find());
		Files.write(branches.get(1), xml.replace(renamed.group(1), taken.group(1)).getBytes(StandardCharsets.UTF_8));
		assertProblem("duplicate ID: " + taken.group(1), branches.get(0).getFileName().toString(),
				branches.get(1).getFileName().toString());
	}

	@Test
	public void theFingerprintSeesAChangedValue() throws Exception {
		replaceFirst(aBranch(), "( copies=\")(\\d+)(\")", "$1999$3");
		PartitionVerifier.Result changed = assertOracleClean(base, spill());
		List<String> differences = clean.fingerprint.differences(changed.fingerprint);
		assertEquals(differences.toString(), 1, differences.size());
		assertTrue(differences.get(0), differences.get(0).startsWith("attribute Book.copies"));
		assertNotEquals(clean.fingerprint, changed.fingerprint);
	}

	private void assertProblem(String... fragments) throws IOException {
		PartitionVerifier.Result result = ExtLibraryModels.oracle().check(base, spill());
		for (String problem : result.problems) {
			boolean all = true;
			for (String fragment : fragments) {
				all &= problem.contains(fragment);
			}
			if (all) {
				return;
			}
		}
		fail("No problem mentions all of " + java.util.Arrays.toString(fragments) + ": " + result.problems);
	}

	private Path aBranch() throws IOException {
		for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
			if (!partition.equals(rootFile)) {
				return partition;
			}
		}
		throw new IllegalStateException("no branch");
	}

	private Path spill() {
		return temp.getRoot().toPath().resolve("spill");
	}

	private static String read(Path file) throws IOException {
		return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
	}

	private static void replaceFirst(Path file, String regex, String replacement) throws IOException {
		String xml = read(file);
		Matcher m = Pattern.compile(regex).matcher(xml);
		assertTrue("no " + regex + " in " + file.getFileName(), m.find());
		Files.write(file, m.replaceFirst(replacement).getBytes(StandardCharsets.UTF_8));
	}
}
