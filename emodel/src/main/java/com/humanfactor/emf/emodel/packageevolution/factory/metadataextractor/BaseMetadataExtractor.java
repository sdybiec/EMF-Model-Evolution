package com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor;

import java.io.IOException;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;

import com.humanfactor.emf.emodel.epackage.util.EPackageUtil;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;

public abstract class BaseMetadataExtractor implements MetadataExtractor {

	public String getNsURI(URI ecoreURI) throws EPackageEvolutionFactoryException {
		String nsURI;
		try {
			EPackage ePackage = EPackageUtil.loadEcoreFile(ecoreURI);
			nsURI = ePackage.getNsURI();
		} catch (IOException e) {
			throw new EPackageEvolutionFactoryException(e);
		}
		return nsURI;
	}

}
