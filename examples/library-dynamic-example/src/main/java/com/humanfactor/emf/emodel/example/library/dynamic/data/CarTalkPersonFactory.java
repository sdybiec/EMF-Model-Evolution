package com.humanfactor.emf.emodel.example.library.dynamic.data;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EEnum;
import org.eclipse.emf.ecore.EEnumLiteral;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.util.EcoreUtil;

import com.humanfactor.csv.CSVFileReader;

/**
 * Builds patron {@code Person} instances from the bundled Car-Talk credits CSV — the reflective twin of the
 * corpus's generated-type factory. It creates instances of whatever {@code Person} {@link EClass} the caller
 * supplies (the target version's Person, resolved from the {@code patrons} reference), so it works purely on
 * dynamic {@code EObject}s with no generated Java.
 */
public class CarTalkPersonFactory {

	private static Logger logger = LoggerFactory.getLogger(CarTalkPersonFactory.class);

	/** Classpath location of the patron data (shipped in this example's resources). */
	private static final String CAR_TALK_CSV_RESOURCE = "gutenberg-book-data/car-talk-credits-updated.csv";

	/** Copies the classpath CSV to a temp file (CSVFileReader needs a path) and returns that path. */
	private String resolveCarTalkCsvPath() throws IOException {
		InputStream in = CarTalkPersonFactory.class.getClassLoader().getResourceAsStream(CAR_TALK_CSV_RESOURCE);
		if (in == null) {
			throw new FileNotFoundException("Car Talk CSV not on the classpath: " + CAR_TALK_CSV_RESOURCE);
		}
		File temp = File.createTempFile("car-talk-credits", ".csv");
		temp.deleteOnExit();
		try (java.io.OutputStream out = new java.io.FileOutputStream(temp)) {
			byte[] buffer = new byte[8192];
			int read;
			while ((read = in.read(buffer)) >= 0) {
				out.write(buffer, 0, read);
			}
		} finally {
			in.close();
		}
		return temp.getAbsolutePath();
	}

	/**
	 * Reads the CSV and returns one {@code Person} {@link EObject} per row, of type {@code personEClass}, with
	 * {@code profession}/{@code firstName}/{@code lastName}/{@code gender} set reflectively.
	 */
	public List<EObject> getCarTalkPersons(EClass personEClass) throws IOException {
		List<EObject> people = new ArrayList<EObject>();
		EStructuralFeature professionF = personEClass.getEStructuralFeature("profession");
		EStructuralFeature firstNameF = personEClass.getEStructuralFeature("firstName");
		EStructuralFeature lastNameF = personEClass.getEStructuralFeature("lastName");
		EStructuralFeature genderF = personEClass.getEStructuralFeature("gender");

		CSVFileReader csvReader = new CSVFileReader(resolveCarTalkCsvPath());
		Vector<String> fields = csvReader.readFields();
		while (fields != null) {
			EObject person = EcoreUtil.create(personEClass);
			for (int i = 0; i < fields.size(); i++) {
				String fieldValue = fields.get(i);
				switch (i) {
				case 0:
					if (professionF != null) {
						person.eSet(professionF, fieldValue.trim());
					}
					break;
				case 1:
					String[] names = fieldValue.split(",");
					if (names.length >= 2) {
						if (lastNameF != null) {
							person.eSet(lastNameF, names[1].trim());
						}
						if (firstNameF != null) {
							person.eSet(firstNameF, names[0].trim());
						}
					}
					break;
				case 2:
					if (genderF != null && genderF.getEType() instanceof EEnum) {
						EEnum genderEnum = (EEnum) genderF.getEType();
						EEnumLiteral literal = genderEnum.getEEnumLiteral(
								fieldValue.equalsIgnoreCase("M") ? "MALE" : "FEMALE");
						if (literal != null) {
							person.eSet(genderF, literal.getInstance() != null ? literal.getInstance() : literal);
						}
					}
					break;
				default:
				}
			}
			people.add(person);
			fields = csvReader.readFields();
		}
		logger.debug("Returning " + people.size() + " Car Talk credit names");
		return people;
	}
}
