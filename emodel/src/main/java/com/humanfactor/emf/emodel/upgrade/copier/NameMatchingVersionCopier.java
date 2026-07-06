package com.humanfactor.emf.emodel.upgrade.copier;

import java.util.ArrayList;
import java.util.List;

import org.apache.log4j.Logger;
import org.eclipse.emf.common.util.Enumerator;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EClassifier;
import org.eclipse.emf.ecore.EDataType;
import org.eclipse.emf.ecore.EEnum;
import org.eclipse.emf.ecore.EFactory;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EStructuralFeature;

import com.humanfactor.emf.emodel.EModel;

/**
 * Copies from one Ecore model to different, but very similar, Ecore model, each
 * with its own package. The default behavior maps the classes and features
 * between the two models by name, assuming they are the same.
 *
 * Override copyAttribute, copyReference, copyContainment,
 * mapToDifferentFeature, and mapToDifferentEClass to provide the version
 * upgrade logic for attributes, classes or references that have changed from
 * one version to the next.
 */
public abstract class NameMatchingVersionCopier extends VersionCopier {

	private static final long serialVersionUID = 1L;

	private static Logger logger = Logger.getLogger(NameMatchingVersionCopier.class);

	// public NameMatchingVersionCopier(IEPackageFactory targetEPackageFactory)
	// {
	// super(targetEPackageFactory);
	// }

	public NameMatchingVersionCopier(EModel targetEModel) {
		super(targetEModel);
	}

	@Override
	protected EStructuralFeature getMatchingTargetEStructuralFeature(EPackage targetEPackage,
			EStructuralFeature sourceEStructuralFeature) {

		EStructuralFeature targetEStructuralFeature;
		EClass sourceEClass = getContainingEClass(sourceEStructuralFeature);
		if (sourceEClass != null) {
			EClass targetEClass = getMatchingTargetEClass(targetEPackage, sourceEClass);

			if (targetEClass != null) {
				targetEStructuralFeature = findTargetFeatureByName(targetEClass, sourceEStructuralFeature);

				/*
				 * Failing that, see if we've defined a mapping to another field
				 */
				if (targetEStructuralFeature == null) {
					targetEStructuralFeature = mapToDifferentFeature(sourceEStructuralFeature);
					if (targetEStructuralFeature != null) {
						logger.debug("Successfully mapped source structural feature '"
								+ sourceEStructuralFeature.getName() + "' to different feature '"
								+ targetEStructuralFeature.getName() + "'");
					}
				}

				if (targetEStructuralFeature == null) {
					if (!loggedFeatureProblems.contains(sourceEStructuralFeature)) {
						logger.warn("An EStructuralFeature named '" + sourceEStructuralFeature.getName()
								+ "' could not be found by name or mapped in target eClass '" + targetEClass.getName()
								+ "'");
						loggedFeatureProblems.add(sourceEStructuralFeature);
						warning(new UpgradeProblem("An EStructuralFeature named '" + sourceEStructuralFeature.getName()
								+ "' could not be found by name or mapped in target eClass '" + targetEClass.getName()
								+ "'", targetEModel));
					}
				}

			} else {
				logger.warn("Couldn't find a corresponding name in the target package (" + targetEPackage.getName()
						+ ") for source class '" + sourceEClass.getName() + "'");
				warning(new UpgradeProblem("Couldn't find a corresponding name in the target package ("
						+ targetEPackage.getName() + ") for source class '" + sourceEClass.getName() + "'",
						targetEModel));
				targetEStructuralFeature = null;
			}
		} else {
			logger.error("Container for eStructuralFeature '" + sourceEStructuralFeature.getName() + "' is null");
			error(new UpgradeProblem("Container for eStructuralFeature '" + sourceEStructuralFeature.getName()
					+ "' is null", targetEModel));
			targetEStructuralFeature = null;
		}

		return targetEStructuralFeature;
	}

	@Override
	protected EClass getMatchingTargetEClass(EPackage targetEPackage, EClass sourceEClass) {
		EClass targetEClass;
		targetEClass = findTargetEClassByName(targetEPackage, sourceEClass);
		if (targetEClass == null) {
			targetEClass = mapToDifferentEClass(sourceEClass);
		}

		return targetEClass;
	}

	/*
	 * protected EClass getTarget(EClass eClass) { EClass targetEClass;
	 * targetEClass = findTargetEClassByName(eClass); if (targetEClass == null)
	 * { targetEClass = mapToDifferentEClass(eClass); }
	 *
	 * return targetEClass; }
	 */

	/*
	 * Look for an eAttribute in the target eClass that has the same name as the
	 * source eAttribute
	 */
	public EStructuralFeature findTargetFeatureByName(EClass targetEClass, EStructuralFeature sourceEStructuralFeature) {

		String featureName = sourceEStructuralFeature.getName();
		EStructuralFeature targetEStructuralFeature = targetEClass.getEStructuralFeature(featureName);

		return targetEStructuralFeature;
	}

	public EClass findTargetEClassByName(EPackage targetEPackage, EClass sourceEClass) {
		EClass targetEClass;

		// System.out.println("Looking for match for source class '" +
		// sourceEClass.getName());

		String eClassName = sourceEClass.getName();
		EClassifier eClassifier = targetEPackage.getEClassifier(eClassName);
		if (eClassifier != null) {
			if (eClassifier instanceof EClass) {
				targetEClass = (EClass) eClassifier;
				// System.out.println("Found match for source class '" +
				// sourceEClass.getName()
				// + "': '" + targetEClass.getName() + "'");
			} else {
				logger.error("EClassifier for source class '" + eClassName + "' not an instance of eClass");
				error(new UpgradeProblem("EClassifier for source class '" + eClassName + "' not an instance of eClass",
						targetEModel));
				targetEClass = null;
			}
		} else {
			logger.warn("Couldn't find a corresponding name in the target package (" + targetEPackage.getName()
					+ ") for class '" + eClassName + "'");
			warning(new UpgradeProblem("Couldn't find a corresponding name in the target package ("
					+ targetEPackage.getName() + ") for class '" + eClassName + "'", targetEModel));
			targetEClass = null;
		}

		return targetEClass;
	}

	/**
	 * Determines if we should ignore an attribute.
	 * <p>
	 * Default is to ignore attributes marked either
	 * <ul>
	 * <li>Transient</li>
	 * <li>Derived</li>
	 * </ul>
	 * </p>
	 * <p>
	 * Clients should override this if they wish to ignore other attributes.
	 * </p>
	 *
	 * @param attribute
	 *            Attribute to determine whether it should be ignored.
	 * @return <code>True</code> if attribute has to be ignored,
	 *         <code>False</code> otherwise.
	 */
	protected boolean shouldBeIgnored(EAttribute attribute) {
		boolean ignore = attribute.isTransient();
		ignore |= attribute.isDerived();
		return ignore;
	}

	protected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject, EObject targetEObject) {

		if (!shouldBeIgnored(sourceEAttribute) && sourceEObject.eIsSet(sourceEAttribute)) {
			// if (sourceEObject.eIsSet(sourceEAttribute)) {
			EDataType sourceDataType = sourceEAttribute.getEAttributeType();
			EAttribute targetEAttribute = (EAttribute) getTarget(sourceEAttribute);

			EDataType targetDataType;
			if (targetEAttribute != null) {
				targetDataType = targetEAttribute.getEAttributeType();
			} else {
				// System.out.println("Skipped copying attribute '" +
				// eAttribute.getName());
				return;
			}

			/*
			 * If they are both enumerations and of the same name, then do the
			 * enumeration translation from source to target
			 */
			if (sourceDataType instanceof EEnum && targetDataType instanceof EEnum) {
				// logger.debug("Found EMF enumeration: '" +
				// sourceDataType.getName() + "'");
				EEnum sourceEEnum = (EEnum) sourceDataType;
				EEnum targetEEnum = (EEnum) targetDataType;

				EFactory sourceFactory = sourceEEnum.getEPackage().getEFactoryInstance();
				EFactory targetFactory = targetEEnum.getEPackage().getEFactoryInstance();

				if (sourceEAttribute.isMany()) {
					@SuppressWarnings("unchecked")
					List<Enumerator> sourceEnumList = (List<Enumerator>) sourceEObject.eGet(sourceEAttribute);
					@SuppressWarnings("unchecked")
					List<Enumerator> targetEnumList = (List<Enumerator>) targetEObject
							.eGet(getTarget(sourceEAttribute));
					if (sourceEnumList.isEmpty()) {
						targetEnumList.clear();
					} else {
						List<Enumerator> enumList = new ArrayList<Enumerator>();
						for (int i = 0; i < sourceEnumList.size(); i++) {
							String sourceEnumString = sourceFactory.convertToString(sourceEEnum, sourceEnumList.get(i));
							// System.out.println("Creating literal from
							// string:
							// "
							// + sourceEnumString);
							Enumerator targetEnum = (Enumerator) targetFactory.createFromString(targetEEnum,
									sourceEnumString);
							enumList.add(targetEnum);
						}
						targetEnumList.addAll(enumList);
					}
				} else {
					String sourceEnumString = sourceFactory.convertToString(sourceEEnum, sourceEObject
							.eGet(sourceEAttribute));
					// System.out.println("Creating literal from string: "
					// +
					// sourceEnumString);
					Object targetEnumLiteral = targetFactory.createFromString(targetEEnum, sourceEnumString);

					targetEObject.eSet(getTarget(sourceEAttribute), targetEnumLiteral);
					// System.out.println("Successfully copied enum with
					// value
					// "
					// + sourceEnumString);
				}

			} else {

				/*
				 * If the attribute instance classes are incompatible, we have
				 * to do some special processing. Otherwise, use the default
				 * EcoreUtil.Copier behavior.
				 */
				// logger.debug("Source data type for attribute " +
				// sourceEAttribute.getName() + " is "
				// + sourceDataType.getInstanceClass() +
				// ", target data type for attribute "
				// + targetEAttribute.getName() + " is " +
				// targetDataType.getInstanceClass());
				if (sourceDataType.getInstanceClass() == null || targetDataType.getInstanceClass() == null) {
					logger.error("Found null data type instance class");
					error(new UpgradeProblem("Found null data type instance class", targetEModel));
				}
				if (sourceDataType.getInstanceClass() != targetDataType.getInstanceClass()) {
					// System.out.println("Found difference source and target
					// data
					// types
					// for attribute '"
					// + eAttribute.getName() + "'. (" +
					// sourceDataType.getName() +
					// ", "
					// + targetDataType.getName() +
					// ").\n Instance class name is '"
					// + sourceDataType.getInstanceClassName() + "'");
					String sourceShortClassName = getShortClassName(sourceDataType.getInstanceClass());
					String targetShortClassName = getShortClassName(targetDataType.getInstanceClass());

					/*
					 * If the source and target short class names are the same,
					 * then assume they are compatible and try to match
					 */
					if (!sourceShortClassName.equals(targetShortClassName)) {
						logger.warn("Can't copy attribute, source and target data type names differ: '"
								+ sourceShortClassName + "', '" + targetShortClassName + "' for source attribute '"
								+ sourceEAttribute.getName() + "'");
						warning(new UpgradeProblem("Can't copy attribute, source and target data type names differ: '"
								+ sourceShortClassName + "', '" + targetShortClassName + "' for source attribute '"
								+ sourceEAttribute.getName() + "'", targetEModel));
					}
				} else {
					/*
					 * The source and target attribute instance classes are
					 * identical, so use the default Copier behavior
					 */
					super.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);
				}
			}
		}
	}

	/**
	 * Returns the class name without its package qualifier, mirroring
	 * {@code org.apache.commons.lang.ClassUtils.getShortClassName} for the single
	 * use above &mdash; kept inline so the core bundle takes no commons-lang
	 * dependency.
	 */
	private static String getShortClassName(Class<?> cls) {
		return cls == null ? "" : cls.getSimpleName();
	}

	public EStructuralFeature mapToDifferentFeature(EStructuralFeature sourceStructuralFeature) {
		return null;
	}

	public EClass mapToDifferentEClass(EClass sourceEClass) {
		return null;
	}

}
