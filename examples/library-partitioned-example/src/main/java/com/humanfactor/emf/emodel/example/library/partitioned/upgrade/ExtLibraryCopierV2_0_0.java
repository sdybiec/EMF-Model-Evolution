package com.humanfactor.emf.emodel.example.library.partitioned.upgrade;

import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;

/**
 * ExtLibrary 2.0.0 → 2.1.0: the metamodels are the same, so the copier copies by name. What changes is where a
 * loan belongs, which its migrator's {@code planMoves} says.
 */
public class ExtLibraryCopierV2_0_0 extends BaseExtLibraryCopier {

	private static final long serialVersionUID = 1L;

	public ExtLibraryCopierV2_0_0(EModel targetEModel) {
		super(targetEModel);
	}

	@Override
	public void finalize(EObject sourceRoot, EObject copiedRoot) {
		// Nothing to add: every value is copied by name.
	}
}
