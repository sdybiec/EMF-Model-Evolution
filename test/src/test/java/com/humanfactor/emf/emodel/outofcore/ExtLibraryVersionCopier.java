package com.humanfactor.emf.emodel.outofcore;

import java.util.Map;

import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;
import com.humanfactor.emf.emodel.upgrade.copier.NameMatchingVersionCopier;

/**
 * The ExtLibrary steps' copier base: an ordinary {@link NameMatchingVersionCopier}, which copies one partition
 * when the out-of-core driver puts it in partition scope, with a per-object hook, {@link #migrateObject}, run for
 * every real (non-proxy) object after the references are copied, on either path. A step that reads another
 * partition (an L1 step) does so through {@link #neighbour(EObject)}.
 */
public abstract class ExtLibraryVersionCopier extends NameMatchingVersionCopier {

	private static final long serialVersionUID = 1L;

	private transient MetadataExtractor extractor;

	protected ExtLibraryVersionCopier(EModel targetEModel) {
		super(targetEModel);
	}

	@Override
	protected MetadataExtractor getMetadataExtractor() {
		if (extractor == null) {
			// nsURI shape http://<host>/<packageId>/<version>.
			extractor = new URISegmentMetadataExtractor(0, 0, 1, "http");
		}
		return extractor;
	}

	@Override
	public void finalize(EObject sourceEObject, EObject copiedEObject) {
		// Nothing per root: the per-object work is in migrateObject.
	}

	@Override
	public void copyReferences() {
		super.copyReferences();
		for (Map.Entry<EObject, EObject> entry : entrySet()) {
			if (!entry.getKey().eIsProxy()) {
				migrateObject(entry.getKey(), entry.getValue());
			}
		}
	}

	/**
	 * The step's per-object work. {@code source} is at the step's source version, {@code copy} at its target
	 * version. The default does nothing.
	 */
	protected void migrateObject(EObject source, EObject copy) {
	}
}
