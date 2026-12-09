package com.humanfactor.emf.emodel.evolutionbuilder.projectmap;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.URIConverter;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.RootXMLContentHandlerImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceImpl;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelPlugin;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.evolutionbuilder.EModelEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.evolutionbuilder.IEvolutionBuilder;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.emodel.upgrade.UpgradingResourceSet;
import com.humanfactor.emf.emodel.upgrade.contenthandler.EvolutionVersionExtractorContentHandler;
import com.humanfactor.emf.upgrade.IModelUpgrader;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;
import com.humanfactor.emf.upgrade.VersionIdentifier;
import com.humanfactor.emf.util.projectmap.standalone.EModelRegistrySetup;
import com.humanfactor.emf.util.projectmap.standalone.IPackageDescriptor;
import com.humanfactor.emf.util.projectmap.standalone.IProjectDescriptor;
import com.humanfactor.emf.util.projectmap.standalone.StandaloneProjectMap;

/**
 * One-call consumption of an evolvable model. This collapses the registry/URI-converter wiring an
 * application would otherwise hand-write into a single {@link #install(ResourceSet, IEvolutionBuilder)}
 * call, and offers a global variant that makes a plain {@code ResourceSet} upgrade on load with no
 * per-{@code ResourceSet} wiring at all. It is the single source of truth for that wiring — the
 * generated {@code <Model>Upgrade} facade and the {@code batch-upgrade} configurer delegate here.
 *
 * <p>Two styles, from most explicit to most invisible:
 * <ul>
 * <li><b>Per-ResourceSet</b> &mdash; {@code EModelUpgrades.install(rs, new MyModelEvolutionBuilder())}
 * turns {@code rs} into one whose {@code getResource(oldUri, true)} returns current-version objects.
 * Local, explicit, no global state.</li>
 * <li><b>Global ("it just works")</b> &mdash; {@code EModelUpgrades.installGlobally(new
 * MyModelEvolutionBuilder(), "mymodel")} once at start-up registers a global upgrading resource
 * factory (and the versioned packages) so that a plain {@code new ResourceSetImpl()} upgrades on
 * load. Zero per-{@code ResourceSet} wiring, at the cost of mutating EMF's global registries
 * ({@link Resource.Factory.Registry#INSTANCE}, {@link EPackage.Registry#INSTANCE}).</li>
 * </ul>
 *
 * <p>Version detection is by root nsURI against the evolution's declared descriptors, so it works for
 * a version-free baseline nsURI too. Absent an explicit target, an instance upgrades to the terminal
 * (most recent) version.
 */
public final class EModelUpgrades {

	private EModelUpgrades() {
	}

	private static final Logger logger = LoggerFactory.getLogger(EModelUpgrades.class);

	/** Builds the evolution (every version + migrator) from a model's generated evolution builder. */
	public static EModelEvolution evolution(IEvolutionBuilder builder) throws ModelEvolutionException {
		return new EModelEvolutionBuilderFactory(builder).createEModelEvolution();
	}

	/**
	 * Discovers every scannable model on the classpath and publishes its <em>whole evolution</em> into
	 * the global {@link EModelEvolution.Registry} — assembled by the framework from the runtime scan,
	 * with no reference to any generated {@code <Model>EvolutionBuilder}. After this, a consumer reads a
	 * model's lineage from the registry by a nsURI it already knows and hands it to an
	 * {@link UpgradingResourceSet}.
	 *
	 * <p>This is the read-side counterpart to how the packages and migrator classes are already
	 * scan-populated. In Eclipse the platform populates the evolution registry from the model's
	 * {@code emodel_evolution} extensions, so this only runs the standard bootstrap. A model with a
	 * declared {@code .evolution} (or one already registered) is left untouched; a model whose lineage
	 * cannot be assembled from the scan (a non-standard nsURI layout, or a multi-package model) keeps a
	 * declared {@code .evolution}. Idempotent.
	 */
	public static void registerScannedEvolutions() {
		EModelRegistrySetup.initialize();
		if (EModelPlugin.IS_ECLIPSE_RUNNING) {
			return; // The platform populates EModelEvolution.Registry from the model's extensions.
		}
		StandaloneProjectMap projectMap = new StandaloneProjectMap();
		for (IProjectDescriptor project : projectMap.getProjectDescriptors().values()) {
			String projectName = project.getName();
			if (project.getPackageDescriptors() == null) {
				continue;
			}
			// One representative nsURI per package id whose versions follow the standard layout.
			Map<String, String> sampleNsURIByPackageId = new LinkedHashMap<String, String>();
			for (IPackageDescriptor pkg : project.getPackageDescriptors()) {
				URI nsURI = pkg.getNsURI();
				if (nsURI == null || nsURI.segmentCount() < 2) {
					continue;
				}
				if (!nsURI.segment(nsURI.segmentCount() - 1).matches("\\d+\\.\\d+\\.\\d+")) {
					continue; // not a versioned nsURI — e.g. a framework/EMF package; skip.
				}
				String packageId = nsURI.segment(nsURI.segmentCount() - 2);
				if (!sampleNsURIByPackageId.containsKey(packageId)) {
					sampleNsURIByPackageId.put(packageId, nsURI.toString());
				}
			}
			for (Map.Entry<String, String> entry : sampleNsURIByPackageId.entrySet()) {
				String sampleNsURI = entry.getValue();
				if (EModelEvolution.Registry.INSTANCE.containsKey(sampleNsURI)) {
					continue; // a declared .evolution (or a prior call) already registered this lineage.
				}
				try {
					EModelEvolution evolution = new EModelEvolutionBuilderFactory(
							new ScanConfiguredEvolutionBuilder(projectName, entry.getKey(), sampleNsURI))
									.createEModelEvolution();
					if (!evolution.getModels().isEmpty()) {
						publishEvolution(evolution);
					}
				} catch (Exception e) {
					logger.debug("No scan-derived evolution for package '" + entry.getKey() + "' in '"
							+ projectName + "'; leaving it to a declared .evolution", e);
				}
			}
		}
	}

	// ---------------------------------------------------------------------------------------------
	// Per-ResourceSet install (explicit, no global state)
	// ---------------------------------------------------------------------------------------------

	/**
	 * Wires {@code resourceSet} so its loads upgrade to the terminal version (WARN validation): after
	 * this, {@code resourceSet.getResource(oldUri, true)} returns current-version objects. Returns the
	 * same {@code resourceSet} for chaining.
	 */
	public static ResourceSet install(ResourceSet resourceSet, IEvolutionBuilder builder)
			throws ModelEvolutionException {
		return install(resourceSet, evolution(builder), ValidationPolicy.WARN);
	}

	/** As {@link #install(ResourceSet, IEvolutionBuilder)}, for an already-built evolution + policy. */
	public static ResourceSet install(ResourceSet resourceSet, EModelEvolution evolution, ValidationPolicy policy) {
		return install(resourceSet, evolution, policy, Collections.<String, String>emptyMap());
	}

	/**
	 * As {@link #install(ResourceSet, EModelEvolution, ValidationPolicy)}, threading a Strategy B legacy
	 * bridge: {@code legacyNsUriToVersion} maps each pre-reversion nsURI to the version it now resolves
	 * to, so instances written before an nsURI was re-versioned are still detected and parsed.
	 */
	public static ResourceSet install(ResourceSet resourceSet, EModelEvolution evolution, ValidationPolicy policy,
			Map<String, String> legacyNsUriToVersion) {
		// Standalone: populate the project map (package/resource-factory registries + the dynamic-ecore URI
		// mappings a dynamic model needs to resolve). In Eclipse this reads the platform registry instead.
		EModelRegistrySetup.initialize(resourceSet);
		registerPackages(resourceSet, evolution, legacyNsUriToVersion);
		resourceSet.setURIConverter(converter(resourceSet, evolution, policy, legacyNsUriToVersion));
		publishEvolution(evolution);
		return resourceSet;
	}

	/**
	 * Publishes {@code evolution} into the global {@link EModelEvolution.Registry} under each version's
	 * root nsURI, so once a model has been wired here a consumer can rediscover its whole lineage from
	 * the registry by a nsURI it already knows — with no reference to the generated builder. An entry the
	 * Eclipse runtime (or a declared {@code .evolution}) already registered wins and is left untouched.
	 */
	public static void publishEvolution(EModelEvolution evolution) {
		for (EModel model : evolution.getModels()) {
			String nsURI = (model.getRootEPackage() != null) ? model.getRootEPackage().getNsURI() : null;
			if (nsURI != null && !EModelEvolution.Registry.INSTANCE.containsKey(nsURI)) {
				EModelEvolution.Registry.INSTANCE.put(nsURI, evolution);
			}
		}
	}

	/** Registers every version's package + resource factory on {@code resourceSet} and the global registry. */
	public static void registerPackages(ResourceSet resourceSet, EModelEvolution evolution) {
		registerPackages(resourceSet, evolution, Collections.<String, String>emptyMap());
	}

	/** As {@link #registerPackages(ResourceSet, EModelEvolution)}, plus the Strategy B legacy aliases. */
	public static void registerPackages(ResourceSet resourceSet, EModelEvolution evolution,
			Map<String, String> legacyNsUriToVersion) {
		for (EModel model : evolution.getModels()) {
			for (VersionedEPackageDescriptor descriptor : model.getDependentEPackages()) {
				resourceSet.getPackageRegistry().put(descriptor.getNsURI(), descriptor);
			}
			ResourceDescriptor rd = model.getResourceDescriptor();
			resourceSet.getResourceFactoryRegistry().getContentTypeToFactoryMap()
					.put(rd.getContentType(), rd.getFactoryDescriptor());
			// Throwaway ResourceSets deep in the migration pipeline fall back to the global registry,
			// which nothing else populates in standalone mode.
			Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap()
					.put(rd.getContentType(), rd.getFactoryDescriptor());
		}
		for (Map.Entry<String, String> alias : legacyNsUriToVersion.entrySet()) {
			EModel model = modelForVersion(evolution, alias.getValue());
			if (model != null) {
				resourceSet.getPackageRegistry().put(alias.getKey(), model.getRootEPackage());
			}
		}
		// So getResource(oldUri, true) can resolve a factory for the model file by extension even before its
		// (old) content type is known — the upgrading URIConverter rewrites the stream to the terminal
		// version, which a stock XMI reader then parses against the registered packages. Apps that ship a
		// generated resource factory can register it themselves; this only fills an empty default.
		if (!resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap()
				.containsKey(Resource.Factory.Registry.DEFAULT_EXTENSION)) {
			resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap()
					.put(Resource.Factory.Registry.DEFAULT_EXTENSION, new XMIResourceFactoryImpl());
		}
	}

	/**
	 * The framework's all-in-one {@link UpgradingResourceSet} for the model, ready to use: build the
	 * evolution from the generated builder, then {@code getResource(oldUri, true)} upgrades an older
	 * instance to the most recent version on load. The generated {@code <Model>Upgrade} facade's
	 * {@code upgradingResourceSet()} returns exactly this.
	 */
	public static UpgradingResourceSet upgradingResourceSet(IEvolutionBuilder builder) throws ModelEvolutionException {
		return upgradingResourceSet(evolution(builder));
	}

	/** As {@link #upgradingResourceSet(IEvolutionBuilder)}, for an already-built evolution. */
	public static UpgradingResourceSet upgradingResourceSet(EModelEvolution evolution) {
		// The builder-derived evolution has already scan-resolved its (dynamic) packages, so the
		// self-wiring resource set needs no further bootstrap: construct + init and it is ready.
		UpgradingResourceSet resourceSet = new UpgradingResourceSet(evolution);
		resourceSet.init();
		publishEvolution(evolution);
		return resourceSet;
	}

	/** The upgrading converter for {@code resourceSet}: detects a resource's version by root nsURI. */
	public static UpgradingURIConverter converter(ResourceSet resourceSet, EModelEvolution evolution,
			ValidationPolicy policy) {
		return converter(resourceSet, evolution, policy, Collections.<String, String>emptyMap());
	}

	/** As {@link #converter(ResourceSet, EModelEvolution, ValidationPolicy)}, plus the legacy nsURI aliases. */
	public static UpgradingURIConverter converter(ResourceSet resourceSet, EModelEvolution evolution,
			ValidationPolicy policy, Map<String, String> legacyNsUriToVersion) {
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(evolution);
		upgrader.setResourceSet(resourceSet);
		upgrader.setValidationPolicy(policy);
		UpgradingURIConverter converter = new UpgradingURIConverter((IModelUpgrader) upgrader);
		Map<String, VersionIdentifier> byNsUri = new LinkedHashMap<String, VersionIdentifier>();
		for (EModel model : evolution.getModels()) {
			byNsUri.put(model.getRootEPackage().getNsURI(), model.getVersionId());
		}
		for (Map.Entry<String, String> alias : legacyNsUriToVersion.entrySet()) {
			EModel model = modelForVersion(evolution, alias.getValue());
			if (model != null) {
				byNsUri.put(alias.getKey(), model.getVersionId());
			}
		}
		// null extensions => applies to any file (RootXMLContentHandlerImpl.canHandle short-circuits true);
		// the real gate is the nsURI map, so no file extension is needed here.
		converter.getContentHandlers().add(new EvolutionVersionExtractorContentHandler(null, null,
				RootXMLContentHandlerImpl.XMI_KIND, byNsUri, null));
		return converter;
	}

	/** The content type every instance upgrades to (the terminal / most-recent version). */
	public static String targetContentType(EModelEvolution evolution) {
		return terminal(evolution).getResourceDescriptor().getContentType();
	}

	// ---------------------------------------------------------------------------------------------
	// Global install ("it just works" — a plain ResourceSet upgrades on load)
	// ---------------------------------------------------------------------------------------------

	/**
	 * Registers a global upgrading resource factory (and the versioned packages) so a plain
	 * {@code new ResourceSetImpl().getResource(oldUri, true)} upgrades to the terminal version with no
	 * per-{@code ResourceSet} wiring. Call once at start-up. {@code fileExtensions} are the model's
	 * instance-file extensions the factory is keyed under (e.g. {@code "mymodel"}). WARN validation.
	 *
	 * <p>Mutates EMF's global {@link Resource.Factory.Registry#INSTANCE} and {@link EPackage.Registry#INSTANCE}
	 * — convenient for an application entry point, but global state to be aware of in tests and libraries.
	 */
	public static void installGlobally(IEvolutionBuilder builder, String... fileExtensions)
			throws ModelEvolutionException {
		installGlobally(evolution(builder), ValidationPolicy.WARN, fileExtensions);
	}

	/** As {@link #installGlobally(IEvolutionBuilder, String...)}, for an already-built evolution + policy. */
	public static void installGlobally(EModelEvolution evolution, ValidationPolicy policy, String... fileExtensions) {
		for (EModel model : evolution.getModels()) {
			for (VersionedEPackageDescriptor descriptor : model.getDependentEPackages()) {
				EPackage.Registry.INSTANCE.put(descriptor.getNsURI(), descriptor);
			}
			ResourceDescriptor rd = model.getResourceDescriptor();
			Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap()
					.put(rd.getContentType(), rd.getFactoryDescriptor());
		}
		Resource.Factory factory = new UpgradingResourceFactory(evolution, policy);
		for (String extension : fileExtensions) {
			Resource.Factory.Registry.INSTANCE.getExtensionToFactoryMap().put(extension, factory);
		}
		publishEvolution(evolution);
	}

	// ---------------------------------------------------------------------------------------------
	// Internals
	// ---------------------------------------------------------------------------------------------

	/**
	 * The terminal EModel — the newest version in the lineage.
	 *
	 * @throws IllegalStateException if the evolution has no versions, which is what an evolution builder whose
	 *         scan found none of the model's packages returns
	 */
	private static EModel terminal(EModelEvolution evolution) {
		EModel terminal = null;
		for (EModel model : evolution.getModels()) {
			if (terminal == null || model.getVersionId().compareTo(terminal.getVersionId()) > 0) {
				terminal = model;
			}
		}
		if (terminal == null) {
			throw new IllegalStateException("The evolution has no versions, so there is nothing to upgrade to. If"
					+ " its builder scans plugin.xml, check that the model's plugin.xml, with a dynamic_package or"
					+ " generated_package for each version, and its .ecore files are on the runtime classpath");
		}
		return terminal;
	}

	/** The EModel whose version equals {@code versionString}, or null if none. */
	private static EModel modelForVersion(EModelEvolution evolution, String versionString) {
		for (EModel model : evolution.getModels()) {
			if (model.getVersionId().toString().equals(versionString)) {
				return model;
			}
		}
		return null;
	}

	/**
	 * A global resource factory whose resources upgrade on load: each load rewrites the source stream to
	 * the terminal version through a fully-wired (internal) ResourceSet, then parses that upgraded stream
	 * into the caller's resource. The caller's ResourceSet needs no wiring — the terminal package is
	 * resolved via the global {@link EPackage.Registry#INSTANCE} populated by {@link #installGlobally}.
	 */
	private static final class UpgradingResourceFactory implements Resource.Factory {

		private final EModelEvolution evolution;
		private final ValidationPolicy policy;
		private ResourceSet wired;

		UpgradingResourceFactory(EModelEvolution evolution, ValidationPolicy policy) {
			this.evolution = evolution;
			this.policy = policy;
		}

		/** The lazily-built, fully-wired ResourceSet whose UpgradingURIConverter drives the migration. */
		private synchronized URIConverter upgradingConverter() {
			if (wired == null) {
				wired = install(new ResourceSetImpl(), evolution, policy);
			}
			return wired.getURIConverter();
		}

		public Resource createResource(URI uri) {
			return new XMIResourceImpl(uri) {
				@Override
				public void load(Map<?, ?> options) throws IOException {
					if (isLoaded) {
						return;
					}
					InputStream upgraded = upgradingConverter().createInputStream(getURI(),
							new HashMap<Object, Object>());
					try {
						load(upgraded, options);
					} finally {
						upgraded.close();
					}
				}
			};
		}
	}
}
