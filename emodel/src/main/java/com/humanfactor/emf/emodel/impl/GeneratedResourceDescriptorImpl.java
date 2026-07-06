/**
 * <copyright>
 * </copyright>
 *
 * $Id: GeneratedResourceDescriptorImpl.java,v 1.1 2010/11/21 21:15:46 sdybiec Exp $
 */
package com.humanfactor.emf.emodel.impl;

import org.apache.log4j.Logger;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.Resource.Factory;
import org.eclipse.emf.ecore.resource.impl.ResourceFactoryRegistryImpl;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.EModelPlugin;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.GeneratedResourceDescriptor;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.util.ExceptionUtil;

/**
 * <!-- begin-user-doc --> An implementation of the model object '
 * <em><b>Generated Resource Descriptor</b></em>'. <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.GeneratedResourceDescriptorImpl#getResourceFactoryClassName <em>Resource Factory Class Name</em>}</li>
 * </ul>
 *
 * @generated
 */
public class GeneratedResourceDescriptorImpl extends ResourceDescriptorImpl implements GeneratedResourceDescriptor {

	private static Logger logger = Logger.getLogger(GeneratedResourceDescriptorImpl.class);
	/**
	 * The default value of the '{@link #getResourceFactoryClassName() <em>Resource Factory Class Name</em>}' attribute.
	 * <!-- begin-user-doc --> <!--
	 * end-user-doc -->
	 * @see #getResourceFactoryClassName()
	 * @generated
	 * @ordered
	 */
	protected static final String RESOURCE_FACTORY_CLASS_NAME_EDEFAULT = null;

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	protected GeneratedResourceDescriptorImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.GENERATED_RESOURCE_DESCRIPTOR;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * 
	 * @generated NOT
	 */
	public String getResourceFactoryClassName() {
		String resourceFactoryClassName;
		EModel eModel = getEModel();
		VersionedEPackageDescriptor descriptor = eModel.getRootEPackage();
		if (descriptor instanceof GeneratedEPackageDescriptor) {
			GeneratedEPackageDescriptor genDescriptor = (GeneratedEPackageDescriptor) descriptor;
			resourceFactoryClassName = genDescriptor.getResourceFactoryImplClassName();
		} else {
			logger.error("Root EPackageDescriptor in EModel must be instance of GeneratedEPackageDescriptor");
			resourceFactoryClassName = null;
		}
		return resourceFactoryClassName;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
			case EModelPackage.GENERATED_RESOURCE_DESCRIPTOR__RESOURCE_FACTORY_CLASS_NAME:
				return getResourceFactoryClassName();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
			case EModelPackage.GENERATED_RESOURCE_DESCRIPTOR__RESOURCE_FACTORY_CLASS_NAME:
				return RESOURCE_FACTORY_CLASS_NAME_EDEFAULT == null ? getResourceFactoryClassName() != null : !RESOURCE_FACTORY_CLASS_NAME_EDEFAULT.equals(getResourceFactoryClassName());
		}
		return super.eIsSet(featureID);
	}

	@Override
	public Factory.Descriptor getFactoryDescriptor() {
		if (!isSetFactoryDescriptor()) {

			if (!EModelPlugin.IS_ECLIPSE_RUNNING) {

				Resource.Factory.Descriptor factoryDescriptor = new Resource.Factory.Descriptor() {
					public Factory createFactory() {
						Factory genFactory;
						String factoryImplClassName = getResourceFactoryClassName();
						ClassLoader classLoader = Thread.currentThread().getContextClassLoader();

						try {
							Class<?> factoryImplClass = Class.forName(factoryImplClassName, true, classLoader);
							Object factoryObject = factoryImplClass.newInstance();
							if (factoryObject instanceof Resource.Factory) {
								genFactory = (Factory) factoryObject;
								// logger.debug("Loaded ResourceFactory class '" + factoryImplClassName + "'");
							} else {
								genFactory = null;
								logger.error("Loaded class '" + factoryImplClassName
										+ "' is not an instance of Resource.Factory.");
							}
						} catch (Exception e) {
							genFactory = null;
							logger.error(ExceptionUtil.getStackTrace(e), e);
						}
						return genFactory;
					}
				};

				setFactoryDescriptor(factoryDescriptor);

			} else {
				Factory.Descriptor factoryDescriptor = new Resource.Factory.Descriptor() {
					public Factory createFactory() {
						Object resourceFactory = Resource.Factory.Registry.INSTANCE.getExtensionToFactoryMap()
								.get(getExtension());
						if (resourceFactory == null) {
							resourceFactory = Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap()
									.get(getContentType());
						}
						return (Factory) ResourceFactoryRegistryImpl.convert(resourceFactory);
					}
				};

				setFactoryDescriptor(factoryDescriptor);
			}

		}

		return factoryDescriptor;
	}

} // GeneratedResourceDescriptorImpl
