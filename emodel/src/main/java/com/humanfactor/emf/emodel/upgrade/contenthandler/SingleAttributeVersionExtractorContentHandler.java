package com.humanfactor.emf.emodel.upgrade.contenthandler;

import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Extracts the version from a single named attribute on the root element (e.g.
 * {@code version="1.4.0"}), parsing its value as a {@code major.minor.patch}
 * {@link VersionIdentifier}.
 */
public class SingleAttributeVersionExtractorContentHandler extends VersionExtractorContentHandler {

	private final String versionAttributeName;

	public SingleAttributeVersionExtractorContentHandler(String contentTypeID, String[] extensions, String kind,
			String namespace, String[] elementNames, String versionAttributeName) {
		super(contentTypeID, extensions, kind, namespace, elementNames);
		this.versionAttributeName = versionAttributeName;
	}

	@Override
	protected boolean isApplicable(RootElement root) {
		return root.getAttribute(versionAttributeName) != null;
	}

	@Override
	protected Object extractVersion(RootElement root) {
		String value = root.getAttribute(versionAttributeName);
		if (value == null) {
			return null;
		}
		try {
			return new VersionIdentifier(value.trim());
		} catch (Exception e) {
			return null;
		}
	}
}
