package com.humanfactor.emf.emodel.util;

import java.util.List;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;

/**
 * EPackage lookup helpers used by the {@link com.humanfactor.emf.emodel.upgrade.copier.VersionCopier}.
 * Both searches recurse into sub-packages so a class in a nested package can be
 * matched.
 */
public final class EMFModelUtil {

	private EMFModelUtil() {
	}

	/**
	 * @return the EPackage in {@code ePackages} (or any of their sub-packages)
	 *         whose nsURI equals {@code nsURI}, or {@code null}.
	 */
	public static EPackage findEPackage(List<EPackage> ePackages, String nsURI) {
		if (nsURI == null || ePackages == null) {
			return null;
		}
		for (EPackage ePackage : ePackages) {
			EPackage found = findEPackageByNsURI(ePackage, nsURI);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static EPackage findEPackageByNsURI(EPackage ePackage, String nsURI) {
		if (ePackage == null) {
			return null;
		}
		if (nsURI.equals(ePackage.getNsURI())) {
			return ePackage;
		}
		for (EPackage subPackage : ePackage.getESubpackages()) {
			EPackage found = findEPackageByNsURI(subPackage, nsURI);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/**
	 * @return the EPackage in {@code ePackages} (or any of their sub-packages)
	 *         whose extracted package ID equals {@code packageId}, or {@code null}.
	 */
	public static EPackage findEPackage(List<EPackage> ePackages, String packageId, MetadataExtractor metadataExtractor)
			throws EPackageEvolutionFactoryException {
		if (packageId == null || ePackages == null) {
			return null;
		}
		for (EPackage ePackage : ePackages) {
			EPackage found = findEPackageByPackageId(ePackage, packageId, metadataExtractor);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static EPackage findEPackageByPackageId(EPackage ePackage, String packageId,
			MetadataExtractor metadataExtractor) throws EPackageEvolutionFactoryException {
		if (ePackage == null) {
			return null;
		}
		String id = ePackage.getNsURI() == null ? null
				: metadataExtractor.extractPackageId(URI.createURI(ePackage.getNsURI()));
		if (packageId.equals(id)) {
			return ePackage;
		}
		for (EPackage subPackage : ePackage.getESubpackages()) {
			EPackage found = findEPackageByPackageId(subPackage, packageId, metadataExtractor);
			if (found != null) {
				return found;
			}
		}
		return null;
	}
}
