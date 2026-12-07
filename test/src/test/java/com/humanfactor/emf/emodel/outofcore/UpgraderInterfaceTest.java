package com.humanfactor.emf.emodel.outofcore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.humanfactor.emf.emodel.epackage.util.EModelEvolutionResourceSet;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.upgrade.ContentTypeStatus;
import com.humanfactor.emf.upgrade.IModelUpgrader;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.NewerVersionException;

/**
 * What an application that loads its models itself needs from {@link IModelUpgrader}, through the interface: to tell
 * a newer version from an unknown one, the old version's packages, and an upgrade by content type.
 */
public class UpgraderInterfaceTest {

	private static final String NEWER = ExtLibraryEvolution.NS_PREFIX + "3.0.0";

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final ExtLibraryEvolution extLibrary = ExtLibraryEvolution.get();
	private final IModelUpgrader upgrader = new EModelEvolutionModelUpgrader(extLibrary.getEvolution());

	@Test
	public void itTellsNewerFromUnknown() {
		assertEquals(ContentTypeStatus.CURRENT, upgrader.classify(ExtLibraryEvolution.V2_2_0));
		assertEquals(ContentTypeStatus.OLDER, upgrader.classify(ExtLibraryEvolution.V2_1_0));
		assertEquals(ContentTypeStatus.OLDER, upgrader.classify(ExtLibraryEvolution.V1_0_0));
		assertEquals(ContentTypeStatus.NEWER, upgrader.classify(NEWER));
		assertEquals("an older version it never had", ContentTypeStatus.UNKNOWN,
				upgrader.classify(ExtLibraryEvolution.NS_PREFIX + "0.9.0"));
		assertEquals(ContentTypeStatus.UNKNOWN, upgrader.classify("http://www.example.com/Other/9.0.0"));
		assertEquals(ContentTypeStatus.UNKNOWN, upgrader.classify(null));
	}

	@Test
	public void aNewerVersionIsANewerVersionException() throws Exception {
		try {
			upgrader.needsUpgrade(NEWER);
			fail("a newer version must not pass for one it can upgrade");
		} catch (NewerVersionException expected) {
			assertEquals(NEWER, expected.getContentType());
			assertEquals(ExtLibraryEvolution.V2_2_0, expected.getNewestKnownContentType());
		}
		try (InputStream in = new ByteArrayInputStream(new byte[0])) {
			upgrader.upgradeModel(in, NEWER, ExtLibraryEvolution.V2_1_0, new BasicMonitor());
			fail("a newer version cannot be upgraded");
		} catch (NewerVersionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("newer release"));
		}
		try {
			upgrader.getEPackages(NEWER);
			fail("a newer version has no packages here");
		} catch (NewerVersionException expected) {
			// as for the upgrade
		}
	}

	@Test
	public void itGivesAnOldVersionsPackages() throws Exception {
		List<EPackage> packages = upgrader.getEPackages(ExtLibraryEvolution.V1_0_0);
		assertEquals(ExtLibraryEvolution.V1_0_0, packages.get(0).getNsURI());
		try {
			upgrader.getEPackages("http://www.example.com/Other/9.0.0");
			fail("an unknown content type has no packages");
		} catch (ModelEvolutionException expected) {
			assertTrue(!(expected instanceof NewerVersionException));
		}
	}

	@Test
	public void itUpgradesALoadedModelByContentType() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, 5, 3);
		Path partition = PartitionedMigrationDriver.listPartitions(base).get(0);
		// Loaded as it is, at 1.0.0, through the evolution's own resource set.
		ResourceSet resourceSet = new EModelEvolutionResourceSet(extLibrary.getEvolution());
		Resource resource = resourceSet.getResource(URI.createFileURI(partition.toString()), true);
		EObject root = resource.getContents().get(0);
		assertEquals(ExtLibraryEvolution.V1_0_0, root.eClass().getEPackage().getNsURI());

		EObject upgraded = upgrader.upgrade(root, ExtLibraryEvolution.V1_0_0,
				ExtLibraryEvolution.V2_1_0, new BasicMonitor());
		assertEquals(ExtLibraryEvolution.V2_1_0, upgraded.eClass().getEPackage().getNsURI());
	}

	@Test
	public void theDefaultsServeAnyUpgrader() throws Exception {
		IModelUpgrader minimal = new IModelUpgrader() {
			@Override
			public InputStream upgradeModel(InputStream in, String source, String target, Monitor monitor) {
				return in;
			}

			@Override
			public boolean needsUpgrade(String contentType) throws ModelEvolutionException {
				if ("new".equals(contentType)) {
					throw new NewerVersionException("new", "current");
				}
				if (!"old".equals(contentType) && !"current".equals(contentType)) {
					throw new ModelEvolutionException("unknown");
				}
				return "old".equals(contentType);
			}

			@Override
			public int getNumberOfUpgradesNeeded(String source, String target) {
				return 1;
			}

			@Override
			public int getUpgradedFileSize() {
				return 0;
			}

			@Override
			public String getMostRecentContentType() {
				return "current";
			}

			@Override
			public void setResourceSet(ResourceSet resourceSet) {
			}
		};
		assertEquals(ContentTypeStatus.OLDER, minimal.classify("old"));
		assertEquals(ContentTypeStatus.CURRENT, minimal.classify("current"));
		assertEquals(ContentTypeStatus.NEWER, minimal.classify("new"));
		assertEquals(ContentTypeStatus.UNKNOWN, minimal.classify("other"));
		try {
			minimal.getEPackages("old");
			fail("the default has no packages to give");
		} catch (ModelEvolutionException expected) {
			// as documented
		}
		try (InputStream in = new ByteArrayInputStream(new byte[] { 1 })) {
			assertEquals("the default URI overload delegates", 1,
					minimal.upgradeModel(in, URI.createURI("a.xmi"), "old", "current", new BasicMonitor()).read());
		} catch (IOException e) {
			throw e;
		}
	}
}
