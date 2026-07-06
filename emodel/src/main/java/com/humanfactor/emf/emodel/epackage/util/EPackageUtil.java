package com.humanfactor.emf.emodel.epackage.util;

import java.io.IOException;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.EcoreResourceFactoryImpl;

/**
 * Utilities for loading {@link EPackage}s from Ecore artifacts. Kept in
 * {@code epackage.util} alongside the reflective helpers the copiers use.
 */
public class EPackageUtil {

	private EPackageUtil() {
	}

	/**
	 * Loads an {@code .ecore} file and returns its root {@link EPackage}. Uses a
	 * private {@link ResourceSet} with the Ecore factory registered so it works
	 * unchanged in standalone Java SE.
	 *
	 * @param ecoreURI the URI of the {@code .ecore} resource.
	 * @return the first {@link EPackage} in the resource.
	 * @throws IOException if the resource cannot be loaded or contains no
	 *                     {@link EPackage}.
	 */
	public static EPackage loadEcoreFile(URI ecoreURI) throws IOException {
		ResourceSet resourceSet = new ResourceSetImpl();
		resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap().put("ecore",
				new EcoreResourceFactoryImpl());
		resourceSet.getPackageRegistry().put(EcorePackage.eNS_URI, EcorePackage.eINSTANCE);

		Resource resource = resourceSet.createResource(ecoreURI);
		resource.load(null);
		for (EObject content : resource.getContents()) {
			if (content instanceof EPackage) {
				return (EPackage) content;
			}
		}
		throw new IOException("No EPackage found in Ecore resource '" + ecoreURI + "'");
	}
}
