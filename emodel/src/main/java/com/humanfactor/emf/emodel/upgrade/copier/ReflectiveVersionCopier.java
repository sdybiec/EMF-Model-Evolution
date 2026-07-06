package com.humanfactor.emf.emodel.upgrade.copier;

import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EClassifier;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EStructuralFeature;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.DefaultMetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;

/**
 * Reference {@link VersionCopier} that matches target classes and features to
 * their source counterparts <b>by name</b>. Suitable as-is when a version
 * transition only adds/removes elements; a migration developer subclasses it (or
 * {@link VersionCopier} directly) and overrides the matching / {@link #finalize}
 * hooks only where the two versions differ.
 */
public class ReflectiveVersionCopier extends VersionCopier {

	private static final long serialVersionUID = 1L;

	private final MetadataExtractor metadataExtractor;

	public ReflectiveVersionCopier(EModel targetEModel) {
		this(targetEModel, DefaultMetadataExtractor.INSTANCE);
	}

	public ReflectiveVersionCopier(EModel targetEModel, MetadataExtractor metadataExtractor) {
		super(targetEModel);
		this.metadataExtractor = metadataExtractor;
	}

	@Override
	protected MetadataExtractor getMetadataExtractor() {
		return metadataExtractor;
	}

	@Override
	protected EClass getMatchingTargetEClass(EPackage targetEPackage, EClass sourceEClass) {
		if (targetEPackage == null || sourceEClass == null) {
			return null;
		}
		EClassifier classifier = targetEPackage.getEClassifier(sourceEClass.getName());
		return classifier instanceof EClass ? (EClass) classifier : null;
	}

	@Override
	protected EStructuralFeature getMatchingTargetEStructuralFeature(EPackage targetEPackage,
			EStructuralFeature sourceEStructuralFeature) {
		if (targetEPackage == null || sourceEStructuralFeature == null) {
			return null;
		}
		EObject container = sourceEStructuralFeature.eContainer();
		if (!(container instanceof EClass)) {
			return null;
		}
		EClass targetEClass = getMatchingTargetEClass(targetEPackage, (EClass) container);
		return targetEClass == null ? null : targetEClass.getEStructuralFeature(sourceEStructuralFeature.getName());
	}

	@Override
	public void finalize(EObject sourceEObject, EObject copiedEObject) {
		// No structural fix-ups needed for a pure name-based copy.
	}
}
