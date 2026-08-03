package com.humanfactor.emf.emodel.example.library.dynamic.upgrade;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;

/**
 * Upgrades Library instances from v2.2.0 to v2.3.0. This step is a pure name-matching structural copy — no
 * schema change needs a hook — so the reflective base does all the work.
 */
public class LibraryUpgradeNameMatchingCopierV2_2_0 extends BaseLibraryVersionCopier {

	private static final long serialVersionUID = 1L;
	private static Logger logger = LoggerFactory.getLogger(LibraryUpgradeNameMatchingCopierV2_2_0.class);

	public void finalize(EObject sourceEObject, EObject copiedEObject) {
		logger.debug("sourceEObject is class: " + sourceEObject.eClass().getName() + " with nsURI '"
				+ sourceEObject.eClass().getEPackage().getNsURI() + "'");
		logger.debug("copiedEObject is class: " + copiedEObject.eClass().getName() + " with nsURI '"
				+ copiedEObject.eClass().getEPackage().getNsURI() + "'");
	}

	public LibraryUpgradeNameMatchingCopierV2_2_0(EModel targetEModel) {
		super(targetEModel);
	}
}
