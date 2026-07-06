package com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor;

/**
 * Common base for {@link MetadataExtractor} implementations. Currently carries
 * no shared state, but exists so concrete extractors (e.g.
 * {@link URISegmentMetadataExtractor}) share a single extension point for future
 * shared helpers.
 */
public abstract class BaseMetadataExtractor extends MetadataExtractor {

	protected BaseMetadataExtractor() {
		super();
	}
}
