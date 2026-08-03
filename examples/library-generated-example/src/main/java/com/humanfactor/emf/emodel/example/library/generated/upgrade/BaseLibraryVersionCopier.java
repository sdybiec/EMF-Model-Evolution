package com.humanfactor.emf.emodel.example.library.generated.upgrade;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;
import com.humanfactor.emf.emodel.upgrade.copier.NameMatchingVersionCopier;

public abstract class BaseLibraryVersionCopier extends NameMatchingVersionCopier {

	private static final long serialVersionUID = 1L;
	
	MetadataExtractor extractor;

	public BaseLibraryVersionCopier(EModel targetEModel) {
		super(targetEModel);
	}

	@Override
	protected MetadataExtractor getMetadataExtractor() {
		if (extractor == null) {
			extractor = new URISegmentMetadataExtractor(0, 0, 1, "http");
		}
		return extractor;
	}


}
