package com.humanfactor.emf.emodel.example.library.dynamic.upgrade;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.epackage.util.ReflectiveEMFUtils;
import com.humanfactor.emf.emodel.epackage.util.ReflectiveException;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Upgrades Library instances from v0.5.0 to v0.6.0: the single {@code version} string attribute is replaced
 * by three integer attributes ({@code version}/{@code release}/{@code modification}) carrying the target
 * version number. Fully reflective — the values are read/written with {@link ReflectiveEMFUtils}.
 */
public class LibraryUpgradeNameMatchingCopierV0_5_0 extends BaseLibraryVersionCopier {

	private static final long serialVersionUID = 1L;
	private static Logger logger = LoggerFactory.getLogger(LibraryUpgradeNameMatchingCopierV0_5_0.class);

	public void finalize(EObject sourceEObject, EObject copiedEObject) {
		logger.debug("sourceEObject is class: " + sourceEObject.eClass().getName());
		logger.debug("copiedEObject is class: " + copiedEObject.eClass().getName());
	}

	@Override
	protected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject, EObject targetEObject) {
		if (sourceEObject.eClass().getName().equals("Library") && sourceEAttribute.getName().equals("version")) {
			try {
				VersionIdentifier targetVersionId = targetEModel.getDependentEPackages().get(0).getVersionId();
				ReflectiveEMFUtils.eSet(targetEObject, "version", targetVersionId.getVersionNumber());
				ReflectiveEMFUtils.eSet(targetEObject, "release", targetVersionId.getReleaseNumber());
				ReflectiveEMFUtils.eSet(targetEObject, "modification", targetVersionId.getModificationNumber());
			} catch (ReflectiveException e) {
				error(new EPackageEvolutionFactoryException(e, sourceEObject, targetEObject, targetEModel));
				e.printStackTrace();
			}
		} else {
			super.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);
		}
	}

	public LibraryUpgradeNameMatchingCopierV0_5_0(EModel targetEModel) {
		super(targetEModel);
	}
}
