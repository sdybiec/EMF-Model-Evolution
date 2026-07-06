package com.humanfactor.emf.emodel.packageevolution.factory.directory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

import org.apache.log4j.Logger;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.packageevolution.factory.BatchEPackageEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

public abstract class AbstractGeneratedManualEPackageEvolutionBuilder extends BatchEPackageEvolutionBuilder {

	private static Logger logger = Logger.getLogger(AbstractGeneratedManualEPackageEvolutionBuilder.class);

	protected List<VersionIdentifier> versionIds;

	public AbstractGeneratedManualEPackageEvolutionBuilder(List<VersionIdentifier> versionIds) {
		super();
		this.versionIds = versionIds;
	}

	@Override
	public List<GeneratedEPackageDescriptor> buildGeneratedEPackageDescriptors()
			throws EPackageEvolutionFactoryException {
		List<GeneratedEPackageDescriptor> descriptors = new ArrayList<GeneratedEPackageDescriptor>();

		for (Iterator<VersionIdentifier> iterator = versionIds.iterator(); iterator.hasNext();) {
			VersionIdentifier versionId = iterator.next();
			GeneratedEPackageDescriptor descriptor = createGeneratedEPackageDescriptor(versionId);
			descriptors.add(descriptor);
			logger.debug("Registered version " + versionId + " with generated base EPackageImpl '"
					+ descriptor.getPackageImplClassName() + "'");
		}

		return descriptors;
	}

	@Override
	public List<DynamicEPackageDescriptor> buildDynamicEPackageDescriptors() throws EPackageEvolutionFactoryException {
		return Collections.emptyList();
	}

	public GeneratedEPackageDescriptor createGeneratedEPackageDescriptor(VersionIdentifier versionId)
			throws EPackageEvolutionFactoryException {
		GeneratedEPackageDescriptor descriptor = EModelFactory.eINSTANCE.createGeneratedEPackageDescriptor();
		descriptor.setVersionId(versionId);
		descriptor.setPackageImplClassName(getPackageImplClassName(versionId));
		descriptor.setResourceFactoryImplClassName(getResourceFactoryImplClassName(versionId));
		descriptor.setNsURI(formatNsURI(versionId).toString());

		URI nsURI = formatNsURI(versionId);
		EPackage ePackage = EPackage.Registry.INSTANCE.getEPackage(nsURI.toString());
		if (ePackage != null) {
			// descriptor.setEPackage(ePackage);
			if (ePackage.getClass().getName().equals(descriptor.getPackageImplClassName())) {

			}
		}
		return descriptor;
	}

	public abstract String getGenModelPackagePrefix(VersionIdentifier versionId);

	public abstract String getGenModelBasePackage(VersionIdentifier versionId);

	public abstract String getNamespaceSchemeAndHostName(VersionIdentifier versionId);

	protected URI formatNsURI(VersionIdentifier versionId) throws EPackageEvolutionFactoryException {
		URI formattedURI;
		try {
			formattedURI = nsURIformatter.formatURI(getNamespaceSchemeAndHostName(versionId), versionId,
					getPackageId());
		} catch (VersionedEPackageException e) {
			throw new EPackageEvolutionFactoryException(e);
		}
		return formattedURI;
	}

	public String getPackageImplClassName(VersionIdentifier versionId) {
		return getGenModelBasePackage(versionId) + ".impl." + getGenModelPackagePrefix(versionId) + "PackageImpl";
	}

	public String getResourceFactoryImplClassName(VersionIdentifier versionId) {
		return getGenModelBasePackage(versionId) + ".util." + getGenModelPackagePrefix(versionId)
				+ "ResourceFactoryImpl";
	}

	protected boolean isMostRecentVersion(VersionIdentifier versionId) throws EPackageEvolutionFactoryException {
		boolean isMostRecentVersion = false;
		VersionIdentifier mostRecentVersionId = getMostRecentVersion();
		if (mostRecentVersionId != null) {
			isMostRecentVersion = mostRecentVersionId.equals(versionId);
		} else {
			throw new EPackageEvolutionFactoryException("Unable to find most recent version.");
		}
		return isMostRecentVersion;
	}

	protected VersionIdentifier getMostRecentVersion() throws EPackageEvolutionFactoryException {
		VersionIdentifier mostRecentVersionId;
		if (versionIds.size() > 0) {
			mostRecentVersionId = versionIds.get(0);
			for (VersionIdentifier versionId : versionIds) {
				if (versionId.isGreaterThan(mostRecentVersionId)) {
					mostRecentVersionId = versionId;
				}
			}
		} else {
			throw new EPackageEvolutionFactoryException("No versions specified");
		}
		return mostRecentVersionId;
	}

}
