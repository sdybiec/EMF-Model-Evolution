package com.humanfactor.emf.emodel.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.ContentHandler;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.URIConverter;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.impl.RootXMLContentHandlerImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.humanfactor.emf.emodel.ContentHandlerDescriptor;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.FixedContentHandlerDescriptor;
import com.humanfactor.emf.emodel.OptionKey;
import com.humanfactor.emf.emodel.PatternContentHandlerDescriptor;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.ResourceType;
import com.humanfactor.emf.emodel.SerializationOption;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;

public class EModelEvolutionUtil {

	private static final Logger LOGGER = LoggerFactory.getLogger(EModelEvolutionUtil.class);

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
		Resource resource = resourceSet.createResource(toResourceURI(fileNameURI), EModelPackage.eNS_URI);
		resource.getContents().add(evolution);
		// Save as UTF-8. Without an explicit encoding option EMF writes the XMI declaration as
		// encoding="ASCII" (its default), escaping any non-ASCII to numeric character references and
		// mislabeling the committed .evolution — UTF-8 keeps it human-readable and consistent with the rest
		// of the project (which pins UTF-8 via .settings/org.eclipse.core.resources.prefs).
		Map<Object, Object> options = new HashMap<Object, Object>();
		options.put(org.eclipse.emf.ecore.xmi.XMLResource.OPTION_ENCODING, "UTF-8");
		resource.save(options);
	}

	/**
	 * Converts a save/load target — which may be either an EMF resource URI (a {@code file:},
	 * {@code platform:}, {@code archive:}, {@code jar:} or {@code http:} URI, as {@code
	 * ResourceEvolutionSource} passes) or a plain OS filesystem path (as the Write-Evolution / reemit path
	 * passes) — into a proper EMF {@link URI}. A filesystem path is routed through
	 * {@link URI#createFileURI}: this covers a POSIX path (which {@link URI#createURI} leaves scheme-less)
	 * and, critically, a Windows path whose leading drive letter {@code URI.createURI} would misread as a
	 * one-character scheme (e.g. {@code C:\…} → a bogus protocol {@code c}, failing the save on Windows). A
	 * genuine multi-character-scheme URI is used unchanged.
	 */
	static URI toResourceURI(String fileNameURI) {
		URI uri = URI.createURI(fileNameURI);
		if (uri.scheme() == null || uri.scheme().length() == 1) {
			return URI.createFileURI(fileNameURI);
		}
		return uri;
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
	 * Re-emits {@code built} (a freshly-scanned evolution) to {@code fileNameURI} <b>without losing the
	 * developer's hand-authored persistence settings</b>. The scan owns the structure (packages, versions,
	 * migrators); the developer owns each version's {@link ResourceDescriptor} serialization behavior —
	 * {@code serializationOptions}, {@code factoryDescriptor}, {@code extension} — which the scan cannot
	 * derive and a blind overwrite would discard. When {@code fileNameURI} already exists, this:
	 * <ol>
	 * <li>writes a byte-for-byte {@code <file>.bak} safety net;</li>
	 * <li>reads the existing evolution and merges its hand-authored ResourceDescriptor fields onto
	 * {@code built}, matched by each version's root nsURI (a new version keeps the scan defaults; a
	 * removed version drops out — structure follows the scan);</li>
	 * </ol>
	 * then saves with portable URIs ({@link #savePortableEModelEvolution}). If the existing file cannot be
	 * read, the {@code .bak} still preserves it and the re-emit proceeds from the scan.
	 */
	public static void reemitPortableEModelEvolution(EModelEvolution built, String fileNameURI) throws IOException {
		URI target = toResourceURI(fileNameURI);
		URIConverter uriConverter = createResourceSet().getURIConverter();
		if (uriConverter.exists(target, null)) {
			backupExisting(uriConverter, target);
			try {
				mergeResourceDescriptors(built, loadEModelEvolution(fileNameURI));
			} catch (Exception e) {
				LOGGER.warn("Could not read the existing evolution '{}' to preserve its ResourceDescriptors; "
						+ "the .bak backup retains it. Re-emitting from the scan.", fileNameURI, e);
			}
		}
		savePortableEModelEvolution(built, fileNameURI);
	}

	/** Copies {@code target} to {@code target + ".bak"} byte-for-byte, so a re-emit is always recoverable. */
	private static void backupExisting(URIConverter uriConverter, URI target) throws IOException {
		URI backup = URI.createURI(target.toString() + ".bak");
		try (InputStream in = uriConverter.createInputStream(target, null);
				OutputStream out = uriConverter.createOutputStream(backup, null)) {
			byte[] buffer = new byte[8192];
			int read;
			while ((read = in.read(buffer)) != -1) {
				out.write(buffer, 0, read);
			}
		}
	}

	/**
	 * Merges the hand-authored {@link ResourceDescriptor} fields ({@code serializationOptions},
	 * {@code factoryDescriptor}, {@code extension}) from {@code existing} onto {@code built}, matched by
	 * each version's root nsURI. Serialization options are group-copied together with the
	 * {@link OptionKey}s they reference — those keys are then re-homed into {@code built.getOptionKeys()}
	 * — so the copied options never dangle into the discarded prior resource.
	 */
	public static void mergeResourceDescriptors(EModelEvolution built, EModelEvolution existing) {
		Map<String, ResourceDescriptor> priorByNsUri = new HashMap<String, ResourceDescriptor>();
		for (EModel model : existing.getModels()) {
			String nsUri = rootNsUri(model);
			if (nsUri != null && model.getResourceDescriptor() != null) {
				priorByNsUri.put(nsUri, model.getResourceDescriptor());
			}
		}
		if (priorByNsUri.isEmpty()) {
			return;
		}

		// Group-copy every hand-authored option AND the keys it references in one pass, so each copied
		// option points at a copied key rather than a key in the (about-to-be-discarded) prior resource.
		EcoreUtil.Copier copier = new EcoreUtil.Copier();
		Set<EObject> toCopy = new LinkedHashSet<EObject>();
		for (EModel model : built.getModels()) {
			ResourceDescriptor prior = priorByNsUri.get(rootNsUri(model));
			if (prior == null) {
				continue;
			}
			for (SerializationOption option : prior.getSerializationOptions()) {
				toCopy.add(option);
				if (option.getKey() != null) {
					toCopy.add(option.getKey());
				}
			}
		}
		copier.copyAll(toCopy);
		copier.copyReferences();

		Set<OptionKey> keysToHome = new LinkedHashSet<OptionKey>();
		for (EModel model : built.getModels()) {
			ResourceDescriptor prior = priorByNsUri.get(rootNsUri(model));
			ResourceDescriptor current = model.getResourceDescriptor();
			if (prior == null || current == null) {
				continue;
			}
			if (!prior.getSerializationOptions().isEmpty()) {
				current.getSerializationOptions().clear();
				for (SerializationOption option : prior.getSerializationOptions()) {
					SerializationOption optionCopy = (SerializationOption) copier.get(option);
					if (optionCopy != null) {
						current.getSerializationOptions().add(optionCopy);
						if (optionCopy.getKey() != null) {
							keysToHome.add(optionCopy.getKey());
						}
					}
				}
			}
			if (prior.isSetFactoryDescriptor() && prior.getFactoryDescriptor() != null) {
				current.setFactoryDescriptor(prior.getFactoryDescriptor());
			}
			if (prior.getExtension() != null && !prior.getExtension().isEmpty()) {
				current.setExtension(prior.getExtension());
			}
		}
		for (OptionKey key : keysToHome) {
			if (!built.getOptionKeys().contains(key)) {
				built.getOptionKeys().add(key);
			}
		}
	}

	/** A version's identity: its root package nsURI, falling back to the resource descriptor's content
	 *  type (which the scan sets to the same nsURI) when the root package is not resolvable. */
	private static String rootNsUri(EModel model) {
		VersionedEPackageDescriptor root = model.getRootEPackage();
		if (root != null && root.getNsURI() != null && !root.getNsURI().isEmpty()) {
			return root.getNsURI();
		}
		ResourceDescriptor descriptor = model.getResourceDescriptor();
		return descriptor == null ? null : descriptor.getContentType();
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
		URI fileURI = toResourceURI(fileNameURI);
		Resource resource = resourceSet.createResource(fileURI, EModelPackage.eNS_URI);
		resource.load(null);
		// Resource resource = resourceSet.getResource(fileURI, true);
		EModelEvolution evolution = (EModelEvolution) resource.getContents().get(0);
		return evolution;
	}
}
