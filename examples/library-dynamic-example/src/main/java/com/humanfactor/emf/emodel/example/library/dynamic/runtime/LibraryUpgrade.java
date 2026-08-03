package com.humanfactor.emf.emodel.example.library.dynamic.runtime;

import java.util.regex.Pattern;

import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.RootXMLContentHandlerImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.evolutionbuilder.EModelEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.emodel.upgrade.contenthandler.NamespaceVersionExtractorContentHandler;
import com.humanfactor.emf.emodel.upgrade.contenthandler.SingleAttributeVersionExtractorContentHandler;
import com.humanfactor.emf.upgrade.IModelUpgrader;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;

/**
 * The dynamic Library example's upgrade facade — the single seam an application (or CLI) uses. It collapses
 * the all-dynamic standalone bootstrap into a few calls: build the {@link EModelEvolution} from the
 * {@code .ecore} corpus, register every version's package(s) and a generic XMI resource factory in a
 * {@link ResourceSet}, and hand back a wired {@link UpgradingURIConverter} that upgrades an instance of any
 * version to the {@code 2.4.0} tip. The reflective twin of the generated {@code <Model>Upgrade} facade — same
 * shape, no generated Java.
 */
public final class LibraryUpgrade {

	/** nsURI of the tip version every upgrade targets. */
	public static final String TERMINAL_CONTENT_TYPE = "http://www.humanfactor.com/Library/2.4.0";
	/** Instance file extension. */
	public static final String FILE_EXTENSION = "library";

	private static final Pattern NS_PATTERN =
			Pattern.compile("http://www.humanfactor.com/Library/\\d+\\.\\d+\\.\\d+$");

	private final ResourceSet resourceSet;
	private final EModelEvolution evolution;

	/** Bootstraps from the {@code model/} corpus on the classpath. */
	public LibraryUpgrade() {
		this(resolveClasspathModelBaseUrl());
	}

	/**
	 * @param modelBaseUrl a URL ending in {@code /} whose {@code model/} subtree holds the versioned ecores
	 */
	public LibraryUpgrade(String modelBaseUrl) {
		this.resourceSet = new ResourceSetImpl();
		try {
			this.evolution = new EModelEvolutionBuilderFactory(
					new LibraryDynamicEvolutionBuilder(modelBaseUrl)).createEModelEvolution();
		} catch (Exception e) {
			throw new IllegalStateException("Failed to build the Library evolution", e);
		}
		registerPackagesAndFactories();
	}

	public ResourceSet getResourceSet() {
		return resourceSet;
	}

	public EModelEvolution getEvolution() {
		return evolution;
	}

	public String getTerminalContentType() {
		return TERMINAL_CONTENT_TYPE;
	}

	/**
	 * Builds an {@link UpgradingURIConverter} that detects a source instance's version and upgrades it toward
	 * the tip, applying {@code policy} to post-migration validation.
	 */
	public UpgradingURIConverter createConverter(ValidationPolicy policy) {
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(evolution);
		upgrader.setResourceSet(resourceSet);
		if (policy != null) {
			upgrader.setValidationPolicy(policy);
		}
		UpgradingURIConverter converter = new UpgradingURIConverter((IModelUpgrader) upgrader);
		converter.getContentHandlers().add(new NamespaceVersionExtractorContentHandler(null,
				new String[] { FILE_EXTENSION }, RootXMLContentHandlerImpl.XMI_KIND, NS_PATTERN, null,
				"\\d+\\.\\d+\\.\\d+"));
		// 0.5.0 carries its version in an attribute, not the nsURI, so it needs the attribute extractor too.
		converter.getContentHandlers().add(new SingleAttributeVersionExtractorContentHandler(null,
				new String[] { FILE_EXTENSION }, RootXMLContentHandlerImpl.XMI_KIND,
				"http:///www.humanfactor.com/Library", null, "version"));
		return converter;
	}

	private void registerPackagesAndFactories() {
		for (EModel model : evolution.getModels()) {
			for (VersionedEPackageDescriptor descriptor : model.getDependentEPackages()) {
				registerWithSubpackages(descriptor.getEPackage());
			}
			String contentType = model.getResourceDescriptor().getContentType();
			resourceSet.getResourceFactoryRegistry().getContentTypeToFactoryMap()
					.put(contentType, new XMIResourceFactoryImpl());
			Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap()
					.put(contentType, new XMIResourceFactoryImpl());
		}
	}

	private void registerWithSubpackages(EPackage ePackage) {
		if (ePackage == null) {
			return;
		}
		if (ePackage.getNsURI() != null) {
			resourceSet.getPackageRegistry().put(ePackage.getNsURI(), ePackage);
			EPackage.Registry.INSTANCE.put(ePackage.getNsURI(), ePackage);
		}
		for (EPackage sub : ePackage.getESubpackages()) {
			registerWithSubpackages(sub);
		}
	}

	/** Resolves the {@code model/} corpus on the classpath and returns its parent URL (ending in {@code /}). */
	static String resolveClasspathModelBaseUrl() {
		java.net.URL model = LibraryUpgrade.class.getClassLoader().getResource("model");
		if (model == null) {
			throw new IllegalStateException("model/ corpus is not on the classpath");
		}
		String s = model.toString();
		if (s.endsWith("/")) {
			s = s.substring(0, s.length() - 1);
		}
		return s.substring(0, s.length() - "model".length());
	}
}
