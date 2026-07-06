package com.humanfactor.emf.emodel.util;

import java.io.IOException;
import java.util.List;
import java.util.regex.Pattern;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.ContentHandler;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.RootXMLContentHandlerImpl;

import com.humanfactor.emf.emodel.ContentHandlerDescriptor;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.FixedContentHandlerDescriptor;
import com.humanfactor.emf.emodel.PatternContentHandlerDescriptor;
import com.humanfactor.emf.emodel.ResourceType;

public class EModelEvolutionUtil {

	public static ContentHandler convertContentHandlerDescriptor(ContentHandlerDescriptor contentHandlerDescriptor) {
		ContentHandler contentHandler;

		String contentTypeID = contentHandlerDescriptor.getId();
		contentTypeID = ((contentTypeID == null || contentTypeID.trim().length() == 0) ? null : contentTypeID);

		String[] extensions;
		List<String> extensionList = contentHandlerDescriptor.getHandledFileExtensions();
		if (extensionList.isEmpty()) {
			extensions = null;
		} else {
			extensions = (String[]) extensionList.toArray(new String[extensionList.size()]);
		}

		ResourceType resourceType = contentHandlerDescriptor.getXmlResourceType();
		String kind;
		switch (resourceType) {
		case XMI:
			kind = RootXMLContentHandlerImpl.XMI_KIND;
			break;
		case XML:
			kind = null;
			break;
		default:
			kind = null;
			break;
		}
		contentTypeID = ((contentTypeID == null || contentTypeID.trim().length() == 0) ? null : contentTypeID);

		if (contentHandlerDescriptor instanceof FixedContentHandlerDescriptor) {
			FixedContentHandlerDescriptor descriptor = (FixedContentHandlerDescriptor) contentHandlerDescriptor;
			String nsURI = descriptor.getNsURI();
			contentHandler = new RootXMLContentHandlerImpl(contentTypeID, extensions, kind, nsURI, null);
		} else if (contentHandlerDescriptor instanceof PatternContentHandlerDescriptor) {
			PatternContentHandlerDescriptor descriptor = (PatternContentHandlerDescriptor) contentHandlerDescriptor;
			Pattern namespacePattern = descriptor.getNsURIPattern();
			contentHandler = new RootXMLContentHandlerImpl(contentTypeID, extensions, kind, namespacePattern, null);
		} else {
			contentHandler = null;
		}

		return contentHandler;
	}

	private static ResourceSet createResourceSet() {
		ResourceSet resourceSet = new ResourceSetImpl();
		resourceSet.getPackageRegistry().put(EModelPackage.eNS_URI, EModelPackage.eINSTANCE);
		resourceSet.getResourceFactoryRegistry().getContentTypeToFactoryMap().put(EModelPackage.eNS_URI,
				new EModelResourceFactoryImpl());
		return resourceSet;
	}

	public static void saveEModelEvolution(EModelEvolution evolution, String fileNameURI) throws IOException {
		ResourceSet resourceSet = createResourceSet();
		Resource resource = resourceSet.createResource(URI.createURI(fileNameURI), EModelPackage.eNS_URI);
		resource.getContents().add(evolution);
		resource.save(null);
	}

	public static EModelEvolution loadEModelEvolution(String fileNameURI) throws IOException {
		ResourceSet resourceSet = createResourceSet();
		URI fileURI = URI.createURI(fileNameURI);
		Resource resource = resourceSet.createResource(fileURI, EModelPackage.eNS_URI);
		resource.load(null);
		// Resource resource = resourceSet.getResource(fileURI, true);
		EModelEvolution evolution = (EModelEvolution) resource.getContents().get(0);
		return evolution;
	}
}
