package com.humanfactor.emf.emodel.upgrade.contenthandler;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Resolves a resource's version by looking its <em>root-element namespace</em> (nsURI) up in an
 * explicit {@code nsURI -> version} map — the declared descriptors of an evolution — instead of
 * parsing a version out of the nsURI.
 *
 * <p>This is the affordance a brown-field <b>baseline</b> needs (Strategy A): an existing model keeps
 * its original nsURI, which may be version-free (e.g. {@code http://acme.com/foo}), while being
 * declared as a version (e.g. {@code 1.0.0}). The other extractors require the version to be present
 * in the namespace or an attribute; this one accepts any nsURI the evolution declares.
 */
public class EvolutionVersionExtractorContentHandler extends VersionExtractorContentHandler {

	private final Map<String, VersionIdentifier> versionByNsUri;

	/**
	 * @param contentTypeID  the content type id (may be {@code null}).
	 * @param extensions     file extensions this handler applies to.
	 * @param kind           the content-handler kind (e.g. {@code RootXMLContentHandlerImpl.XMI_KIND}).
	 * @param versionByNsUri the declared {@code nsURI -> version} mappings of the evolution.
	 * @param elementNames   permitted root element names, or {@code null} for any.
	 */
	public EvolutionVersionExtractorContentHandler(String contentTypeID, String[] extensions, String kind,
			Map<String, VersionIdentifier> versionByNsUri, String[] elementNames) {
		super(contentTypeID, extensions, kind, anyOf(versionByNsUri == null ? null : versionByNsUri.keySet()),
				elementNames);
		this.versionByNsUri = versionByNsUri == null ? new LinkedHashMap<String, VersionIdentifier>()
				: new LinkedHashMap<String, VersionIdentifier>(versionByNsUri);
	}

	@Override
	protected boolean isApplicable(RootElement root) {
		return root.getNamespaceURI() != null && versionByNsUri.containsKey(root.getNamespaceURI());
	}

	@Override
	protected Object extractVersion(RootElement root) {
		return versionByNsUri.get(root.getNamespaceURI());
	}

	/** An anchored alternation of the regex-quoted known nsURIs (matches nothing when empty). */
	private static Pattern anyOf(Collection<String> nsUris) {
		if (nsUris == null || nsUris.isEmpty()) {
			return Pattern.compile("(?!)");
		}
		StringBuilder sb = new StringBuilder("^(?:");
		boolean first = true;
		for (String ns : nsUris) {
			if (!first) {
				sb.append('|');
			}
			sb.append(Pattern.quote(ns));
			first = false;
		}
		return Pattern.compile(sb.append(")$").toString());
	}
}
