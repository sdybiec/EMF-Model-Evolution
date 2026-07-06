/**
 */
package com.humanfactor.emf.emodel;

import com.humanfactor.emf.upgrade.ModelEvolutionException;

import org.eclipse.emf.common.util.Monitor;

import org.eclipse.emf.ecore.EObject;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Migrator</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.Migrator#getNextEModel <em>Next EModel</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.Migrator#getSourceEModel <em>Source EModel</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.Migrator#getSourceEModelPackageURI <em>Source EModel Package URI</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.Migrator#getTargetEModelPackageURI <em>Target EModel Package URI</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.EModelPackage#getMigrator()
 * @model
 * @generated
 */
public interface Migrator extends EObject {
	/**
	 * Returns the value of the '<em><b>Next EModel</b></em>' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Next EModel</em>' reference.
	 * @see #setNextEModel(EModel)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getMigrator_NextEModel()
	 * @model
	 * @generated
	 */
	EModel getNextEModel();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.Migrator#getNextEModel <em>Next EModel</em>}' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Next EModel</em>' reference.
	 * @see #getNextEModel()
	 * @generated
	 */
	void setNextEModel(EModel value);

	/**
	 * Returns the value of the '<em><b>Source EModel</b></em>' container reference.
	 * It is bidirectional and its opposite is '{@link com.humanfactor.emf.emodel.EModel#getMigrator <em>Migrator</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Source EModel</em>' container reference.
	 * @see #setSourceEModel(EModel)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getMigrator_SourceEModel()
	 * @see com.humanfactor.emf.emodel.EModel#getMigrator
	 * @model opposite="migrator" transient="false"
	 * @generated
	 */
	EModel getSourceEModel();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.Migrator#getSourceEModel <em>Source EModel</em>}' container reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Source EModel</em>' container reference.
	 * @see #getSourceEModel()
	 * @generated
	 */
	void setSourceEModel(EModel value);

	/**
	 * Returns the value of the '<em><b>Source EModel Package URI</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Source EModel Package URI</em>' attribute.
	 * @see #setSourceEModelPackageURI(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getMigrator_SourceEModelPackageURI()
	 * @model
	 * @generated
	 */
	String getSourceEModelPackageURI();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.Migrator#getSourceEModelPackageURI <em>Source EModel Package URI</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Source EModel Package URI</em>' attribute.
	 * @see #getSourceEModelPackageURI()
	 * @generated
	 */
	void setSourceEModelPackageURI(String value);

	/**
	 * Returns the value of the '<em><b>Target EModel Package URI</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Target EModel Package URI</em>' attribute.
	 * @see #setTargetEModelPackageURI(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getMigrator_TargetEModelPackageURI()
	 * @model
	 * @generated
	 */
	String getTargetEModelPackageURI();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.Migrator#getTargetEModelPackageURI <em>Target EModel Package URI</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Target EModel Package URI</em>' attribute.
	 * @see #getTargetEModelPackageURI()
	 * @generated
	 */
	void setTargetEModelPackageURI(String value);

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @model exceptions="com.humanfactor.emf.emodel.ModelEvolutionException" monitorDataType="com.humanfactor.emf.emodel.Monitor"
	 * @generated
	 */
	EObject migrate(EObject sourceEObject, Monitor monitor) throws ModelEvolutionException;

} // Migrator
