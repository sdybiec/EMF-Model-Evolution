package com.humanfactor.emf.emodel.example.library.dynamic.upgrade;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;

/**
 * Upgrades Library instances from v2.1.5 to v2.2.0 — the {@code Person} model moves <b>out of</b> the Library
 * package to become an external {@code Person/1.1.0} model. The reflective twin of the corpus's type-safe
 * copier: {@link #getTargetEPackage} routes the (formerly nested) Person 1.0.5 to the external 1.1.0 dynamic
 * package.
 */
public class LibraryUpgradeNameMatchingCopierV2_1_5 extends BaseLibraryVersionCopier {

	private static final long serialVersionUID = 1L;
	private static Logger logger = LoggerFactory.getLogger(LibraryUpgradeNameMatchingCopierV2_1_5.class);

	private static final String SOURCE_PERSON_NS_URI = "http://www.humanfactor.com/Person/1.0.5";
	private static final String TARGET_PERSON_NS_URI = "http://www.humanfactor.com/Person/1.1.0";

	public void finalize(EObject sourceEObject, EObject copiedEObject) {
		logger.debug("sourceEObject is class: " + sourceEObject.eClass().getName());
		logger.debug("copiedEObject is class: " + copiedEObject.eClass().getName());
	}

	public LibraryUpgradeNameMatchingCopierV2_1_5(EModel targetEModel) {
		super(targetEModel);
	}

	@Override
	protected EPackage getTargetEPackage(EClass sourceEClass) {
		if (sourceEClass.getEPackage().getNsURI().equals(SOURCE_PERSON_NS_URI)) {
			VersionedEPackageDescriptor descriptor = findDescriptor(TARGET_PERSON_NS_URI);
			if (descriptor != null) {
				return descriptor.getEPackage();
			}
			logger.error("Unable to find target EPackage for NS URI = " + TARGET_PERSON_NS_URI);
			return null;
		}
		return super.getTargetEPackage(sourceEClass);
	}

	private VersionedEPackageDescriptor targetEPackageDescriptor;

	private VersionedEPackageDescriptor findDescriptor(String nsURI) {
		if (targetEPackageDescriptor == null) {
			targetEPackageDescriptor = getPackageDescriptor(nsURI, EPackageDescriptorType.DYNAMIC);
			if (targetEPackageDescriptor == null) {
				logger.error("Unable to find VersionedEPackageDescriptor for NS URI = " + nsURI);
			}
		}
		return targetEPackageDescriptor;
	}
}
