package com.humanfactor.emf.emodel.manager.test.upgrade;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;

public class LibraryUpgradeNameMatchingCopierV0_6_0 extends BaseLibraryVersionCopier {

	private static final long serialVersionUID = 1L;
	private static Logger logger = LoggerFactory.getLogger(LibraryUpgradeNameMatchingCopierV0_6_0.class);

	/*
	 * Upgrades from v0.6.0 to v1.0.0
	 */
	public void finalize(EObject sourceEObject, EObject copiedEObject) {
		logger.debug("sourceEObject is class: " + sourceEObject.eClass().getName());
		logger.debug("copiedEObject is class: " + copiedEObject.eClass().getName());
	}

	@Override
	protected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject, EObject targetEObject) {
		// The three version-related attributes have been eliminated in the
		// 1.0.0 release, where the namespace URI holds the version
		if (sourceEObject.eClass().getName().equals("Library")
				&& (sourceEAttribute.getName().equals("version") || sourceEAttribute.getName().equals("release") || sourceEAttribute
						.getName().equals("modification"))) {
			// Do nothing, these attributes have been eliminated
		} else {
			super.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);
		}
	}

	public LibraryUpgradeNameMatchingCopierV0_6_0(EModel targetEModel) {
		super(targetEModel);
		// Dropped on purpose: 1.0.0 holds the version in the namespace URI instead.
		declareHandled("Library", "version");
		declareHandled("Library", "release");
		declareHandled("Library", "modification");
	}


}
