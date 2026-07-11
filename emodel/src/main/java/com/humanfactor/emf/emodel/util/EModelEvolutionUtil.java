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

	/**
	 * Serializes {@code evolution} to {@code fileNameURI} with <b>portable</b> package URIs.
	 * <p>
	 * A live evolution built by scanning the classpath carries machine-specific descriptor URIs — a
	 * dynamic package's {@code ecoreFileURI} looks like
	 * {@code archive:file:/home/…/.m2/…/model-1.0.0.jar!/model/…/library.ecore}. Committing that as
	 * {@code <model>.evolution} produces a file that only resolves on the machine that wrote it. This
	 * rewrites every such URI to {@code platform:/plugin/<projectName>/<path-inside-the-project>} —
	 * the same form generated descriptors already use — so the re-emitted resource is valid on any
	 * machine. Operates on a copy; the live {@code evolution} is left untouched.
	 */
	public static void savePortableEModelEvolution(EModelEvolution evolution, String fileNameURI) throws IOException {
		EModelEvolution portable = org.eclipse.emf.ecore.util.EcoreUtil.copy(evolution);
		for (com.humanfactor.emf.emodel.EPackageEvolution packageEvolution : portable.getPackageEvolutions()) {
			for (com.humanfactor.emf.emodel.DynamicEPackageDescriptor descriptor : packageEvolution
					.getDynamicEPackageDescriptors()) {
				descriptor.setEcoreFileURI(toPortableURI(descriptor.getEcoreFileURI(), descriptor.getProjectName()));
			}
			for (com.humanfactor.emf.emodel.GeneratedEPackageDescriptor descriptor : packageEvolution
					.getGeneratedEPackageDescriptors()) {
				descriptor.setGenModelURI(toPortableURI(descriptor.getGenModelURI(), descriptor.getProjectName()));
			}
		}
		recordMigratorClassNames(portable);
		saveEModelEvolution(portable, fileNameURI);
	}

	/**
	 * Records each step's migrator implementation class in the {@code .evolution} so a runtime that
	 * reads the resource can wire the migrators by name — {@code Class.forName} — instead of scanning
	 * the classpath for them. The class comes from the wired {@code IMigrator.Registry}, keyed by the
	 * source model's nsURI (the same key the upgrade path uses). Only fills a blank; a class name that
	 * cannot be found is left blank (the reader then falls back to a scan).
	 */
	private static void recordMigratorClassNames(EModelEvolution evolution) {
		for (com.humanfactor.emf.emodel.EModel model : evolution.getModels()) {
			com.humanfactor.emf.emodel.Migrator migrator = model.getMigrator();
			if (migrator == null || (migrator.getMigratorClassName() != null
					&& !migrator.getMigratorClassName().isEmpty())) {
				continue;
			}
			com.humanfactor.emf.emodel.VersionedEPackageDescriptor root = model.getRootEPackage();
			if (root == null) {
				continue;
			}
			com.humanfactor.emf.emodel.registry.IMigrator wired =
					com.humanfactor.emf.emodel.registry.IMigrator.Registry.INSTANCE.getMigrator(root.getNsURI());
			if (wired != null) {
				migrator.setMigratorClassName(wired.getClass().getName());
			}
		}
	}

	/**
	 * Rewrites a machine-specific descriptor URI to a portable {@code platform:/plugin/<project>/…}
	 * form. Already-portable ({@code platform:/…}) or unrecognized URIs are returned unchanged, so it
	 * never corrupts a URI it does not understand.
	 */
	static URI toPortableURI(URI uri, String projectName) {
		if (uri == null) {
			return null;
		}
		String text = uri.toString();
		if (text.startsWith("platform:/")) {
			return uri;
		}
		// The path inside the project is the jar-internal path (after "!/") or the "/model/…" tail.
		String inProject;
		int bang = text.indexOf("!/");
		if (bang >= 0) {
			inProject = text.substring(bang + 2);
		} else {
			int model = text.indexOf("/model/");
			if (model < 0) {
				return uri;
			}
			inProject = text.substring(model + 1);
		}
		if (projectName == null || projectName.trim().isEmpty()) {
			return URI.createURI(inProject);
		}
		return URI.createURI("platform:/plugin/" + projectName + "/" + inProject);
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
