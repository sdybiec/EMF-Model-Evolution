package com.humanfactor.emf.emodel.example.library.partitioned.upgrade;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;
import com.humanfactor.emf.emodel.upgrade.copier.NameMatchingVersionCopier;

/** The ExtLibrary steps' copier base: name matching, and the package ID read from the nsURI. */
public abstract class BaseExtLibraryCopier extends NameMatchingVersionCopier {

	private static final long serialVersionUID = 1L;

	private transient MetadataExtractor extractor;

	protected BaseExtLibraryCopier(EModel targetEModel) {
		super(targetEModel);
	}

	@Override
	protected MetadataExtractor getMetadataExtractor() {
		if (extractor == null) {
			// nsURI shape http://<host>/<packageId>/<version>.
			extractor = new URISegmentMetadataExtractor(0, 0, 1, "http");
		}
		return extractor;
	}
}
