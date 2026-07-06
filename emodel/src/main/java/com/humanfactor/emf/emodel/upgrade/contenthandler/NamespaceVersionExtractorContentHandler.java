package com.humanfactor.emf.emodel.upgrade.contenthandler;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Extracts the version from the <em>root element namespace</em>. The namespace
 * is matched against this handler's namespace pattern; the version is then the
 * substring of that namespace matched by {@code versionRegEx} (e.g.
 * {@code \d+\.\d+\.\d+} pulls {@code 1.4.0} out of
 * {@code http://host/Library/1.4.0}).
 */
public class NamespaceVersionExtractorContentHandler extends VersionExtractorContentHandler {

	private final Pattern versionPattern;

	public NamespaceVersionExtractorContentHandler(String contentTypeID, String[] extensions, String kind,
			Pattern namespacePattern, String[] elementNames, String versionRegEx) {
		super(contentTypeID, extensions, kind, namespacePattern, elementNames);
		this.versionPattern = Pattern.compile(versionRegEx);
	}

	@Override
	protected boolean isApplicable(RootElement root) {
		String namespace = root.getNamespaceURI();
		return namespace != null && isMatchingNamespace(namespace);
	}

	@Override
	protected Object extractVersion(RootElement root) {
		String namespace = root.getNamespaceURI();
		if (namespace == null) {
			return null;
		}
		Matcher matcher = versionPattern.matcher(namespace);
		if (matcher.find()) {
			try {
				return new VersionIdentifier(matcher.group());
			} catch (Exception e) {
				return null;
			}
		}
		return null;
	}
}
