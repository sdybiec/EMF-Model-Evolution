package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.util.List;
import java.util.regex.Pattern;

import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.Resource.Factory;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.RootXMLContentHandlerImpl;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.manager.test.util.TestModelUtil;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.emodel.upgrade.contenthandler.NamespaceVersionExtractorContentHandler;
import com.humanfactor.emf.upgrade.BatchUpgradeConfigurer;
import com.humanfactor.emf.upgrade.IModelUpgrader;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;
import com.humanfactor.emf.util.projectmap.standalone.EModelRegistrySetup;

/**
 * The Library corpus's implementation of {@link BatchUpgradeConfigurer} — the application-provided
 * hook {@link com.humanfactor.emf.upgrade.BatchUpgradeCli} loads by name to run a batch upgrade of
 * Library instances to the terminal {@code 2.4.0} version.
 *
 * <p>It reproduces, self-contained, the same standalone bootstrap the acceptance test's
 * {@code setUp} does: a classpath scan ({@link EModelRegistrySetup#initialize(ResourceSet)}) that
 * populates the package/resource-factory registries, assembly of the {@link EModelEvolution} via
 * {@link TestModelUtil#createLibraryEModelEvolution()}, registration of each version's dependent
 * packages and resource factory, and construction of an {@link UpgradingURIConverter} over an
 * {@link EModelEvolutionModelUpgrader} with the namespace version content-handler. This is exactly
 * what a real application would write once to make its evolution batch-upgradable.
 *
 * <p>Has a public no-argument constructor so the CLI can instantiate it reflectively.
 */
public class LibraryBatchUpgradeConfigurer implements BatchUpgradeConfigurer {

	/** The terminal Library version every instance is upgraded to. */
	private static final VersionIdentifier TARGET_VERSION = version(2, 4, 0);

	private final ResourceSet resourceSet = new ResourceSetImpl();
	private final EModelEvolution eModelEvolution;
	private final String targetContentType;

	public LibraryBatchUpgradeConfigurer() throws Exception {
		// Same standalone bootstrap as ModelVersionUpgradeTest.setUp(): one classpath scan
		// populates the registries and registers the compiled generated EPackages.
		EModelRegistrySetup.initialize(resourceSet);
		this.eModelEvolution = TestModelUtil.createLibraryEModelEvolution();

		for (EModel model : eModelEvolution.getModels()) {
			for (VersionedEPackageDescriptor descriptor : model.getDependentEPackages()) {
				resourceSet.getPackageRegistry().put(descriptor.getNsURI(), descriptor);
			}
			ResourceDescriptor resourceDescriptor = model.getResourceDescriptor();
			Factory.Descriptor factoryDescriptor = resourceDescriptor.getFactoryDescriptor();
			resourceSet.getResourceFactoryRegistry().getContentTypeToFactoryMap()
					.put(resourceDescriptor.getContentType(), factoryDescriptor);
			// Throwaway ResourceSets deep in the migration pipeline fall back to the global
			// registry, which nothing populates in standalone mode.
			Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap()
					.put(resourceDescriptor.getContentType(), factoryDescriptor);
		}

		EModel targetModel = eModelEvolution.findEModel(TARGET_VERSION);
		if (targetModel == null) {
			throw new IllegalStateException("No EModel for target version " + TARGET_VERSION);
		}
		this.targetContentType = targetModel.getResourceDescriptor().getContentType();
	}

	public UpgradingURIConverter createConverter(ValidationPolicy policy) {
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(eModelEvolution);
		upgrader.setResourceSet(resourceSet);
		upgrader.setValidationPolicy(policy);

		UpgradingURIConverter converter = new UpgradingURIConverter((IModelUpgrader) upgrader);
		Pattern namespacePattern = Pattern.compile("http://www.humanfactor.com/Library/\\d+\\.\\d+\\.\\d+$");
		converter.getContentHandlers().add(new NamespaceVersionExtractorContentHandler(null,
				new String[] { "library" }, RootXMLContentHandlerImpl.XMI_KIND, namespacePattern, null,
				"\\d+\\.\\d+\\.\\d+"));
		return converter;
	}

	public String getTargetContentType() {
		return targetContentType;
	}

	public String getFileExtension() {
		return "library";
	}

	/** Exposes the resource set so a test can serialize source instances into the same registry. */
	public ResourceSet getResourceSet() {
		return resourceSet;
	}

	private static VersionIdentifier version(int major, int minor, int micro) {
		try {
			return new VersionIdentifier(major, minor, micro);
		} catch (VersionException e) {
			throw new IllegalStateException("Invalid target version", e);
		}
	}
}
