package com.humanfactor.emf.emodel.upgrade.contenthandler;

import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Extracts the version from three separate root-element attributes &mdash; the
 * major (version), minor (release), and patch (modification) numbers &mdash;
 * combining them into a {@link VersionIdentifier} (e.g. {@code version="0"},
 * {@code release="6"}, {@code modification="0"} → {@code 0.6.0}).
 */
public class MultipleAttributeVersionExtractorContentHandler extends VersionExtractorContentHandler {

	private final String versionAttributeName;
	private final String releaseAttributeName;
	private final String modificationAttributeName;

	public MultipleAttributeVersionExtractorContentHandler(String contentTypeID, String[] extensions, String kind,
			String namespace, String[] elementNames, String versionAttributeName, String releaseAttributeName,
			String modificationAttributeName) {
		super(contentTypeID, extensions, kind, namespace, elementNames);
		this.versionAttributeName = versionAttributeName;
		this.releaseAttributeName = releaseAttributeName;
		this.modificationAttributeName = modificationAttributeName;
	}

	@Override
	protected boolean isApplicable(RootElement root) {
		return root.getAttribute(versionAttributeName) != null && root.getAttribute(releaseAttributeName) != null
				&& root.getAttribute(modificationAttributeName) != null;
	}

	@Override
	protected Object extractVersion(RootElement root) {
		try {
			int major = Integer.parseInt(root.getAttribute(versionAttributeName).trim());
			int minor = Integer.parseInt(root.getAttribute(releaseAttributeName).trim());
			int patch = Integer.parseInt(root.getAttribute(modificationAttributeName).trim());
			return new VersionIdentifier(major, minor, patch);
		} catch (Exception e) {
			return null;
		}
	}
}
