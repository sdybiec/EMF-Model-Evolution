package com.humanfactor.emf.emodel.upgrade.copier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EClassifier;
import org.eclipse.emf.ecore.EFactory;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.util.FeatureMap;
import org.eclipse.emf.ecore.util.FeatureMapUtil;
import org.eclipse.emf.ecore.xmi.XMIResource;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelPlugin;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.ReflectiveException;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.Problem;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.util.EMFModelUtil;

/**
 * The structural engine of one migration step: an {@link EcoreUtil.Copier} that copies a source
 * instance into the <b>target version's</b> EPackages. Where the stock EMF copier maps each source
 * {@code EClass}/{@code EStructuralFeature} to itself, this resolves the <em>corresponding</em> type
 * and feature in the target model — {@link #getMatchingTargetEClass} and
 * {@link #getMatchingTargetEStructuralFeature} are the abstract hooks a subclass implements to define
 * that correspondence (e.g. {@code NameMatchingVersionCopier} matches by name, with rename
 * overrides). It locates the target EPackage for a source class through the {@code targetEModel}'s
 * package descriptors, skips container back-references, preserves XMI IDs
 * ({@link #copyXMIIDs}), and collects {@link #getErrors errors}/{@link #getWarnings warnings} as
 * {@code Problem}s. A subclass also implements {@link #finalize} for post-copy fix-ups that a
 * structural copy can't express. Instances are single-use and step-specific — one per
 * {@link CopierMigrator} invocation, constructed with the target {@link EModel}.
 */
public abstract class VersionCopier extends EcoreUtil.Copier {

	private static final long serialVersionUID = 1L;

	private static Logger logger = LoggerFactory.getLogger(VersionCopier.class);

	protected EModel targetEModel;
	protected List<EStructuralFeature> loggedFeatureProblems = new ArrayList<EStructuralFeature>();

	protected List<Problem> errors;
	protected List<Problem> warnings;

	public VersionCopier(EModel targetEModel) {
		this.targetEModel = targetEModel;
	}

	@Override
	protected EClass getTarget(EClass sourceEClass) {
		EPackage targetEPackage = getTargetEPackage(sourceEClass);
		return getMatchingTargetEClass(targetEPackage, sourceEClass);
	}

	@Override
	protected EStructuralFeature getTarget(EStructuralFeature sourceEStructuralFeature) {
		EClass sourceEClass = getContainingEClass(sourceEStructuralFeature);
		EPackage targetEPackage = getTargetEPackage(sourceEClass);
		return getMatchingTargetEStructuralFeature(targetEPackage, sourceEStructuralFeature);
	}

	protected EClass getContainingEClass(EStructuralFeature feature) {
		EClass sourceEClass;
		EObject featureContainer = feature.eContainer();
		if (featureContainer != null) {
			if (featureContainer instanceof EClass) {
				sourceEClass = (EClass) featureContainer;
			} else {
				logger.error(
						"Container for eStructuralFeature '" + feature.getName() + "' not an instance of an eClass");
				error(new UpgradeProblem(
						"Container for eStructuralFeature '" + feature.getName() + "' not an instance of an eClass",
						targetEModel));
				sourceEClass = null;
			}
		} else {
			logger.error("Container for eStructuralFeature '" + feature.getName() + "' is null");
			error(new UpgradeProblem("Container for eStructuralFeature '" + feature.getName() + "' is null",
					targetEModel));
			sourceEClass = null;
		}
		return sourceEClass;
	}

	protected VersionedEPackageDescriptor getPackageDescriptor(String nsURI, EPackageDescriptorType descriptorType) {
		VersionedEPackageDescriptor packageDescriptor = null;
		EModelEvolution eModelEvolution = (EModelEvolution) targetEModel.eContainer();
		List<EPackageEvolution> ePackageEvolutions = eModelEvolution.getPackageEvolutions();
		for (EPackageEvolution packageEvolution : ePackageEvolutions) {
			for (VersionedEPackageDescriptor versionedEPackageDescriptor : (descriptorType == EPackageDescriptorType.DYNAMIC
					? packageEvolution.getDynamicEPackageDescriptors()
					: packageEvolution.getGeneratedEPackageDescriptors())) {
				EPackage ePackage = versionedEPackageDescriptor.getEPackage();
				EPackage matchingEPackage = EMFModelUtil.findEPackage(Collections.singletonList(ePackage), nsURI);
				if (matchingEPackage != null) {
					packageDescriptor = versionedEPackageDescriptor;
					break;
				}

				// String descriptorNsURI =
				// versionedEPackageDescriptor.getNsURI();
				// if (nsURI.equals(descriptorNsURI)) {
				// packageDescriptor = versionedEPackageDescriptor;
				// break;
				// }
			}
		}
		return packageDescriptor;
	}

	/*
	 * Find the package in the target EModel that matches the EClass's package ID
	 */
	protected EPackage getTargetEPackage(EClass sourceEClass) {
		EPackage targetEPackage;
		EPackage targetRootEPackage = null;
		EPackage sourceEPackage = sourceEClass.getEPackage();
		String nsURI = sourceEPackage.getNsURI();

		EModel sourceEModel = null;
		String sourceEPackageEvolutionPackageId = null;
		for (EPackageDescriptorType descriptorType : EPackageDescriptorType.VALUES) {
			VersionedEPackageDescriptor sourceEPackageDescriptor = getPackageDescriptor(nsURI, descriptorType);
			if (sourceEPackageDescriptor != null) {

				/*
				 * A package descriptor may be used in one or more EModels. Make sure it's used
				 * in at least on EModel TODO No longer need sourceModel, so remove this
				 */
				List<EModel> sourceEModels = sourceEPackageDescriptor.getEModel();
				for (EModel oneSourceEModel : sourceEModels) {
					if (oneSourceEModel != null) {
						sourceEModel = oneSourceEModel;
						break;
					}
				}

				// sourceEModel = sourceEPackageDescriptor.getEModel();
				if (sourceEModel != null) {
					EPackageEvolution sourceEPackageEvolution = (EPackageEvolution) sourceEPackageDescriptor.eContainer();
					sourceEPackageEvolutionPackageId = (sourceEPackageEvolution != null
							? sourceEPackageEvolution.getPackageId()
							: null);
					break;
				}
			}
		}

		if (sourceEModel == null) {
			logger.error("Couldn't find source EModel that contains package descriptor with nsURI '" + nsURI + "'");
			error(new UpgradeProblem(
					"Couldn't find source EModel that contains package descriptor with nsURI '" + nsURI + "'"));
		} else if (sourceEPackageEvolutionPackageId == null) {
			logger.error("Couldn't determine source package ID for package descriptor with nsURI '" + nsURI + "'");
			error(new UpgradeProblem(
					"Couldn't determine source package ID for package descriptor with nsURI '" + nsURI + "'"));
		} else {

			// Find the targetEPackage in the targetEModel
			// EModel targetEModel = sourceEModel.getMigrator().getNextEModel();

			List<VersionedEPackageDescriptor> dependentEPackagesDescriptors = targetEModel.getDependentEPackages();
			for (VersionedEPackageDescriptor dependentEPackageDescriptor : dependentEPackagesDescriptors) {
				String targetEPackageEvolutionPackageId = ((EPackageEvolution) dependentEPackageDescriptor.eContainer()).getPackageId();
				if (sourceEPackageEvolutionPackageId.equals(targetEPackageEvolutionPackageId)) {
					targetRootEPackage = dependentEPackageDescriptor.getEPackage();
					break;
				}
			}
		}

		if (targetRootEPackage == null) {
			error(new UpgradeProblem("Can't find target EPackage for source EClass '" + sourceEClass.getName() + "'",
					targetEModel));
			logger.error("Can't find target EPackage for source EClass '" + sourceEClass.getName() + "'");
		}

		/*
		 * We've found the corresponding package evolution. In many cases this root
		 * package is what we are looking for, but it's possible that the target
		 * EPackage with the same package ID is in a sub-package so search there, too.
		 */
		String sourceEPackageId;

		try {
			sourceEPackageId = getMetadataExtractor().extractPackageId(URI.createURI(nsURI));
			targetEPackage = EMFModelUtil.findEPackage(Collections.singletonList(targetRootEPackage), sourceEPackageId,
					getMetadataExtractor());
			if (targetEPackage == null) {
				logger.error("Unable to find an EPackage with package ID = " + sourceEPackageId
						+ " in root EPackage with NS URI = " + targetRootEPackage.getNsURI());
			}
		} catch (EPackageEvolutionFactoryException e) {
			logger.error("Error extracting package ID from nsURI " + nsURI, e);
			targetEPackage = null;
		}

		return targetEPackage;
	}

	protected abstract MetadataExtractor getMetadataExtractor();

	protected abstract EStructuralFeature getMatchingTargetEStructuralFeature(EPackage targetEPackage,
			EStructuralFeature sourceEStructuralFeature);

	protected abstract EClass getMatchingTargetEClass(EPackage targetEPackage, EClass sourceEClass);

	@Override
	protected void copyReference(EReference eReference, EObject eObject, EObject copyEObject) {
		/*
		 * Don't copy uplinks to our parent
		 */
		if (eReference != null && !eReference.isContainer()) {
			super.copyReference(eReference, eObject, copyEObject);
		}
	}

	/**
	 * Ensures the original and copied objects all share the same XMI ID.
	 */
	public void copyXMIIDs() {
		for (Map.Entry<EObject, EObject> entry : entrySet()) {
			final EObject original = entry.getKey();
			final EObject copy = entry.getValue();
			if (original.eResource() instanceof XMIResource && copy.eResource() instanceof XMIResource) {
				final XMIResource originResource = (XMIResource) original.eResource();
				final XMIResource copyResource = (XMIResource) copy.eResource();
				if (originResource.getID(original) != null)
					copyResource.setID(copy, originResource.getID(original));
			} else {
				/*
				 * Say which side and why, without assuming either side is in a resource at all. A
				 * migration driven purely in memory is the SPI's own shape -- migrate(EObject, Monitor)
				 * takes a graph, not a resource -- so a null eResource() here is the ordinary case for
				 * an in-memory upgrade, not a fault. Dereferencing it to build the message turned "the
				 * XMI IDs were not carried over" into a NullPointerException thrown from the reporting
				 * path, after a copy that had already succeeded.
				 */
				final boolean sourceIsXMI = original.eResource() instanceof XMIResource;
				final String version = sourceIsXMI ? "target" : "source";
				final Resource resource = sourceIsXMI ? copy.eResource() : original.eResource();
				logger.warn("Unable to copy XMI IDs to the migrated copy, because the " + version
						+ (resource == null ? " object is not in a resource."
								: " resource " + resource.getURI() + " is not an instance of XMIResource."));
				break;
			}
		}
	}

	public abstract void finalize(EObject sourceEObject, EObject copiedEObject);

	/**
	 * Hooks up cross references; it delegates to {@link #copyReference
	 * copyReference}.
	 */
	@Override
	public void copyReferences() {
		for (Map.Entry<EObject, EObject> entry : entrySet()) {
			EObject eObject = entry.getKey();
			EObject copyEObject = entry.getValue();
			EClass eClass = eObject.eClass();
			for (int j = 0, size = eClass.getFeatureCount(); j < size; ++j) {
				EStructuralFeature eStructuralFeature = eClass.getEStructuralFeature(j);
				if (eStructuralFeature.isChangeable() && !eStructuralFeature.isDerived()) {
					if (eStructuralFeature instanceof EReference) {
						EReference eReference = (EReference) eStructuralFeature;
						if (!eReference.isContainment() && !eReference.isContainer()) {
							copyReference(eReference, eObject, copyEObject);
						}
					} else if (FeatureMapUtil.isFeatureMap(eStructuralFeature)) {
						copyFeatureMap(eObject, eStructuralFeature);
					}
				}
			}
		}
	}

	/**
	 * Copies the feature as a FeatureMap.
	 *
	 * @param eObject            The EObject from which the feature is copied
	 * @param eStructuralFeature The feature which needs to be copied.
	 */
	private void copyFeatureMap(EObject eObject, EStructuralFeature eStructuralFeature) {
		FeatureMap featureMap = (FeatureMap) eObject.eGet(eStructuralFeature);
		FeatureMap copyFeatureMap = (FeatureMap) get(eObject).eGet(getTarget(eStructuralFeature));
		int copyFeatureMapSize = copyFeatureMap.size();
		for (int k = 0, featureMapSize = featureMap.size(); k < featureMapSize; ++k) {
			EStructuralFeature feature = featureMap.getEStructuralFeature(k);
			EStructuralFeature copyFeature = getTarget(feature);
			if (feature instanceof EReference) {
				Object referencedEObject = featureMap.getValue(k);
				Object copyReferencedEObject = get(referencedEObject);
				if (copyReferencedEObject == null && referencedEObject != null) {
					EReference reference = (EReference) feature;
					if (!useOriginalReferences || reference.isContainment() || reference.getEOpposite() != null) {
						continue;
					}
					copyReferencedEObject = referencedEObject;
				}
				// If we can't add it, it must already be in the list so find it
				// and move it to the end.
				//
				if (!copyFeatureMap.add(copyFeature, copyReferencedEObject)) {
					for (int l = 0; l < copyFeatureMapSize; ++l) {
						if (copyFeatureMap.getEStructuralFeature(l) == copyFeature
								&& copyFeatureMap.getValue(l) == copyReferencedEObject) {
							copyFeatureMap.move(copyFeatureMap.size() - 1, l);
							--copyFeatureMapSize;
							break;
						}
					}
				}
			} else {
				copyFeatureMap.add(copyFeatureMap.get(k));
			}
		}

	}

	/**
	 * Returns a package ID for a classifier. There is a factory by package.
	 * <p>
	 * Sample : "java.resources" is the ID of the package
	 * java.resources.ResourcesPackage
	 *
	 * @param eClassifier is the classifier
	 * @return the package ID
	 */
	protected String getEClassifierPackageId(EClassifier eClassifier) {
		if (eClassifier != null) {
			String path = eClassifier.getInstanceClassName();
			if (path != null) {
				int i = path.lastIndexOf(".");
				if (i > -1) {
					return path.substring(0, i);
				}
			} else {
				if (eClassifier.getEPackage() != null) {
					String name = eClassifier.getEPackage().getName();
					EPackage container = (EPackage) eClassifier.getEPackage().eContainer();
					while (container != null) {
						name = container.getName() + "." + name;
						container = (EPackage) container.eContainer();
					}
					return name;
				}
			}
		}
		return "";
	}

	public List<Problem> getErrors() {
		if (errors == null) {
			errors = new ArrayList<Problem>();
		}
		return errors;
	}

	public List<Problem> getWarnings() {
		if (warnings == null) {
			warnings = new ArrayList<Problem>();
		}
		return warnings;
	}

	public void error(Problem e) {
		getErrors().add(e);
	}

	public void warning(Problem e) {
		getWarnings().add(e);
	}

	public void fatalError(Problem e) {
		getErrors().add(e);
	}

	public EObject createEObject(String eClassName, EPackage ePackage) throws ReflectiveException {
		EObject eObject;
		EFactory targetFactory = ePackage.getEFactoryInstance();
		EClassifier eClassifier = ePackage.getEClassifier(eClassName);
		if (eClassifier != null) {
			if (eClassifier instanceof EClass) {
				EClass eClass = (EClass) eClassifier;
				eObject = targetFactory.create(eClass);
			} else {
				throw new ReflectiveException(
						EModelPlugin.INSTANCE.getString("EFactory.EClassifierNotEClass", new Object[] { eClassName }));
			}
		} else {
			throw new ReflectiveException(
					EModelPlugin.INSTANCE.getString("EFactory.EClassNotFound", new Object[] { eClassName }));
		}
		return eObject;
	}

}
