/**
 */
package com.humanfactor.emf.emodel;

import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;

import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

import org.eclipse.emf.common.util.EList;

import org.eclipse.emf.ecore.EObject;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Evolution</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.EModelEvolution#getName <em>Name</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.EModelEvolution#getModels <em>Models</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.EModelEvolution#getPackageEvolutions <em>Package Evolutions</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.EModelEvolution#getMostRecentEModelVersion <em>Most Recent EModel Version</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.EModelEvolution#getResourceDescriptors <em>Resource Descriptors</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.EModelEvolution#getOptionKeys <em>Option Keys</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.EModelEvolution#getContentHandlers <em>Content Handlers</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.EModelPackage#getEModelEvolution()
 * @model
 * @generated
 */
public interface EModelEvolution extends EObject {
	/**
	 * Returns the value of the '<em><b>Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Name</em>' attribute.
	 * @see #setName(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEModelEvolution_Name()
	 * @model
	 * @generated
	 */
	String getName();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.EModelEvolution#getName <em>Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Name</em>' attribute.
	 * @see #getName()
	 * @generated
	 */
	void setName(String value);

	/**
	 * Returns the value of the '<em><b>Models</b></em>' containment reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.EModel}.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Models</em>' containment reference list.
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEModelEvolution_Models()
	 * @model containment="true" required="true"
	 * @generated
	 */
	EList<EModel> getModels();

	/**
	 * Returns the value of the '<em><b>Package Evolutions</b></em>' containment reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.EPackageEvolution}.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Package Evolutions</em>' containment reference list.
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEModelEvolution_PackageEvolutions()
	 * @model containment="true" required="true"
	 * @generated
	 */
	EList<EPackageEvolution> getPackageEvolutions();

	/**
	 * Returns the value of the '<em><b>Most Recent EModel Version</b></em>' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Most Recent EModel Version</em>' reference.
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEModelEvolution_MostRecentEModelVersion()
	 * @model resolveProxies="false" transient="true" changeable="false" volatile="true" derived="true"
	 * @generated
	 */
	EModel getMostRecentEModelVersion();

	/**
	 * Returns the value of the '<em><b>Resource Descriptors</b></em>' containment reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.ResourceDescriptor}.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Resource Descriptors</em>' containment reference list.
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEModelEvolution_ResourceDescriptors()
	 * @model containment="true"
	 * @generated
	 */
	EList<ResourceDescriptor> getResourceDescriptors();

	/**
	 * Returns the value of the '<em><b>Option Keys</b></em>' containment reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.OptionKey}.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Option Keys</em>' containment reference list.
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEModelEvolution_OptionKeys()
	 * @model containment="true"
	 * @generated
	 */
	EList<OptionKey> getOptionKeys();

	/**
	 * Returns the value of the '<em><b>Content Handlers</b></em>' containment reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.ContentHandlerDescriptor}.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Content Handlers</em>' containment reference list.
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEModelEvolution_ContentHandlers()
	 * @model containment="true"
	 * @generated
	 */
	EList<ContentHandlerDescriptor> getContentHandlers();

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @model exceptions="com.humanfactor.emf.emodel.VersionedEPackageException" versionIdDataType="com.humanfactor.emf.emodel.VersionIdentifier"
	 * @generated
	 */
	VersionedEPackageDescriptor findEPackageDescriptor(String packageId, VersionIdentifier versionId, EPackageDescriptorType ePackageDescriptorType) throws VersionedEPackageException;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @model exceptions="com.humanfactor.emf.emodel.ModelEvolutionException" versionIdDataType="com.humanfactor.emf.emodel.VersionIdentifier"
	 * @generated
	 */
	EModel findEModel(VersionIdentifier versionId) throws ModelEvolutionException;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @model exceptions="com.humanfactor.emf.emodel.ModelEvolutionException"
	 * @generated
	 */
	EModel findEModel(String contentType) throws ModelEvolutionException;

	/**
	 * A registry mapping a model instance's namespace URI to the
	 * {@link EModelEvolution} that describes its evolution. Populated in Eclipse
	 * from the {@code emodel_evolution} extension point and standalone by the
	 * project-map classpath scan.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated NOT
	 */
	interface Registry extends java.util.Map<String, Object> {
		/**
		 * Looks up the value, converting an {@link EModelEvolution.Descriptor} to an
		 * {@link EModelEvolution} on demand.
		 */
		EModelEvolution getEModelEvolution(String nsURI);

		/**
		 * The single evolution registered here, for the common case of exactly one model lineage — so a
		 * consumer can resolve "the" evolution without naming a version nsURI it may not know (backing
		 * {@code UpgradingResourceSet}'s no-arg form). A lineage is registered under each of its version
		 * nsURIs — and, standalone, each key may resolve to a <em>distinct load</em> of the same evolution
		 * — so entries are de-duplicated by lineage: the terminal version's nsURI, falling back to the
		 * evolution name, then object identity. Returns {@code null} when nothing is registered; throws
		 * {@link IllegalStateException} when two or more <em>distinct</em> lineages are registered, since a
		 * default is then ambiguous — resolve one by its nsURI with {@link #getEModelEvolution(String)}.
		 */
		default EModelEvolution getEModelEvolution() {
			EModelEvolution sole = null;
			// Snapshot the keys: resolving a Descriptor caches the loaded evolution back under its key
			// (a put), which would otherwise mutate the map mid-iteration.
			for (String nsURI : new java.util.ArrayList<String>(keySet())) {
				EModelEvolution candidate = getEModelEvolution(nsURI);
				if (candidate == null || sameLineage(sole, candidate)) {
					continue;
				}
				if (sole != null) {
					throw new IllegalStateException("The EModelEvolution.Registry holds more than one "
							+ "distinct model evolution, so a default evolution is ambiguous. Resolve one by its "
							+ "version nsURI instead (e.g. UpgradingResourceSet.fromRegistry(nsURI)), or construct "
							+ "the UpgradingResourceSet with a caller-supplied evolution.");
				}
				sole = candidate;
			}
			return sole;
		}

		/** Whether {@code b} belongs to the same lineage as the already-selected {@code a}. */
		private static boolean sameLineage(EModelEvolution a, EModelEvolution b) {
			if (a == null || b == null) {
				return false;
			}
			if (a == b) {
				return true;
			}
			String at = terminalNsURI(a);
			String bt = terminalNsURI(b);
			if (at != null && at.equals(bt)) {
				return true;
			}
			return a.getName() != null && a.getName().equals(b.getName());
		}

		/** The terminal (most-recent) version's root nsURI — a stable lineage key across separate loads. */
		private static String terminalNsURI(EModelEvolution evolution) {
			EModel terminal = evolution.getMostRecentEModelVersion();
			if (terminal != null && terminal.getRootEPackage() != null) {
				return terminal.getRootEPackage().getNsURI();
			}
			return null;
		}

		Registry INSTANCE = com.humanfactor.emf.emodel.registry.EModelEvolutionRegistry.createGlobalRegistry();
	}

	/**
	 * A lazy wrapper stored in the {@link Registry}; resolves the evolution
	 * resource on first access.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated NOT
	 */
	interface Descriptor {
		EModelEvolution getEModelEvolution();
	}

} // EModelEvolution
