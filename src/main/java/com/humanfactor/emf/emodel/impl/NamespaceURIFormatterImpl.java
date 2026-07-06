package com.humanfactor.emf.emodel.impl;

import java.text.MessageFormat;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;

import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.NamespaceURIFormatter;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Implementation of {@link NamespaceURIFormatter}.
 */
public class NamespaceURIFormatterImpl extends EObjectImpl implements NamespaceURIFormatter {

	protected static final String NS_URI_FORMAT_EDEFAULT = "{0}/{1}/{2}";
	protected String nsURIFormat = NS_URI_FORMAT_EDEFAULT;

	protected NamespaceURIFormatterImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.NAMESPACE_URI_FORMATTER;
	}

	public String getNsURIFormat() {
		return nsURIFormat;
	}

	public void setNsURIFormat(String newNsURIFormat) {
		String oldNsURIFormat = nsURIFormat;
		nsURIFormat = newNsURIFormat;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.NAMESPACE_URI_FORMATTER__NS_URI_FORMAT,
					oldNsURIFormat, nsURIFormat));
	}

	/**
	 * Composes {@code schemeAndHost / packageId / versionId} via the format
	 * template. Note the argument order: the template positions are
	 * {@code {0}=schemeAndHost, {1}=packageId, {2}=versionId}.
	 */
	public URI formatURI(String schemeAndHost, VersionIdentifier versionId, String packageId)
			throws VersionedEPackageException {
		String uriString = MessageFormat.format(nsURIFormat, new Object[] { schemeAndHost, packageId, versionId });
		return URI.createURI(uriString);
	}

	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
		case EModelPackage.NAMESPACE_URI_FORMATTER__NS_URI_FORMAT:
			return getNsURIFormat();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.NAMESPACE_URI_FORMATTER__NS_URI_FORMAT:
			setNsURIFormat((String) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
		case EModelPackage.NAMESPACE_URI_FORMATTER__NS_URI_FORMAT:
			setNsURIFormat(NS_URI_FORMAT_EDEFAULT);
			return;
		}
		super.eUnset(featureID);
	}

	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
		case EModelPackage.NAMESPACE_URI_FORMATTER__NS_URI_FORMAT:
			return NS_URI_FORMAT_EDEFAULT == null ? nsURIFormat != null : !NS_URI_FORMAT_EDEFAULT.equals(nsURIFormat);
		}
		return super.eIsSet(featureID);
	}

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (nsURIFormat: ").append(nsURIFormat).append(')');
		return result.toString();
	}
}
