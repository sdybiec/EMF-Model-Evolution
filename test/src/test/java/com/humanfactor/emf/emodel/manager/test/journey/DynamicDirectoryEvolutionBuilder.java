package com.humanfactor.emf.emodel.manager.test.journey;

import java.nio.file.Path;

import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.evolutionbuilder.BaseEvolutionBuilder;
import com.humanfactor.emf.emodel.evolutionbuilder.ModelDirectoryEPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.directory.EPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.BaseMetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * A reusable {@link BaseEvolutionBuilder} for the developer-journey harness: it sources a single-package
 * dynamic model's versions straight from a generated <b>model directory</b> (every {@code <ecoreFileName>}
 * found under {@code <modelResources>/model/}) and links the migrator chain by scanning the compiled
 * <b>migrator package</b>. It is the same scan-derived shape the generated {@code <Model>EvolutionBuilder}
 * uses, but with a filesystem model directory in place of the {@code plugin.xml} classpath scan — so it works
 * against a freshly generated temp project that isn't on {@code java.class.path}.
 *
 * <p>Versions are keyed off each ecore's <b>actual nsURI</b> (loaded via {@link BaseMetadataExtractor#getNsURI})
 * rather than fixed filesystem segment offsets, so it is independent of where on disk the project sits.
 */
final class DynamicDirectoryEvolutionBuilder extends BaseEvolutionBuilder {

	private final EPackageEvolutionBuilderFactory factory;
	private final String packageId;
	private final String migratorPackage;
	private final String nsUriRegExPattern;
	private final String fileExtension;

	/**
	 * @param modelResources    the project's {@code src/main/resources} (or {@code model/src/main/resources})
	 *                          directory — the ecores live under its {@code model/} subtree
	 * @param ecoreFileName     the per-version ecore file name to collect, e.g. {@code widget.ecore}
	 * @param packageId         the framework packageId (the nsURI's second-to-last segment), e.g. {@code Widget}
	 * @param migratorPackage   the compiled migrator package to scan, e.g. {@code com.example.journey.migrator}
	 * @param nsUriRegExPattern the model's nsURI pattern, e.g. {@code http://example.com/Widget/\d+\.\d+\.\d+$}
	 * @param fileExtension     the instance-file extension, e.g. {@code widget}
	 */
	DynamicDirectoryEvolutionBuilder(Path modelResources, final String ecoreFileName, String packageId,
			String migratorPackage, String nsUriRegExPattern, String fileExtension) {
		this.packageId = packageId;
		this.migratorPackage = migratorPackage;
		this.nsUriRegExPattern = nsUriRegExPattern;
		this.fileExtension = fileExtension;
		// getModelDirectory() appends "model/" to this base, yielding <resources>/model/ where the generated
		// ecores live under <host>/<Model>/<version>/<ecoreFileName>.
		String base = modelResources.toUri().toString();
		final String pluginBaseUrl = base.endsWith("/") ? base : base + "/";
		this.factory = new ModelDirectoryEPackageEvolutionBuilderFactory() {
			@Override
			protected String[] getEcoreFileNames(String pkgId) {
				return new String[] { ecoreFileName };
			}

			@Override
			protected String[] getGenModelFileNames(String pkgId) {
				return new String[0];
			}

			@Override
			protected MetadataExtractor getMetadataExtractor() {
				return new NsUriMetadataExtractor();
			}

			@Override
			protected String getModelPluginSymbolicName() {
				return "journey.model"; // unused standalone (the file URL below is authoritative)
			}

			@Override
			protected String getPluginBaseURL() {
				return pluginBaseUrl;
			}
		};
	}

	@Override
	public EPackageEvolutionBuilderFactory getPackageEvolutionBuilderFactory() {
		return factory;
	}

	@Override
	protected String[] getPackageIds() {
		return new String[] { packageId };
	}

	@Override
	public String getNSURIRegExPattern() {
		return nsUriRegExPattern;
	}

	@Override
	public void buildEModels() throws VersionedEPackageException {
		buildEModelsFromScan(packageId, migratorPackage);
	}

	@Override
	protected String getFileExtension(VersionedEPackageDescriptor descriptor) {
		return fileExtension;
	}

	/**
	 * Reads a versioned model's metadata straight from the ecore's own nsURI. For
	 * {@code http://example.com/Widget/1.0.0} the packageId is the second-to-last segment ({@code Widget}),
	 * the version the last ({@code 1.0.0}), and the scheme+host {@code http://example.com} — so it is
	 * independent of where on disk the ecore happens to sit.
	 */
	static final class NsUriMetadataExtractor extends BaseMetadataExtractor {

		@Override
		public VersionIdentifier extractVersion(URI ecoreFileURI) throws EPackageEvolutionFactoryException {
			URI ns = URI.createURI(getNsURI(ecoreFileURI));
			try {
				return new VersionIdentifier(ns.segment(ns.segmentCount() - 1));
			} catch (VersionException e) {
				throw new EPackageEvolutionFactoryException(e);
			}
		}

		@Override
		public String extractPackageId(URI ecoreFileURI) throws EPackageEvolutionFactoryException {
			URI ns = URI.createURI(getNsURI(ecoreFileURI));
			return ns.segment(ns.segmentCount() - 2);
		}

		@Override
		public String extractNsURISchemeAndHostName(URI ecoreFileURI) throws EPackageEvolutionFactoryException {
			URI ns = URI.createURI(getNsURI(ecoreFileURI));
			return ns.scheme() + "://" + ns.host();
		}
	}
}
