package com.humanfactor.emf.emodel.example.library.generated.upgrade;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.manager.test.model.data.CarTalkPersonFactory;
import com.humanfactor.emf.emodel.manager.test.model.library210.Library;
import com.humanfactor.emf.emodel.manager.test.model.library210.person100.Person;

public class LibraryUpgradeNameMatchingCopierV2_0_0 extends BaseLibraryVersionCopier {

	private static final long serialVersionUID = 1L;
	private static Logger logger = LoggerFactory.getLogger(LibraryUpgradeNameMatchingCopierV2_0_0.class);

	/*
	 * Upgrades from v2.0.0 to v2.1.0
	 */

	public void finalize(EObject sourceEObject, EObject copiedEObject) {

		logger.debug("sourceEObject is class: " + sourceEObject.eClass().getName());
		logger.debug("copiedEObject is class: " + copiedEObject.eClass().getName());
		Library copiedLibrary = (Library) copiedEObject;
		CarTalkPersonFactory personFactory = new CarTalkPersonFactory();
		try {
			List<Person> persons = personFactory.getCarTalkNames();
			copiedLibrary.getPatrons().addAll(persons);
		} catch (FileNotFoundException e) {
			logger.error("Car talk name file not found", e);
		} catch (IOException e) {
			logger.error("Error reading car talk name file", e);
		}
	}

	public LibraryUpgradeNameMatchingCopierV2_0_0(EModel targetEModel) {
		super(targetEModel);
	}

}
