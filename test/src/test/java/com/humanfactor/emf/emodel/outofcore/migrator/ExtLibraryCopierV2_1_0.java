package com.humanfactor.emf.emodel.outofcore.migrator;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.outofcore.ExtLibraryVersionCopier;

/** ExtLibrary 2.1.0 to 2.2.0: no type changes, so every object is copied as it is, where it is. */
public class ExtLibraryCopierV2_1_0 extends ExtLibraryVersionCopier {

	private static final long serialVersionUID = 1L;

	public ExtLibraryCopierV2_1_0(EModel targetEModel) {
		super(targetEModel);
	}
}
