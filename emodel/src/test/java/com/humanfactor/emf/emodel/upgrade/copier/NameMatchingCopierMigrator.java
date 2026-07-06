package com.humanfactor.emf.emodel.upgrade.copier;

import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;

/**
 * Test-only concrete {@link CopierMigrator} that upgrades name-compatible
 * versions with a bare {@link NameMatchingVersionCopier} (no per-attribute
 * overrides, no-op finalize). Stands in for a hand-written migrator so the
 * engine/pipeline tests can exercise a real copier without the full Library
 * harness. Package-id/version are read from {@code scheme://host/packageId/version}
 * nsURIs via {@link URISegmentMetadataExtractor}.
 */
public class NameMatchingCopierMigrator extends CopierMigrator {

	public NameMatchingCopierMigrator(String sourceEModelPackageURI, String targetEModelPackageURI) {
		super(sourceEModelPackageURI, targetEModelPackageURI);
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new NameMatchingVersionCopier(targetEModel) {

			private static final long serialVersionUID = 1L;

			@Override
			protected MetadataExtractor getMetadataExtractor() {
				return new URISegmentMetadataExtractor(0, 0, 1, "http");
			}

			@Override
			public void finalize(EObject sourceEObject, EObject copiedEObject) {
				// Pure name-based copy; no structural fix-ups required.
			}
		};
	}
}
