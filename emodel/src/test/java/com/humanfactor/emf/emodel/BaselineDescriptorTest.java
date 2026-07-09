package com.humanfactor.emf.emodel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Locks the affordance a brown-field baseline relies on (Strategy A): a
 * {@link VersionedEPackageDescriptor}'s {@code nsURI} is independent of its {@code versionId}, so a
 * version can be declared while the package keeps its original, possibly version-free, nsURI.
 */
class BaselineDescriptorTest {

	@Test
	void nsUriIsDecoupledFromVersionId() throws Exception {
		GeneratedEPackageDescriptor descriptor = EModelFactory.eINSTANCE.createGeneratedEPackageDescriptor();
		descriptor.setVersionId(new VersionIdentifier("1.0.0"));
		descriptor.setNsURI("http://acme.com/foo"); // version-free nsURI, unrelated to the version

		assertEquals(new VersionIdentifier("1.0.0"), descriptor.getVersionId());
		assertEquals("http://acme.com/foo", descriptor.getNsURI(),
				"the nsURI need not embed the version it declares");
	}
}
