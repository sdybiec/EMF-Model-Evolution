package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EStructuralFeature;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.epackage.util.ReflectiveEMFUtils;
import com.humanfactor.emf.emodel.epackage.util.ReflectiveException;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;

public class LibraryUpgradeNameMatchingCopierV1_0_0 extends BaseLibraryVersionCopier {

	private static final long serialVersionUID = 1L;
	private static Logger logger = LoggerFactory.getLogger(LibraryUpgradeNameMatchingCopierV1_0_0.class);

	Pattern birthAndDeathDatePattern = Pattern.compile("\\d+-\\d+");
	Pattern birthDateOnlyPattern = Pattern.compile("\\d+-");

	/*
	 * Upgrades from v1.0.0 to v1.0.1
	 */

	/*
	 * Dedupe the writers
	 */
	public void finalize(EObject sourceEObject, EObject copiedEObject) {
		logger.debug("sourceEObject is class: " + sourceEObject.eClass().getName());
		logger.debug("copiedEObject is class: " + copiedEObject.eClass().getName());
		EObject copiedLibrary = copiedEObject;

		List<EObject> duplicateWriters = new ArrayList<EObject>();
		Map<EObject, EObject> bookToWriterMap = new HashMap<EObject, EObject>();

		try {
			List<EObject> writers = ReflectiveEMFUtils.eGetAsEObjectList(copiedLibrary, "writers");
			for (Iterator<EObject> iter = writers.iterator(); iter.hasNext();) {
				EObject writer = iter.next();
				if (!duplicateWriters.contains(writer)) {
					for (Iterator<EObject> iter2 = writers.iterator(); iter2.hasNext();) {
						EObject testWriter = iter2.next();
						if (writer != testWriter) {
							// Null-safe: a writer may have no name, so no first or last name either.
							if (java.util.Objects.equals(ReflectiveEMFUtils.eGet(writer, "firstName"),
									ReflectiveEMFUtils.eGet(testWriter, "firstName"))
									&& java.util.Objects.equals(ReflectiveEMFUtils.eGet(writer, "lastName"),
											ReflectiveEMFUtils.eGet(testWriter, "lastName"))) {
								// Re-reference the books
								List<EObject> books = ReflectiveEMFUtils.eGetAsEObjectList(
										testWriter, "books");
								for (Iterator<EObject> bookIter = books.iterator(); bookIter
										.hasNext();) {
									EObject book = bookIter.next();
									// eAdd(writer, "books", book);
									bookToWriterMap.put(book, writer);
									duplicateWriters.add(testWriter);
								}
							}
						}
					}
				}
			}

			logger.debug("Done finding matches");

			logger.debug("Found " + duplicateWriters.size() + " duplicate Writers");
			for (EObject writer : duplicateWriters) {
				EStructuralFeature feature = writer.eClass().getEStructuralFeature("books");
				@SuppressWarnings("unchecked")
				List<EObject> bookList = (List<EObject>) writer.eGet(feature);
				bookList.clear();
				// eRemove(copiedLibrary, "writers", writer);
				// List<EObject> books = eGetAsEObjectList(writer, "books");

				// for (Iterator<EObject> bookIter = books.iterator(); bookIter.hasNext();) {
				// EObject book = bookIter.next();
				// eRemove(writer, "books", book);
				// eRemove(copiedLibrary, "writers", writer);
				// }
			}

			for (EObject writer : duplicateWriters) {
				ReflectiveEMFUtils.eRemove(copiedLibrary, "writers", writer);
			}

			for (EObject book : bookToWriterMap.keySet()) {
				ReflectiveEMFUtils.eAdd(bookToWriterMap.get(book), "books", book);
			}

		} catch (ReflectiveException e) {
			error(new EPackageEvolutionFactoryException(e, sourceEObject, copiedEObject,
					targetEModel));
		}

	}

	@Override
	protected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject,
			EObject targetEObject) {

		/*
		 * The Writer EClass's name attribute has been refactored by splitting it into two new
		 * attributes: first and last name. In addition, new birth and death year fields have been
		 * added to the Writer object. The contents for these new fields is parsed from the original
		 * name field.
		 * 
		 * E.g. original name field: 'Abbott, Eleanor Hallowell, 1872-1958"
		 */
		if (sourceEObject.eClass().getName().equals("Writer")
				&& sourceEAttribute.getName().equals("name")) {
			if (!sourceEObject.eIsSet(sourceEAttribute)) {
				return; // no name to split (the copier asks about every attribute, set or not)
			}
			EObject sourceWriter = sourceEObject;
			EObject targetWriter = targetEObject;

			try {
				String writerName = (String) ReflectiveEMFUtils.eGet(sourceWriter, "name");

				int birthYear = -1;
				int deathYear = -1;
				// String newWriterName = "";
				String writerLastName = "";
				String writerFirstName = "";

				String[] writerNameParts = writerName.split(",");
				for (int j = 0; j < writerNameParts.length; j++) {
					Matcher birthAndDeathMatcher = birthAndDeathDatePattern
							.matcher(writerNameParts[j]);
					Matcher birthMatcher = birthAndDeathDatePattern.matcher(writerNameParts[j]);
					if (birthAndDeathMatcher.find()) {
						MatchResult matchResult = birthAndDeathMatcher.toMatchResult();
						String lifeSpanDateString = matchResult.group();
						String[] lifeSpanDateParts = lifeSpanDateString.split("-");
						if (lifeSpanDateParts.length == 2) {
							birthYear = Integer.parseInt(lifeSpanDateParts[0]);
							deathYear = Integer.parseInt(lifeSpanDateParts[1]);
						}
					} else if (birthMatcher.find()) {
						MatchResult matchResult = birthMatcher.toMatchResult();
						String lifeSpanDateString = matchResult.group();
						String[] lifeSpanDateParts = lifeSpanDateString.split("-");
						if (lifeSpanDateParts.length == 1) {
							birthYear = Integer.parseInt(lifeSpanDateParts[0]);
						}
					} else if (j == 0) {
						writerLastName = writerNameParts[0].trim();
					} else if (j == 1) {
						writerFirstName = writerNameParts[1].trim();
					}

				}

				ReflectiveEMFUtils.eSet(targetWriter, "birthYear", birthYear);
				ReflectiveEMFUtils.eSet(targetWriter, "deathYear", deathYear);
				ReflectiveEMFUtils.eSet(targetWriter, "firstName", writerFirstName);
				ReflectiveEMFUtils.eSet(targetWriter, "lastName", writerLastName);
			} catch (ReflectiveException e) {
				error(new EPackageEvolutionFactoryException(e, sourceEObject, targetEObject,
						targetEModel));
			}
		} else {
			super.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);
		}
	}

	public LibraryUpgradeNameMatchingCopierV1_0_0(EModel targetEModel) {
		super(targetEModel);
		// Carried into firstName, lastName, birthYear and deathYear, by copyAttribute below.
		declareHandled("Writer", "name");
		// finalize merges writers with the same name into one, and drops the duplicates, moving their books to the
		// writer it keeps.
		declareHandled("Library", "writers");
		declareHandled("Writer", "books");
	}

}
