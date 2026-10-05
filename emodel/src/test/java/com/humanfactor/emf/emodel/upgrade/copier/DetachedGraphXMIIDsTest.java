package com.humanfactor.emf.emodel.upgrade.copier;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EcoreFactory;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import org.junit.jupiter.api.Test;

import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;

/**
 * {@link VersionCopier#copyXMIIDs()} over a graph that is in no resource at all.
 *
 * <p>That is not an exotic case: {@code IMigrator.migrate(EObject, Monitor)} takes an object, not a
 * resource, so a caller migrating in memory — a headless upgrade tool, a test — legitimately hands
 * over a detached graph. XMI IDs cannot be carried across when there is no XMI resource to read them
 * from, and the method's {@code else} branch exists precisely to say so. It has to be able to say it:
 * building that message by dereferencing {@code eResource()} threw a {@link NullPointerException}
 * from the reporting path, failing a migration whose copy had already completed correctly.
 */
class DetachedGraphXMIIDsTest {

	@Test
	void copyingXMIIDsWithNoSourceResourceReportsInsteadOfThrowing() {
		EObject original = EcoreFactory.eINSTANCE.createEClass();
		EObject copy = EcoreFactory.eINSTANCE.createEClass();
		VersionCopier copier = copier();
		copier.put(original, copy);

		assertDoesNotThrow(copier::copyXMIIDs);
	}

	@Test
	void andReportsTheOtherWayRoundToo() {
		// Source in an XMI resource, copy in none -- the branch that names the target side, which has
		// the same null to avoid.
		EClass original = EcoreFactory.eINSTANCE.createEClass();
		ResourceSet resourceSet = new ResourceSetImpl();
		resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap()
				.put(Resource.Factory.Registry.DEFAULT_EXTENSION, new XMIResourceFactoryImpl());
		resourceSet.createResource(URI.createURI("source.xmi")).getContents().add(original);

		VersionCopier copier = copier();
		copier.put(original, EcoreFactory.eINSTANCE.createEClass());

		assertDoesNotThrow(copier::copyXMIIDs);
	}

	/** A copier with no target EModel, because copyXMIIDs reads neither it nor the mapping hooks. */
	private VersionCopier copier() {
		return new NameMatchingVersionCopier(null) {

			private static final long serialVersionUID = 1L;

			@Override
			protected MetadataExtractor getMetadataExtractor() {
				return new URISegmentMetadataExtractor(0, 0, 1, "http");
			}

			@Override
			public void finalize(EObject sourceEObject, EObject copiedEObject) {
				// Nothing to fix up; this test never copies.
			}
		};
	}
}
