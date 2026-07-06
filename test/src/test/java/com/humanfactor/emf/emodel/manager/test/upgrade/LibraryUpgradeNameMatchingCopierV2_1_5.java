package com.humanfactor.emf.emodel.manager.test.upgrade;

import org.apache.log4j.Logger;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.manager.test.model.library220.Library;

public class LibraryUpgradeNameMatchingCopierV2_1_5 extends BaseLibraryVersionCopier {

	private static final long serialVersionUID = 1L;
	private static Logger logger = Logger.getLogger(LibraryUpgradeNameMatchingCopierV2_1_5.class);

	private static String SOURCE_PERSON_NS_URI = "http://www.humanfactor.com/Person/1.0.5";
	private static String TARGET_PERSON_NS_URI = "http://www.humanfactor.com/Person/1.1.0";

	/*
	 * Upgrades from v2.1.5 to v2.2.0
	 */

	public void finalize(EObject sourceEObject, EObject copiedEObject) {

		logger.debug("sourceEObject is class: " + sourceEObject.eClass().getName());
		logger.debug("copiedEObject is class: " + copiedEObject.eClass().getName());
		Library copiedLibrary = (Library) copiedEObject;
	}

	public LibraryUpgradeNameMatchingCopierV2_1_5(EModel targetEModel) {
		super(targetEModel);
	}

	@Override
	protected EPackage getTargetEPackage(EClass sourceEClass) {
		// The 'Person' model is no longer a sub-package within the main library package, so we need
		// to tell the copier to use the new external 'Person' model
		EPackage targetEPackage;
		if (sourceEClass.getEPackage().getNsURI().equals(SOURCE_PERSON_NS_URI)) {
			VersionedEPackageDescriptor targetEPackageDescriptor = findDescriptor(TARGET_PERSON_NS_URI);
			if (targetEPackageDescriptor != null) {
				targetEPackage = targetEPackageDescriptor.getEPackage();
			} else {
				targetEPackage = null;
				logger.error("Unable to find target EPackage for NS URI = " + TARGET_PERSON_NS_URI);
			}
		} else {
			targetEPackage = super.getTargetEPackage(sourceEClass);
		}
		return targetEPackage;
	}

	VersionedEPackageDescriptor targetEPackageDescriptor;

	private VersionedEPackageDescriptor findDescriptor(String nsURI) {
		if (targetEPackageDescriptor == null) {
			targetEPackageDescriptor = getPackageDescriptor(
					TARGET_PERSON_NS_URI, EPackageDescriptorType.GENERATED);
			if (targetEPackageDescriptor == null) {
				logger.error("Unable to find VersionedEPackageDescriptor for NS URI = "
						+ TARGET_PERSON_NS_URI);
			}
		}
		return targetEPackageDescriptor;
	}

}
