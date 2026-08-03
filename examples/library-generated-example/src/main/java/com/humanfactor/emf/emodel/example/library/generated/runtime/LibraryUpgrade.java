package com.humanfactor.emf.emodel.example.library.generated.runtime;

import java.util.regex.Pattern;

import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.RootXMLContentHandlerImpl;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.evolutionbuilder.EModelEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.emodel.upgrade.contenthandler.NamespaceVersionExtractorContentHandler;
import com.humanfactor.emf.emodel.upgrade.contenthandler.SingleAttributeVersionExtractorContentHandler;
import com.humanfactor.emf.util.projectmap.standalone.EModelRegistrySetup;
import com.humanfactor.emf.upgrade.IModelUpgrader;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;

/**
 * The generated Library example's upgrade facade — the single seam an application (or CLI) uses. It performs
 * the same standalone bootstrap the corpus test does: a classpath scan ({@link EModelRegistrySetup}) that
 * registers the generated packages and their resource factories from the {@code test.model} bundles'
 * {@code plugin.xml}, assembly of the {@link EModelEvolution} via {@link LibraryGeneratedEvolutionBuilder},
 * registration of each version's dependent packages, and a wired {@link UpgradingURIConverter} that upgrades
 * an instance of any version to the {@code 2.4.0} tip with the <b>type-safe</b> copier series.
 *
 * <p>The reflective twin of this — same lineage, same scenarios — is the dynamic example's {@code
 * LibraryUpgrade}. This one uses the generated Java the genmodels produce; that one uses {@code .ecore} only.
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

	public LibraryUpgrade() {
		this.resourceSet = new ResourceSetImpl();
		// Standalone classpath scan: registers the generated packages + resource factories from the
		// test.model bundles' plugin.xml (the same contributions Eclipse would read).
		EModelRegistrySetup.initialize(resourceSet);
		try {
			this.evolution = new EModelEvolutionBuilderFactory(
					new LibraryGeneratedEvolutionBuilder()).createEModelEvolution();
		} catch (Exception e) {
			throw new IllegalStateException("Failed to build the Library evolution", e);
		}
		// Register each version's dependent package descriptors + its resource factory, so the pipeline can
		// read/write every format (mirrors the corpus ModelVersionUpgradeTest.setUp()).
		for (EModel model : evolution.getModels()) {
			for (VersionedEPackageDescriptor descriptor : model.getDependentEPackages()) {
				resourceSet.getPackageRegistry().put(descriptor.getNsURI(), descriptor);
			}
			ResourceDescriptor resourceDescriptor = model.getResourceDescriptor();
			Resource.Factory.Descriptor factoryDescriptor = resourceDescriptor.getFactoryDescriptor();
			if (factoryDescriptor != null) {
				resourceSet.getResourceFactoryRegistry().getContentTypeToFactoryMap()
						.put(resourceDescriptor.getContentType(), factoryDescriptor);
				Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap()
						.put(resourceDescriptor.getContentType(), factoryDescriptor);
			}
		}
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
}
