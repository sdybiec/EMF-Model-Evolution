package com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor;

import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

public class UpgradableContentType {

	String scheme;
	String authority;
	String packageId;
	VersionIdentifier version;

	public UpgradableContentType(String scheme, String authority, String packageId, VersionIdentifier version) {
		super();
		this.scheme = scheme;
		this.authority = authority;
		this.packageId = packageId;
		this.version = version;
	}

	public UpgradableContentType(String contentTypeString) throws EPackageEvolutionFactoryException {
		URI nsURI = URI.createURI(contentTypeString);
		this.scheme = nsURI.scheme();
		this.authority = nsURI.host();
		this.packageId = nsURI.segment(0);
		String versionId = nsURI.segment(1);
		try {
			this.version = new VersionIdentifier(versionId);
		} catch (VersionException e) {
			throw new EPackageEvolutionFactoryException(e);
		}
	}

	public URI toURI() {
		String device = null;
		String query = null;
		String fragment = null;
		String[] segments = new String[] { packageId, version.toString() };
		return URI.createHierarchicalURI(scheme, authority, device, segments, query, fragment);
	}

}
