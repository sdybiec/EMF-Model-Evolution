package com.humanfactor.emf.emodel.evolutionbuilder.projectmap;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.evolutionbuilder.BaseEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.directory.EPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.plugin.PluginXMLScanningEPackageEvolutionBuilderFactory;

/**
 * A generic, scan-configured {@link BaseEvolutionBuilder} — the runtime twin of a model's generated
 * {@code <Model>EvolutionBuilder}, but parameterized from data the classpath scan already carries (the
 * runtime bundle name, the package id, and the nsURI layout) rather than compiled-in constants. It lets
 * the framework assemble a model's evolution during discovery with no reference to the generated
 * builder. The migrator chain is sourced from the global {@code IMigrator.Registry} (populated by the
 * scan), so the migrator package need not be known either.
 *
 * <p>Assumes the framework's standard nsURI layout, {@code <scheme>://<host>/.../<packageId>/<version>}
 * (the version is the last path segment, the package id the one before it) — the same convention every
 * generated builder encodes. A model with a non-standard layout keeps a declared {@code .evolution}.
 */
public class ScanConfiguredEvolutionBuilder extends BaseEvolutionBuilder {

	private final String projectName;
	private final String packageId;
	private final String nsUriPrefix;
	private final int packageIdSegmentOffset;
	private final int versionSegmentOffset;
	private final String scheme;

	/**
	 * @param projectName the runtime bundle (Bundle-SymbolicName) that ships the model's resources.
	 * @param packageId   the model package id (the second-to-last nsURI segment).
	 * @param sampleNsURI any one version's nsURI, used to derive the segment offsets and version pattern.
	 */
	public ScanConfiguredEvolutionBuilder(String projectName, String packageId, String sampleNsURI) {
		this.projectName = projectName;
		this.packageId = packageId;
		URI uri = URI.createURI(sampleNsURI);
		int segmentCount = uri.segmentCount();
		this.versionSegmentOffset = segmentCount - 1;
		this.packageIdSegmentOffset = segmentCount - 2;
		this.scheme = uri.scheme();
		this.nsUriPrefix = sampleNsURI.substring(0, sampleNsURI.lastIndexOf('/'));
	}

	private final EPackageEvolutionBuilderFactory scanningFactory = new PluginXMLScanningEPackageEvolutionBuilderFactory() {
		@Override
		protected List<String> getProjectNames() {
			List<String> names = new ArrayList<String>();
			names.add(projectName);
			return names;
		}

		@Override
		protected MetadataExtractor getMetadataExtractor(String requestedPackageId) {
			return new URISegmentMetadataExtractor(0, packageIdSegmentOffset, versionSegmentOffset, scheme);
		}
	};

	@Override
	public EPackageEvolutionBuilderFactory getPackageEvolutionBuilderFactory() {
		return scanningFactory;
	}

	@Override
	protected String[] getPackageIds() {
		return new String[] { packageId };
	}

	@Override
	public String getNSURIRegExPattern() {
		return nsUriPrefix + "/\\d+\\.\\d+\\.\\d+$";
	}

	@Override
	public void buildEModels() throws VersionedEPackageException {
		// Registry-sourced migrators: no compile-time knowledge of the migrator package needed.
		buildEModelsFromScan(packageId);
	}

	@Override
	protected String getFileExtension(VersionedEPackageDescriptor descriptor) {
		// The instance-file extension is a consumer concern and is not used by the upgrade pipeline
		// (which keys on the nsURI / content type), so it need not be derived here.
		return null;
	}
}
