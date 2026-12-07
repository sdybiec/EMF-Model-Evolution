package com.humanfactor.emf.emodel.outofcore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.Diagnostic;
import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.humanfactor.emf.emodel.outofcore.migrator.ExtLibraryMigratorV1_1_0;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader.UnresolvedReferences;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;
import com.humanfactor.emf.upgrade.MigrationCancelledException;
import com.humanfactor.emf.upgrade.MigrationMetrics;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * The upgrade engine, on one document of several: a Tessera partition, which refers to objects in other
 * partitions. The stream and in-memory upgrades keep those references, written back as they were read, unless
 * told to remove them; and a failing step is named.
 */
public class CrossDocumentUpgradeTest {

	private static final Pattern HREF = Pattern.compile("href=\"([^\"]*)\"");

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final ExtLibraryEvolution extLibrary = ExtLibraryEvolution.get();

	/** A partitioned model at {@code version}, and one of its branch partitions, which has references out. */
	private Path branchAt(String version) throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, 11, 6);
		if (!ExtLibraryEvolution.V1_0_0.equals(version)) {
			extLibrary.driver().migrate(base, version, temp.getRoot().toPath().resolve("work"),
					PartitionedMigrationDriver.directorySwap(base), new PartitionedMigrationDriver.Options());
		}
		for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
			String xml = read(partition);
			if (!xml.contains("Central System") && hrefs(xml).size() > 3) {
				return partition;
			}
		}
		throw new IllegalStateException("no branch with references out");
	}

	@Test
	public void theStreamUpgradeKeepsReferencesToOtherDocumentsAsTheyWere() throws Exception {
		Path branch = branchAt(ExtLibraryEvolution.V1_1_0);
		String before = read(branch);
		String after = streamUpgrade(new EModelEvolutionModelUpgrader(extLibrary.getEvolution()), branch,
				ExtLibraryEvolution.V1_1_0, ExtLibraryEvolution.V2_0_0);

		assertEquals("every reference to another partition, written as it was", hrefs(before), hrefs(after));
		assertTrue(after.contains(ExtLibraryEvolution.V2_0_0));
		assertFalse("no reference names the old version", after.contains(ExtLibraryEvolution.V1_1_0));
	}

	@Test
	public void eachPartitionStreamUpgradedIsWhatTheOfflineDriverWrites() throws Exception {
		// Every partition, the root (which holds the others as containment proxies) included: the stream upgrade
		// keeps each object's ID and copies no child partition into its parent.
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, 19, 5);
		extLibrary.driver().migrate(base, ExtLibraryEvolution.V1_1_0, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), new PartitionedMigrationDriver.Options());
		Path offline = OutOfCoreAssertions.copy(base, temp.getRoot().toPath().resolve("offline"));
		extLibrary.driver().migrate(offline, ExtLibraryEvolution.V2_0_0, temp.getRoot().toPath().resolve("work2"),
				PartitionedMigrationDriver.directorySwap(offline), new PartitionedMigrationDriver.Options());
		for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
			String upgraded = streamUpgrade(new EModelEvolutionModelUpgrader(extLibrary.getEvolution()), partition,
					ExtLibraryEvolution.V1_1_0, ExtLibraryEvolution.V2_0_0);
			assertEquals(partition.getFileName().toString(),
					read(offline.resolve(PartitionedMigrationDriver.PARTITIONS).resolve(partition.getFileName())),
					upgraded);
		}
	}

	@Test
	public void removeIsCambium10sBehaviour() throws Exception {
		Path branch = branchAt(ExtLibraryEvolution.V1_1_0);
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(extLibrary.getEvolution());
		upgrader.setUnresolvedReferences(UnresolvedReferences.REMOVE);
		String after = streamUpgrade(upgrader, branch, ExtLibraryEvolution.V1_1_0, ExtLibraryEvolution.V2_0_0);
		assertTrue("the references out were removed: " + hrefs(after), hrefs(after).isEmpty());
	}

	@Test
	public void anL1StepStillReadsTheOtherDocuments() throws Exception {
		// 1.0.0 -> 1.1.0 copies each loan's book title, from a book that is often in another partition.
		Path branch = branchAt(ExtLibraryEvolution.V1_0_0);
		String before = read(branch);
		String after = streamUpgrade(new EModelEvolutionModelUpgrader(extLibrary.getEvolution()), branch,
				ExtLibraryEvolution.V1_0_0, ExtLibraryEvolution.V1_1_0);
		int loans = count(after, "<loans ");
		assertTrue(loans > 0);
		assertEquals("every loan has its book's title, wherever the book is", loans, count(after, " bookTitle="));
		assertEquals(hrefs(before), hrefs(after));
	}

	@Test
	public void theInMemoryUpgradeKeepsReferencesToOtherDocuments() throws Exception {
		Path branch = branchAt(ExtLibraryEvolution.V1_1_0);
		List<String> before = hrefs(read(branch));
		for (boolean resolvedFirst : new boolean[] { false, true }) {
			ResourceSet resourceSet = extLibrary.newResourceSet();
			Resource resource = resourceSet.getResource(URI.createFileURI(branch.toString()), true);
			if (resolvedFirst) {
				// The caller has followed the references: they are real objects in other resources now.
				EcoreUtil.resolveAll(resource);
				assertTrue(resourceSet.getResources().size() > 1);
			}
			EObject upgraded = new EModelEvolutionModelUpgrader(extLibrary.getEvolution()).upgrade(
					resource.getContents().get(0), extLibrary.getEModel(ExtLibraryEvolution.V1_1_0),
					extLibrary.getEModel(ExtLibraryEvolution.V2_0_0), new BasicMonitor());
			Resource out = upgraded.eResource();
			out.setURI(URI.createFileURI(branch.toString()));
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			out.save(bytes, Collections.singletonMap(XMLResource.OPTION_ENCODING, "UTF-8"));
			String after = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
			assertEquals("resolved first: " + resolvedFirst, before, hrefs(after));
			assertFalse(after.contains(ExtLibraryEvolution.V1_1_0));
		}
	}

	@Test
	public void aFailingStepIsNamedAndItsFailureRecorded() throws Exception {
		Path branch = branchAt(ExtLibraryEvolution.V1_1_0);
		Object registered = IMigrator.Registry.INSTANCE.get(ExtLibraryEvolution.V1_1_0);
		IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V1_1_0, new FailingMigrator(new IllegalStateException("boom")));
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(extLibrary.getEvolution());
		try {
			streamUpgrade(upgrader, branch, ExtLibraryEvolution.V1_1_0, ExtLibraryEvolution.V2_0_0);
			fail("The step's failure must surface");
		} catch (ModelEvolutionException expected) {
			assertEquals("1.1.0", expected.getFromVersion());
			assertEquals("2.0.0", expected.getToVersion());
			assertEquals(FailingMigrator.class.getName(), expected.getMigratorName());
			assertTrue(expected.getCause() instanceof IllegalStateException);
			assertTrue(expected.getMessage(), expected.getMessage().endsWith(
					"(step 1.1.0 -> 2.0.0, " + FailingMigrator.class.getName() + ")"));
		} finally {
			IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V1_1_0, registered);
		}
		MigrationMetrics metrics = upgrader.getLastRunMetrics();
		assertNotNull("the failed run's metrics, not the previous run's", metrics);
		assertTrue(metrics.isFailed());
		assertEquals("1.1.0", metrics.getFailure().getFromVersion());
		assertEquals(FailingMigrator.class.getName(), metrics.getFailure().getMigratorName());
		assertTrue(metrics.render(), metrics.render().contains("failed"));
	}

	@Test
	public void aStepsOwnExceptionKeepsItsType() throws Exception {
		MigrationCancelledException thrown = new MigrationCancelledException("stopped by the step");
		Object registered = IMigrator.Registry.INSTANCE.get(ExtLibraryEvolution.V1_1_0);
		IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V1_1_0, new FailingMigrator(thrown));
		try {
			Path branch = branchAt(ExtLibraryEvolution.V1_1_0);
			Resource resource = extLibrary.newResourceSet().getResource(URI.createFileURI(branch.toString()), true);
			// 1.0.0 -> 2.0.0 would need the whole model; from 1.1.0 the chain is the one failing step.
			new EModelEvolutionModelUpgrader(extLibrary.getEvolution()).upgrade(resource.getContents().get(0),
					extLibrary.getEModel(ExtLibraryEvolution.V1_1_0), extLibrary.getEModel(ExtLibraryEvolution.V2_0_0),
					new BasicMonitor());
			fail("The step's exception must surface");
		} catch (MigrationCancelledException expected) {
			assertSame("not re-wrapped", thrown, expected);
			assertEquals("1.1.0", expected.getFromVersion());
		} finally {
			IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V1_1_0, registered);
		}
	}

	private String streamUpgrade(EModelEvolutionModelUpgrader upgrader, Path document, String from, String to)
			throws Exception {
		try (InputStream in = Files.newInputStream(document);
				InputStream upgraded = upgrader.upgradeModel(in, URI.createFileURI(document.toString()), from, to,
						new BasicMonitor())) {
			return new String(upgraded.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	private static List<String> hrefs(String xml) {
		List<String> hrefs = new ArrayList<String>();
		Matcher m = HREF.matcher(xml);
		while (m.find()) {
			hrefs.add(m.group(1));
		}
		Collections.sort(hrefs);
		return hrefs;
	}

	private static int count(String text, String part) {
		int count = 0;
		for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + 1)) {
			count++;
		}
		return count;
	}

	private static String read(Path file) throws IOException {
		return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
	}

	/** The 1.1.0 step, failing with {@code failure} once it has copied. */
	@MigrationLocality(Locality.L0)
	static final class FailingMigrator extends ExtLibraryMigratorV1_1_0 {
		private final Exception failure;

		FailingMigrator(Exception failure) {
			this.failure = failure;
		}

		@Override
		public EObject upgrade(EObject source, VersionCopier copier, Monitor monitor) throws ModelEvolutionException {
			super.upgrade(source, copier, monitor);
			if (failure instanceof ModelEvolutionException) {
				throw (ModelEvolutionException) failure;
			}
			throw (RuntimeException) failure;
		}
	}
}
