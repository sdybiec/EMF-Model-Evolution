package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Random;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.BinaryResourceImpl;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.manager.test.GeneratedLibraryFactory;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.upgrade.InstanceComparison;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;

import junit.framework.TestCase;

/**
 * Proves PR-11: a <b>non-XMI</b> instance upgrades through the very same migrator pipeline. A 2.3.0 Library
 * is serialized with EMF's native <b>binary</b> resource ({@link BinaryResourceImpl} — not XML), reloaded,
 * and upgraded to 2.4.0 via the format-agnostic {@link EModelEvolutionModelUpgrader#upgrade(EObject, EModel,
 * EModel, org.eclipse.emf.common.util.Monitor) upgrade(EObject, …)} entry point, then re-serialized as binary.
 * The result is byte-for-byte data-equivalent to upgrading the same object in memory — so serialization format
 * is orthogonal to migration: the copier chain runs on {@link EObject}s, and the caller owns load/save.
 */
public class MultiFormatUpgradeTest extends TestCase {

	private LibraryBatchUpgradeConfigurer configurer;
	private EModelEvolutionModelUpgrader upgrader;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		configurer = new LibraryBatchUpgradeConfigurer();
		UpgradingURIConverter converter = configurer.createConverter(ValidationPolicy.WARN);
		upgrader = (EModelEvolutionModelUpgrader) converter.getModelUpgrader();
	}

	public void testBinaryInstanceUpgradesThroughTheSamePipelineAsXmi() throws Exception {
		EObject source = GeneratedLibraryFactory.generate(new Random(44));

		// Reference: upgrade a copy of the same object in memory (no serialization at all).
		EModel sourceEModel = upgrader.findEModelForInstance(source);
		EModel targetEModel = upgrader.getMostRecentEModel();
		EObject expected = upgrader.upgrade(EcoreUtil.copy(source), sourceEModel, targetEModel, new BasicMonitor());

		// Serialize the SAME source as EMF binary (a non-XMI format) and confirm it really is binary.
		byte[] binary = toBinary(source);
		assertTrue("the serialization is binary, not XML", binary.length > 0 && binary[0] != '<');

		// Reload the binary bytes, upgrade through the pipeline, and re-serialize as binary.
		EObject binaryLoaded = fromBinary(binary, source.eClass().getEPackage().getNsURI(),
				source.eClass().getEPackage());
		EModel binarySourceEModel = upgrader.findEModelForInstance(binaryLoaded);
		EObject binaryUpgraded = upgrader.upgrade(binaryLoaded, binarySourceEModel, targetEModel, new BasicMonitor());
		byte[] upgradedBinary = toBinary(binaryUpgraded);
		EObject roundTripped = fromBinary(upgradedBinary, binaryUpgraded.eClass().getEPackage().getNsURI(),
				binaryUpgraded.eClass().getEPackage());

		// It landed at the target version...
		assertEquals("the binary instance was upgraded to the most-recent version",
				targetEModel.getVersionId().toString(),
				upgrader.findEModelForInstance(roundTripped).getVersionId().toString());
		// ...and is data-equivalent to the in-memory upgrade — format did not perturb the migration.
		String difference = InstanceComparison.firstDataDifference(expected, roundTripped);
		assertNull("binary-path upgrade matches the in-memory upgrade: " + difference, difference);
	}

	/** Serializes an object as an EMF binary resource (native EMF, no XML). */
	private static byte[] toBinary(EObject object) throws Exception {
		Resource resource = new BinaryResourceImpl(URI.createURI("mem:/instance.bin"));
		resource.getContents().add(EcoreUtil.copy(object));
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		resource.save(out, null);
		return out.toByteArray();
	}

	/** Loads an object from EMF binary bytes, with the source package registered so its EClass resolves. */
	private static EObject fromBinary(byte[] bytes, String nsUri, org.eclipse.emf.ecore.EPackage ePackage)
			throws Exception {
		ResourceSet resourceSet = new ResourceSetImpl();
		resourceSet.getPackageRegistry().put(nsUri, ePackage);
		Resource resource = new BinaryResourceImpl(URI.createURI("mem:/instance.bin"));
		resourceSet.getResources().add(resource);
		resource.load(new ByteArrayInputStream(bytes), null);
		return resource.getContents().get(0);
	}
}
