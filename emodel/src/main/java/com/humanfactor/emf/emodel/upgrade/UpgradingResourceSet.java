package com.humanfactor.emf.emodel.upgrade;

import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;

import com.humanfactor.emf.upgrade.IModelUpgrader;

/**
 * The main developer entry point for read-through upgrades. A
 * {@code UpgradingResourceSet} behaves like an ordinary EMF
 * {@link org.eclipse.emf.ecore.resource.ResourceSet ResourceSet}, except that
 * every resource it loads is transparently upgraded to a fixed
 * <em>target content type</em> by an {@link UpgradingURIConverter} before the
 * XMI parser sees it.
 *
 * <p>
 * Typical use:
 * </p>
 *
 * <pre>
 * UpgradingResourceSet rs = new UpgradingResourceSet(targetContentType, resolver);
 * Resource r = rs.getResource(uri, true); // loads, upgrading if the file is older
 * EObject root = r.getContents().get(0);  // always the target version
 * </pre>
 *
 * <p>
 * The upgrade itself is registry-driven (see {@link EModelEvolutionModelUpgrader}):
 * the {@link com.humanfactor.emf.emodel.registry.IMigrator.Registry} supplies the
 * step migrators and the
 * {@link com.humanfactor.emf.emodel.EModelEvolution.Registry} supplies the
 * version lineage &mdash; both populated from Eclipse extensions or standalone
 * classpath scanning (Phase&nbsp;2).
 * </p>
 */
public class UpgradingResourceSet extends ResourceSetImpl {

	private final IModelUpgrader upgrader;

	/**
	 * @param targetContentType   the content type every loaded resource is upgraded
	 *                            to.
	 * @param contentTypeResolver resolves the source content type of the bytes being
	 *                            loaded (Phase&nbsp;3 supplies the default strategy).
	 */
	public UpgradingResourceSet(String targetContentType,
			UpgradingURIConverter.ContentTypeResolver contentTypeResolver) {
		this(targetContentType, contentTypeResolver, new EModelEvolutionModelUpgrader());
	}

	public UpgradingResourceSet(String targetContentType,
			UpgradingURIConverter.ContentTypeResolver contentTypeResolver, IModelUpgrader upgrader) {
		this.upgrader = upgrader;
		UpgradingURIConverter converter = new UpgradingURIConverter(upgrader, targetContentType, contentTypeResolver);
		// The pipeline loads the source model with the packages it needs; keep it in
		// its own resource set so read-through never pollutes this one.
		setURIConverter(converter);
	}

	/**
	 * @return the pipeline driving the read-through upgrade, for callers that want
	 *         to inspect {@link IModelUpgrader#getUpgradedFileSize()} or
	 *         {@link IModelUpgrader#getMostRecentContentType()} after a load.
	 */
	public IModelUpgrader getModelUpgrader() {
		return upgrader;
	}
}
