package com.humanfactor.emf.emodel.outofcore.migrator;

import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.outofcore.PartitionScopedVersionCopier;

/**
 * ExtLibrary 2.0.0 to 2.1.0: {@code Book.authorName} is new, a copy of the author's name. A book's author is
 * either a writer of its own branch or one of the system-wide writers held in the root partition, so this step
 * reads the root, the model's hub, from every partition. It is the chain's second L1 step, after an L0 one, so it
 * runs in a pass of its own and reads its neighbours at 2.0.0, from the previous pass's output.
 */
public class ExtLibraryCopierV2_0_0 extends PartitionScopedVersionCopier {

	private static final long serialVersionUID = 1L;

	public ExtLibraryCopierV2_0_0(EModel targetEModel) {
		super(targetEModel);
	}

	@Override
	protected void migrateObject(EObject source, EObject copy) {
		if (!"Book".equals(source.eClass().getName())) {
			return;
		}
		EObject author = neighbour((EObject) source.eGet(source.eClass().getEStructuralFeature("author"), false));
		if (author != null) {
			copy.eSet(copy.eClass().getEStructuralFeature("authorName"),
					author.eGet(author.eClass().getEStructuralFeature("name")));
		}
	}
}
