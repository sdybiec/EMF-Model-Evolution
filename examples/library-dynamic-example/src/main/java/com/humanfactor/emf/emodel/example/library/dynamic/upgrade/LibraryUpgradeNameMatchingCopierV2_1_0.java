package com.humanfactor.emf.emodel.example.library.dynamic.upgrade;

import java.util.Collections;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.ReflectiveEMFUtils;
import com.humanfactor.emf.emodel.epackage.util.ReflectiveException;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.util.EMFModelUtil;

/**
 * Upgrades Library instances from v2.1.0 to v2.1.5 — exercises a change to a <b>nested subpackage</b>. The
 * {@code Person} subpackage is versioned from 1.0.0 to 1.0.5, and each patron is assigned a {@code memberId}.
 * The reflective twin of the corpus's type-safe copier: the {@code memberId} assignment uses
 * {@link ReflectiveEMFUtils}, and {@link #getTargetEPackage} routes the nested Person to its 1.0.5 dynamic
 * package (the base copier only resolves top-level dependent packages).
 */
public class LibraryUpgradeNameMatchingCopierV2_1_0 extends BaseLibraryVersionCopier {

	private static final long serialVersionUID = 1L;
	private static Logger logger = LoggerFactory.getLogger(LibraryUpgradeNameMatchingCopierV2_1_0.class);

	private static final String SOURCE_PERSON_NS_URI = "http://www.humanfactor.com/Person/1.0.0";
	private static final String TARGET_PERSON_NS_URI = "http://www.humanfactor.com/Person/1.0.5";

	public void finalize(EObject sourceEObject, EObject copiedEObject) {
		if (!copiedEObject.eClass().getName().equals("Library")) {
			return;
		}
		try {
			int memberId = 0;
			List<EObject> patrons = ReflectiveEMFUtils.eGetAsEObjectList(copiedEObject, "patrons");
			for (EObject person : patrons) {
				ReflectiveEMFUtils.eSet(person, "memberId", memberId++);
			}
		} catch (ReflectiveException e) {
			error(new EPackageEvolutionFactoryException(e, sourceEObject, copiedEObject, targetEModel));
		}
	}

	public LibraryUpgradeNameMatchingCopierV2_1_0(EModel targetEModel) {
		super(targetEModel);
	}

	@Override
	protected EPackage getTargetEPackage(EClass sourceEClass) {
		if (sourceEClass.getEPackage().getNsURI().equals(SOURCE_PERSON_NS_URI)) {
			VersionedEPackageDescriptor descriptor = findDescriptor(TARGET_PERSON_NS_URI);
			if (descriptor != null) {
				EPackage targetRoot = descriptor.getEPackage();
				return EMFModelUtil.findEPackage(Collections.singletonList(targetRoot), TARGET_PERSON_NS_URI);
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
