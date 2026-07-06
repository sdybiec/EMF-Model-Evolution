package com.humanfactor.emf.emodel;

import org.eclipse.emf.ecore.EFactory;

/**
 * The factory that creates the concrete objects of the EModel metamodel.
 */
public interface EModelFactory extends EFactory {

	EModelFactory eINSTANCE = com.humanfactor.emf.emodel.impl.EModelFactoryImpl.init();

	EModelEvolution createEModelEvolution();

	EModel createEModel();

	EPackageEvolution createEPackageEvolution();

	DynamicEPackageDescriptor createDynamicEPackageDescriptor();

	GeneratedEPackageDescriptor createGeneratedEPackageDescriptor();

	Migrator createMigrator();

	FixedContentHandlerDescriptor createFixedContentHandlerDescriptor();

	PatternContentHandlerDescriptor createPatternContentHandlerDescriptor();

	DynamicResourceDescriptor createDynamicResourceDescriptor();

	GeneratedResourceDescriptor createGeneratedResourceDescriptor();

	SerializationOption createSerializationOption();

	OptionKey createOptionKey();

	NamespaceURIFormatter createNamespaceURIFormatter();

	EModelPackage getEModelPackage();
}
