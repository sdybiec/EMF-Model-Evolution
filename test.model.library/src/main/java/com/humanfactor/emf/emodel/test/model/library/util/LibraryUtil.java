package com.humanfactor.emf.emodel.test.model.library.util;

import java.io.IOException;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;

import com.humanfactor.emf.emodel.test.model.library.Library;
import com.humanfactor.emf.emodel.test.model.library.LibraryPackage;

public class LibraryUtil {

	private static ResourceSet createResourceSet() {
		ResourceSet resourceSet = new ResourceSetImpl();
		resourceSet.getPackageRegistry().put(LibraryPackage.eNS_URI, LibraryPackage.eINSTANCE);
		resourceSet.getResourceFactoryRegistry().getContentTypeToFactoryMap().put(LibraryPackage.eNS_URI,
				new LibraryResourceFactoryImpl());
		return resourceSet;
	}

	public static void saveLibrary(Library library, String fileNameURI) throws IOException {
		ResourceSet resourceSet = createResourceSet();
		Resource resource = resourceSet.createResource(URI.createURI(fileNameURI), LibraryPackage.eNS_URI);
		resource.getContents().add(library);
		resource.save(null);
	}

	public static Library loadLibrary(String fileNameURI) throws IOException {
		ResourceSet resourceSet = createResourceSet();
		URI fileURI = URI.createURI(fileNameURI);
		Resource resource = resourceSet.createResource(fileURI, LibraryPackage.eNS_URI);
		resource.load(null);
		// Resource resource = resourceSet.getResource(fileURI, true);
		Library genSpec = (Library) resource.getContents().get(0);
		return genSpec;
	}
}
