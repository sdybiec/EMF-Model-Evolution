package com.humanfactor.emf.emodel.upgrade;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ExtensibleURIConverterImpl;

import com.humanfactor.emf.upgrade.IModelUpgrader;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.ResourceLoadException;

/**
 * A {@link org.eclipse.emf.ecore.resource.URIConverter URIConverter} that
 * upgrades a model transparently as it is read. When a resource is loaded, this
 * converter opens the underlying bytes, asks its {@link ContentTypeResolver} for
 * the source content type, and &mdash; if that version is older than the target
 * &mdash; streams the bytes through the {@link IModelUpgrader} pipeline so the
 * {@code Resource} parser only ever sees the <em>target</em> version.
 *
 * <p>
 * This is the "read-through, forward-only" upgrade contract: nothing is written
 * back to the source; the in-memory model is always the target version, and a
 * later {@code save} therefore persists in the target format.
 * </p>
 *
 * <p>
 * <b>Content-type detection</b> is intentionally pluggable via
 * {@link ContentTypeResolver}. Robust byte-sniffing detection (matching a root
 * nsURI to a registered content type) is the subject of Phase&nbsp;3; until then
 * callers supply a resolver, or rely on EMF's own content description.
 * </p>
 */
public class UpgradingURIConverter extends ExtensibleURIConverterImpl {

	/** Resolves the source content type of the bytes behind a URI. */
	public interface ContentTypeResolver {
		/**
		 * @return the source content type for {@code uri}, or {@code null} if it cannot
		 *         be determined (in which case no upgrade is attempted).
		 */
		String resolveContentType(URI uri, Map<?, ?> options) throws IOException;
	}

	private final IModelUpgrader upgrader;

	private final String targetContentType;

	private final ContentTypeResolver contentTypeResolver;

	public UpgradingURIConverter(IModelUpgrader upgrader, String targetContentType,
			ContentTypeResolver contentTypeResolver) {
		this.upgrader = upgrader;
		this.targetContentType = targetContentType;
		this.contentTypeResolver = contentTypeResolver;
	}

	public void setResourceSet(ResourceSet resourceSet) {
		upgrader.setResourceSet(resourceSet);
	}

	@Override
	public InputStream createInputStream(URI uri, Map<?, ?> options) throws IOException {
		InputStream rawStream = super.createInputStream(uri, options);
		String sourceContentType;
		try {
			sourceContentType = contentTypeResolver == null ? null
					: contentTypeResolver.resolveContentType(uri, options);
		} catch (IOException e) {
			rawStream.close();
			throw e;
		}
		if (sourceContentType == null) {
			return rawStream;
		}
		try {
			if (targetContentType.equals(sourceContentType) || !upgrader.needsUpgrade(sourceContentType)) {
				return rawStream;
			}
			InputStream upgraded = upgrader.upgradeModel(rawStream, sourceContentType, targetContentType, null);
			// The upgrader consumed rawStream into memory; the parser reads the upgraded
			// bytes instead.
			rawStream.close();
			return upgraded;
		} catch (ModelEvolutionException e) {
			rawStream.close();
			throw new IOException("Transparent upgrade of '" + uri + "' failed", e);
		} catch (ResourceLoadException e) {
			rawStream.close();
			throw new IOException("Transparent upgrade of '" + uri + "' failed to load the source model", e);
		}
	}
}
