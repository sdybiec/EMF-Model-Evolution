package com.humanfactor.emf.emodel.example.library.dynamic.upgrade;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;
import com.humanfactor.emf.emodel.upgrade.copier.NameMatchingVersionCopier;

/**
 * Base of the dynamic Library copier series. Extends the framework's reflective
 * {@link NameMatchingVersionCopier}, which structurally copies an instance from one version's EPackage to
 * the next by matching classes and features by name — so each per-step copier only overrides the hooks for
 * the schema change on its step, and never touches generated Java. Identical in spirit to the corpus's
 * type-safe base, minus the generated-type dependency.
 */
public abstract class BaseLibraryVersionCopier extends NameMatchingVersionCopier {

	private static final long serialVersionUID = 1L;

	private MetadataExtractor extractor;

	public BaseLibraryVersionCopier(EModel targetEModel) {
		super(targetEModel);
	}

	@Override
	protected MetadataExtractor getMetadataExtractor() {
		if (extractor == null) {
			// nsURI shape http://<host>/<segment>/<version>: version is the last segment.
			extractor = new URISegmentMetadataExtractor(0, 0, 1, "http");
		}
		return extractor;
	}
}
