package com.humanfactor.emf.emodel.example.library.dynamic.upgrade;

import java.io.IOException;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.epackage.util.ReflectiveEMFUtils;
import com.humanfactor.emf.emodel.epackage.util.ReflectiveException;
import com.humanfactor.emf.emodel.example.library.dynamic.data.CarTalkPersonFactory;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;

/**
 * Upgrades Library instances from v2.0.0 to v2.1.0. The 2.1.0 Library gains a {@code patrons} containment of
 * {@code Person}s; this copier populates it from the bundled Car-Talk credits. The reflective twin of the
 * corpus's type-safe copier — the target {@code Person} type is resolved from the {@code patrons} reference
 * rather than named as a generated class.
 */
public class LibraryUpgradeNameMatchingCopierV2_0_0 extends BaseLibraryVersionCopier {

	private static final long serialVersionUID = 1L;
	private static Logger logger = LoggerFactory.getLogger(LibraryUpgradeNameMatchingCopierV2_0_0.class);

	public void finalize(EObject sourceEObject, EObject copiedEObject) {
		if (!copiedEObject.eClass().getName().equals("Library")) {
			return;
		}
		EStructuralFeature patrons = copiedEObject.eClass().getEStructuralFeature("patrons");
		if (!(patrons instanceof EReference)) {
			return;
		}
		EClass personEClass = ((EReference) patrons).getEReferenceType();
		try {
			List<EObject> persons = new CarTalkPersonFactory().getCarTalkPersons(personEClass);
			for (EObject person : persons) {
				ReflectiveEMFUtils.eAdd(copiedEObject, "patrons", person);
			}
			logger.debug("Added " + persons.size() + " patrons to the 2.1.0 Library");
		} catch (IOException e) {
			logger.error("Error reading Car Talk name file", e);
		} catch (ReflectiveException e) {
			error(new EPackageEvolutionFactoryException(e, sourceEObject, copiedEObject, targetEModel));
		}
	}

	public LibraryUpgradeNameMatchingCopierV2_0_0(EModel targetEModel) {
		super(targetEModel);
	}
}
