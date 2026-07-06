package com.humanfactor.emf.emodel;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Composes a version-stamped namespace URI from its parts using a
 * {@link java.text.MessageFormat} template ({@code nsURIFormat}).
 */
public interface NamespaceURIFormatter extends EObject {

	String getNsURIFormat();

	void setNsURIFormat(String value);

	/**
	 * @return {@code MessageFormat.format(nsURIFormat, schemeAndHost, packageId,
	 *         versionId)} as a URI &mdash; e.g. {@code http://host/RML/1.4.0}.
	 */
	URI formatURI(String schemeAndHost, VersionIdentifier versionId, String packageId)
			throws VersionedEPackageException;
}
