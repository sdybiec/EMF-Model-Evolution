package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.util.Collections;
import java.util.List;

import org.apache.log4j.Logger;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.manager.test.model.library215.Library;
import com.humanfactor.emf.emodel.manager.test.model.library215.person105.Person;
import com.humanfactor.emf.emodel.util.EMFModelUtil;

public class LibraryUpgradeNameMatchingCopierV2_1_0 extends BaseLibraryVersionCopier {

	private static final long serialVersionUID = 1L;
	private static Logger logger = Logger.getLogger(LibraryUpgradeNameMatchingCopierV2_1_0.class);
	
	private static String SOURCE_PERSON_NS_URI = "http://www.humanfactor.com/Person/1.0.0";
	private static String TARGET_PERSON_NS_URI = "http://www.humanfactor.com/Person/1.0.5";

	/*
	 * Upgrades from v2.1.0 to v2.1.5
	 * Test to make sure changes to subpackages migrate.
	 */

	public void finalize(EObject sourceEObject, EObject copiedEObject) {

		logger.debug("sourceEObject is class: " + sourceEObject.eClass().getName());
		logger.debug("copiedEObject is class: " + copiedEObject.eClass().getName());
		Library copiedLibrary = (Library) copiedEObject;
		
		// Assign member IDs
		int memberId = 0;
		List<Person> patrons = copiedLibrary.getPatrons();
		for (Person person : patrons) {
			person.setMemberId(memberId++);
		}
	}

	public LibraryUpgradeNameMatchingCopierV2_1_0(EModel targetEModel) {
		super(targetEModel);
	}
	
	@Override
	protected EPackage getTargetEPackage(EClass sourceEClass) {
		// The 'Person' model is a sub-package within the main library package, so we need
		// to tell the copier how to find the target (the base copier only resolves
		// top-level dependent packages, so a nested subpackage needs this override).
		EPackage targetEPackage;
		if (sourceEClass.getEPackage().getNsURI().equals(SOURCE_PERSON_NS_URI)) {
			VersionedEPackageDescriptor targetEPackageDescriptor = findDescriptor(TARGET_PERSON_NS_URI);
			if (targetEPackageDescriptor != null) {
				EPackage targetRootEPackage = targetEPackageDescriptor.getEPackage();
				targetEPackage = EMFModelUtil.findEPackage(Collections.singletonList(targetRootEPackage), TARGET_PERSON_NS_URI);
			} else {
				targetEPackage = null;
				logger.error("Unable to find target EPackage for NS URI = " + TARGET_PERSON_NS_URI);
			}
		} else {
			targetEPackage = super.getTargetEPackage(sourceEClass);
		}
		return targetEPackage;
	}
	
	private EPackage findEPackage() {
		EPackage targetEPackage;
		VersionedEPackageDescriptor targetEPackageDescriptor = findDescriptor(TARGET_PERSON_NS_URI);
		if (targetEPackageDescriptor != null) {
			EPackage targetRootEPackage = targetEPackageDescriptor.getEPackage();
			targetEPackage = EMFModelUtil.findEPackage(Collections.singletonList(targetRootEPackage), TARGET_PERSON_NS_URI);
		} else {
			targetEPackage = null;
			logger.error("Unable to find target EPackage for NS URI = " + TARGET_PERSON_NS_URI);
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
