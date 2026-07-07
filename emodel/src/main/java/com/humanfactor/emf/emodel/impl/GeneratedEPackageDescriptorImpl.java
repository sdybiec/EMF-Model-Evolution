/**
 * <copyright>
 * </copyright>
 *
 * $Id: GeneratedEPackageDescriptorImpl.java,v 1.1 2010/11/21 21:15:46 sdybiec Exp $
 */
package com.humanfactor.emf.emodel.impl;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import org.apache.log4j.Logger;
import org.eclipse.emf.codegen.ecore.genmodel.GenModel;
import org.eclipse.emf.codegen.ecore.genmodel.GenPackage;
import org.eclipse.emf.common.CommonPlugin;
import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EFactory;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.plugin.EcorePlugin;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;

import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.EModelPlugin;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.util.ExceptionUtil;

/**
 * <!-- begin-user-doc --> An implementation of the model object '
 * <em><b>Generated EPackage Descriptor</b></em>'. <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.GeneratedEPackageDescriptorImpl#getGenModelURI <em>Gen Model URI</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.GeneratedEPackageDescriptorImpl#getPackageImplClassName <em>Package Impl Class Name</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.GeneratedEPackageDescriptorImpl#getResourceFactoryImplClassName <em>Resource Factory Impl Class Name</em>}</li>
 * </ul>
 *
 * @generated
 */
public class GeneratedEPackageDescriptorImpl extends VersionedEPackageDescriptorImpl
		implements GeneratedEPackageDescriptor {

	private static Logger logger = Logger.getLogger(GeneratedEPackageDescriptorImpl.class);

	/**
	 * The default value of the '{@link #getGenModelURI() <em>Gen Model URI</em>}' attribute.
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @see #getGenModelURI()
	 * @generated
	 * @ordered
	 */
	protected static final URI GEN_MODEL_URI_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getGenModelURI() <em>Gen Model URI</em>}' attribute.
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @see #getGenModelURI()
	 * @generated
	 * @ordered
	 */
	protected URI genModelURI = GEN_MODEL_URI_EDEFAULT;

	/**
	 * The default value of the '{@link #getPackageImplClassName() <em>Package Impl Class Name</em>}' attribute.
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @see #getPackageImplClassName()
	 * @generated
	 * @ordered
	 */
	protected static final String PACKAGE_IMPL_CLASS_NAME_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getPackageImplClassName() <em>Package Impl Class Name</em>}' attribute.
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @see #getPackageImplClassName()
	 * @generated
	 * @ordered
	 */
	protected String packageImplClassName = PACKAGE_IMPL_CLASS_NAME_EDEFAULT;

	/**
	 * The default value of the '{@link #getResourceFactoryImplClassName() <em>Resource Factory Impl Class Name</em>}' attribute.
	 * <!-- begin-user-doc
	 * --> <!-- end-user-doc -->
	 * @see #getResourceFactoryImplClassName()
	 * @generated
	 * @ordered
	 */
	protected static final String RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getResourceFactoryImplClassName() <em>Resource Factory Impl Class Name</em>}' attribute.
	 * <!-- begin-user-doc
	 * --> <!-- end-user-doc -->
	 * @see #getResourceFactoryImplClassName()
	 * @generated
	 * @ordered
	 */
	protected String resourceFactoryImplClassName = RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT;

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	protected GeneratedEPackageDescriptorImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.GENERATED_EPACKAGE_DESCRIPTOR;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public URI getGenModelURI() {
		return genModelURI;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public void setGenModelURI(URI newGenModelURI) {
		URI oldGenModelURI = genModelURI;
		genModelURI = newGenModelURI;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI, oldGenModelURI, genModelURI));
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * 
	 * @generated NOT
	 */
	public String getPackageImplClassName() {
		if (packageImplClassName == null) {
			try {
				GenModel genModel = getGenModel();
				if (genModel != null) {
					List<GenPackage> genPackages = genModel.getGenPackages();
					for (GenPackage genPackage : genPackages) {
						// EcoreUtil.resolveAll(genPackage);
						EPackage ePackage = genPackage.getEcorePackage();
						if (nsURI != null && nsURI.equals(ePackage.getNsURI())) {
							ePackage = genPackage.getEcorePackage();
							String packagePackageName;
							if (!genModel.isSuppressInterfaces()) {
								packagePackageName = genPackage.getClassPackageName();
							} else {
								packagePackageName = genPackage.getReflectionPackageName();
							}
							String packageClassName = genPackage.getPackageClassName();
							logger.debug("PackageImpl class name is " + packagePackageName + "." + packageClassName);
							setPackageImplClassName(packagePackageName + "." + packageClassName);
						}
					}
				}
			} catch (VersionedEPackageException e) {
				logger.error(ExceptionUtil.getStackTrace(e), e);
			}
		}
		return packageImplClassName;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public void setPackageImplClassName(String newPackageImplClassName) {
		String oldPackageImplClassName = packageImplClassName;
		packageImplClassName = newPackageImplClassName;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME, oldPackageImplClassName, packageImplClassName));
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * 
	 * @generated NOT
	 */
	public String getResourceFactoryImplClassName() {
		if (resourceFactoryImplClassName == null) {
			try {
				GenModel genModel = getGenModel();
				List<GenPackage> genPackages = genModel.getGenPackages();
				for (GenPackage genPackage : genPackages) {
					// EcoreUtil.resolveAll(genPackage);
					EPackage ePackage = genPackage.getEcorePackage();
					if (nsURI != null && nsURI.equals(ePackage.getNsURI())) {
						ePackage = genPackage.getEcorePackage();
						String utilPackageName = genPackage.getUtilitiesPackageName();
						String resourceFactoryClassName = genPackage.getResourceFactoryClassName();
						logger.debug("ResourceFactoryImpl class name is " + utilPackageName + "."
								+ resourceFactoryClassName);
						setResourceFactoryImplClassName(utilPackageName + "." + resourceFactoryClassName);
					}
				}

			} catch (VersionedEPackageException e) {
				logger.error(ExceptionUtil.getStackTrace(e), e);
			}
		}

		return resourceFactoryImplClassName;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public void setResourceFactoryImplClassName(String newResourceFactoryImplClassName) {
		String oldResourceFactoryImplClassName = resourceFactoryImplClassName;
		resourceFactoryImplClassName = newResourceFactoryImplClassName;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME, oldResourceFactoryImplClassName, resourceFactoryImplClassName));
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI:
				return getGenModelURI();
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME:
				return getPackageImplClassName();
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME:
				return getResourceFactoryImplClassName();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI:
				setGenModelURI((URI)newValue);
				return;
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME:
				setPackageImplClassName((String)newValue);
				return;
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME:
				setResourceFactoryImplClassName((String)newValue);
				return;
		}
		super.eSet(featureID, newValue);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI:
				setGenModelURI(GEN_MODEL_URI_EDEFAULT);
				return;
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME:
				setPackageImplClassName(PACKAGE_IMPL_CLASS_NAME_EDEFAULT);
				return;
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME:
				setResourceFactoryImplClassName(RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT);
				return;
		}
		super.eUnset(featureID);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI:
				return GEN_MODEL_URI_EDEFAULT == null ? genModelURI != null : !GEN_MODEL_URI_EDEFAULT.equals(genModelURI);
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME:
				return PACKAGE_IMPL_CLASS_NAME_EDEFAULT == null ? packageImplClassName != null : !PACKAGE_IMPL_CLASS_NAME_EDEFAULT.equals(packageImplClassName);
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME:
				return RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT == null ? resourceFactoryImplClassName != null : !RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT.equals(resourceFactoryImplClassName);
		}
		return super.eIsSet(featureID);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public String toString() {
		if (eIsProxy()) return super.toString();

		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (genModelURI: ");
		result.append(genModelURI);
		result.append(", packageImplClassName: ");
		result.append(packageImplClassName);
		result.append(", resourceFactoryImplClassName: ");
		result.append(resourceFactoryImplClassName);
		result.append(')');
		return result.toString();
	}

	/**
	 * <!-- begin-user-doc --> Resolves the generated {@code EPackage} lazily: the
	 * inherited accessor only returns the stored reference, which the evolution builder
	 * does not populate for generated descriptors in standalone mode. When it is unset we
	 * {@link #loadEPackage() load} the compiled package (from the global registry or by
	 * class name) and cache it, so callers such as the version copiers see a resolved
	 * package rather than {@code null}. <!-- end-user-doc -->
	 *
	 * @generated NOT
	 */
	@Override
	public EPackage getEPackage() {
		EPackage ePackage = super.getEPackage();
		if (ePackage == null) {
			try {
				ePackage = loadEPackage();
				if (ePackage != null) {
					setEPackage(ePackage);
				}
			} catch (VersionedEPackageException e) {
				logger.debug("Unable to lazily load generated EPackage for nsURI '" + getNsURI() + "'", e);
			} catch (RuntimeException e) {
				// Resolution paths that need Eclipse (e.g. loading a genmodel from a
				// platform:/plugin URI) throw unchecked in standalone. Preserve the prior
				// contract — return null rather than propagate — so callers that probe many
				// descriptors (e.g. VersionCopier.getPackageDescriptor) keep working.
				logger.debug("Could not lazily resolve generated EPackage for nsURI '" + getNsURI() + "'", e);
			}
		}
		return ePackage;
	}

	@Override
	public EPackage loadEPackage() throws VersionedEPackageException {
		EPackage loadedEPackage;

		// ProjectMap projectMap = EModelPlugin.INSTANCE.getProjectMap();
		// EPackage.Registry packageRegistry =
		// EModelPlugin.INSTANCE.getPackageRegistry();
		// IProjectDescriptor projectDescriptor =
		// projectMap.getProjectDescriptor(projectName);
		// Collection<IPackageDescriptor> packageDescriptors = projectDescriptor
		// .getPackageDescriptors();
		// for (IPackageDescriptor packageDescriptor : packageDescriptors) {
		// URI nsURI = packageDescriptor.getNsURI();
		// if (nsURI.equals(URI.createURI(getNsURI()))) {
		// packageDescriptor.setUsePackage(loadedEPackage, packageRegistry);
		// loadedEPackage = packageDescriptor.getEPackage();
		// }
		// }
		// Resource.Factory.Registry resourceFactoryRegistry =
		// EModelPlugin.INSTANCE.getResourceFactoryRegistry();
		// EPackage.Registry packageRegistry =
		// EModelPlugin.INSTANCE.getPackageRegistry();

		loadedEPackage = EPackage.Registry.INSTANCE.getEPackage(getNsURI());

		String pluginId = getProjectName();
		if (loadedEPackage == null) {
			try {
				loadedEPackage = loadEPackageClass(pluginId, getPackageImplClassName());
				if (loadedEPackage != null) {
					logger.debug("Loaded generated EPackage '" + getPackageImplClassName() + "' with nsURI: "
							+ loadedEPackage.getNsURI());
				}
			} catch (EPackageEvolutionFactoryException e) {
				throw new VersionedEPackageException(e);
			}
		}

		if (loadedEPackage == null || !(loadedEPackage instanceof EPackage)) {
			// logger.error("Unable to load ePackage '" + getPackageImplClassName() + "'");
			loadedEPackage = super.loadEPackage();
			if (loadedEPackage != null) {
				logger.debug("Loaded generated EPackage '" + getPackageImplClassName() + "' with nsURI: "
						+ loadedEPackage.getNsURI());
			}
		}

		if (loadedEPackage == null) {
			logger.error("Unable to load ePackage '" + getPackageImplClassName() + "'");
		}

		return loadedEPackage;
	}

	public EPackage loadEPackageClassOrig(String pluginId, String className) throws EPackageEvolutionFactoryException {
		EPackage loadedEPackage;
		try {
			Class<?> javaClass = CommonPlugin.loadClass(pluginId, getPackageImplClassName());
			Field field = javaClass.getField("eINSTANCE");
			Object ePackageObject = field.get(null);
			if (ePackageObject instanceof EPackage) {
				loadedEPackage = (EPackage) ePackageObject;
				logger.debug("Loaded and initialized generated EPackage '" + ePackageObject.getClass().getName() + "'");
			} else {
				throw new EPackageEvolutionFactoryException(
						"Unable to invoke init() method on ePackage '" + className + "'");
			}
		} catch (SecurityException e) {
			logger.error(ExceptionUtil.getStackTrace(e), e);
			loadedEPackage = null;
		} catch (IllegalArgumentException e) {
			logger.error(ExceptionUtil.getStackTrace(e), e);
			loadedEPackage = null;
		} catch (ClassNotFoundException e) {
			logger.error(ExceptionUtil.getStackTrace(e), e);
			loadedEPackage = null;
		} catch (NoSuchFieldException e) {
			logger.error(ExceptionUtil.getStackTrace(e), e);
			loadedEPackage = null;
		} catch (IllegalAccessException e) {
			logger.error(ExceptionUtil.getStackTrace(e), e);
			loadedEPackage = null;
		}
		return loadedEPackage;
	}

	public EPackage loadEPackageClass(String pluginId, String className) throws EPackageEvolutionFactoryException {
		EPackage loadedEPackage;

		ClassLoader classLoader = EModelPlugin.INSTANCE.getClassLoader();

		try {
			// Class<?> rPackageImpl_Class = Class.forName(className);
			Class<?> rPackageImpl_Class = Class.forName(className, true, classLoader);
			// Field field = rPackageImpl_Class.getField("eINSTANCE");
			// Object ePackageObject = field.get(null);
			Method rPackageImpl_Init_Method = rPackageImpl_Class.getMethod("init", new Class[] {});
			Object ePackageObject = rPackageImpl_Init_Method.invoke(null, new Object[] {});

			if (ePackageObject instanceof EPackage) {
				loadedEPackage = (EPackage) ePackageObject;
				logger.debug("Loaded and initialized generated EPackage '" + ePackageObject.getClass().getName() + "'");
			} else {
				throw new EPackageEvolutionFactoryException(
						"Unable to invoke init() method on ePackage '" + className + "'");
			}
		} catch (Exception e) {
			logger.error(ExceptionUtil.getStackTrace(e), e);
			loadedEPackage = null;
		}
		return loadedEPackage;
	}

	@Override
	public EFactory getEFactory() {
		return null;
	}

	GenModel genModel;

	public GenModel getGenModel() throws VersionedEPackageException {
		if (genModel == null && genModelURI != null) {
			Map<String, URI> nsuri2GenModelMap = EcorePlugin.getEPackageNsURIToGenModelLocationMap(false);
			URI localizedGenModelURI = nsuri2GenModelMap.get(nsURI.toString());
			if (localizedGenModelURI != null) {
				genModel = (GenModel) createResourceSet().getResource(genModelURI, true).getContents().get(0);
			} else {
				throw new VersionedEPackageException("GenModel for model with nsURI " + nsURI + " with URI "
						+ genModelURI + " is not in the location map.");
			}
		}
		return genModel;
	}

	public ResourceSet createResourceSet() {
		ResourceSet result = new ResourceSetImpl();
		result.getURIConverter().getURIMap().putAll(EcorePlugin.computePlatformURIMap());
		return result;
	}

} // GeneratedEPackageDescriptorImpl
