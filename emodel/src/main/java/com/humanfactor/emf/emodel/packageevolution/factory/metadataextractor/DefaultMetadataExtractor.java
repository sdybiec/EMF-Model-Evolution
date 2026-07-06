package com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor;

import java.util.regex.Pattern;

import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;

/**
 * Default {@link MetadataExtractor}: extracts the package ID from the path
 * segments of a version-stamped nsURI. Handles both canonical layouts &mdash;
 * {@code host/packageId/version} and {@code host/version/packageId} &mdash; by
 * locating the {@code major.minor.patch} version segment and returning the
 * adjacent package segment; if no version segment is present it returns the last
 * path segment.
 */
public class DefaultMetadataExtractor extends MetadataExtractor {

	public static final DefaultMetadataExtractor INSTANCE = new DefaultMetadataExtractor();

	private static final Pattern VERSION = Pattern.compile("\\d+\\.\\d+\\.\\d+");

	@Override
	public String extractPackageId(URI nsURI) throws EPackageEvolutionFactoryException {
		if (nsURI == null) {
			throw new EPackageEvolutionFactoryException("Cannot extract a package ID from a null nsURI");
		}
		String[] segments = nsURI.segments();
		if (segments.length == 0) {
			throw new EPackageEvolutionFactoryException("Cannot extract a package ID from nsURI '" + nsURI + "'");
		}
		for (int i = segments.length - 1; i >= 0; i--) {
			if (VERSION.matcher(segments[i]).matches()) {
				if (i - 1 >= 0) {
					return segments[i - 1];
				}
				if (i + 1 < segments.length) {
					return segments[i + 1];
				}
			}
		}
		return segments[segments.length - 1];
	}
}
