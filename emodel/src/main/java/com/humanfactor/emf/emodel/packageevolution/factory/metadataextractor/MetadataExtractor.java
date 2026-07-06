package com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor;

import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

public interface MetadataExtractor {

	public VersionIdentifier extractVersion(URI uri) throws EPackageEvolutionFactoryException;
	public String extractPackageId(URI uri) throws EPackageEvolutionFactoryException;
	public String extractNsURISchemeAndHostName(URI uri) throws EPackageEvolutionFactoryException;
	public String getNsURI(URI uri) throws EPackageEvolutionFactoryException;
}
