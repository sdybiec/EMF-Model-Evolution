package com.humanfactor.emf.emodel.manager.test.model.data;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Vector;

import org.apache.log4j.Logger;
import org.apache.log4j.PropertyConfigurator;

import com.humanfactor.csv.CSVFileReader;
import com.humanfactor.emf.emodel.manager.test.model.library210.person100.Gender;
import com.humanfactor.emf.emodel.manager.test.model.library210.person100.Person;
import com.humanfactor.emf.emodel.manager.test.model.library210.person100.PersonFactory;

public class CarTalkPersonFactory {

	private static Logger logger = Logger.getLogger(CarTalkPersonFactory.class);

	PersonFactory factory = PersonFactory.eINSTANCE;

	/**
	 * @param ed
	 */
	public CarTalkPersonFactory() {
		super();
	}

	/**
	 * Resolves the Car Talk patron CSV. Standalone (Maven) the data ships as a classpath
	 * resource inside this module's jar, so it is copied to a temp file (CSVFileReader
	 * needs a path). Falls back to the Eclipse workspace-relative path.
	 */
	private String resolveCarTalkCsvPath() throws IOException {
		InputStream in = CarTalkPersonFactory.class.getClassLoader().getResourceAsStream(CAR_TALK_CSV_RESOURCE);
		if (in != null) {
			File temp = File.createTempFile("car-talk-credits", ".csv");
			temp.deleteOnExit();
			java.io.OutputStream out = new java.io.FileOutputStream(temp);
			try {
				byte[] buffer = new byte[8192];
				int read;
				while ((read = in.read(buffer)) >= 0) {
					out.write(buffer, 0, read);
				}
			} finally {
				out.close();
				in.close();
			}
			return temp.getAbsolutePath();
		}
		logger.warn("Car Talk CSV not found on the classpath; falling back to " + CAR_TALK_CSV_LEGACY_PATH);
		return CAR_TALK_CSV_LEGACY_PATH;
	}

	public final BufferedReader open(File file) throws IOException {
		if (!file.exists()) {
			throw new IOException("No such file: " + file.getAbsolutePath());
		}

		URL url = file.toURL();
		URLConnection conn = url.openConnection();
		int length = conn.getContentLength();
		if (length == -1)
			throw new IOException("Couldn't find file '" + url + "'");
		InputStream is = conn.getInputStream();
		// UTF-8 explicitly: the default InputStreamReader charset is platform-dependent, which
		// mis-decodes the UTF-8 patron data on a non-UTF-8 JVM (e.g. Windows-1252).
		InputStreamReader isr = new InputStreamReader(is, java.nio.charset.StandardCharsets.UTF_8);

		return new BufferedReader(isr);
	}

	/** Classpath location of the patron data (shipped in this module's resources). */
	private static final String CAR_TALK_CSV_RESOURCE = "gutenberg-book-data/car-talk-credits-updated.csv";

	/** Eclipse workspace-relative fallback, kept for the in-IDE layout. */
	private static final String CAR_TALK_CSV_LEGACY_PATH =
			"../com.humanfactor.emf.emodel.manager.test.model/" + CAR_TALK_CSV_RESOURCE;

	public List<Person> getCarTalkNames() throws FileNotFoundException, IOException {
		List<Person> sillyNames = new ArrayList<Person>();

		CSVFileReader csvReader = new CSVFileReader(resolveCarTalkCsvPath());

		Vector<String> fields = csvReader.readFields();
		while (fields != null) {
			Person person = factory.createPerson();
			for (String fieldValue : fields) {
				switch (fields.indexOf(fieldValue)) {
				case 0:
					person.setProfession(fieldValue.trim());
					break;
				case 1:
					String[] names = fieldValue.split(",");
					// System.out.println("name " + fieldValue);
					person.setLastName(names[1].trim());
					person.setFirstName(names[0].trim());
					break;
				case 2:
					person.setGender((fieldValue.equalsIgnoreCase("M") ? Gender.MALE
							: Gender.FEMALE));
					break;
				default:
				}
			}
			sillyNames.add(person);
			fields = csvReader.readFields();
		}
		logger.debug("Returning " + sillyNames.size() + " Car Talk credit names");
		return sillyNames;
	}

	/**
	 * @param args
	 */
	public static void main(String[] args) throws Exception {
		Properties props = new Properties();
		props.setProperty("log4j.rootLogger", "DEBUG, stdout");
		props.setProperty("log4j.appender.stdout", "org.apache.log4j.ConsoleAppender");
		props.setProperty("log4j.appender.stdout.layout", "org.apache.log4j.PatternLayout");
		props.setProperty("log4j.appender.stdout.layout.ConversionPattern",
				"%-4r [%t] %-5p %c %x - %m%n");
		props.setProperty("log4j.logger.com.humanfactor.rw", "DEBUG");
		props.setProperty("log4j.logger.com.humanfactor.rw", "DEBUG");
		props.setProperty("log4j.logger.org.apache", "ERROR");
		props.setProperty("log4j.logger.net.sf.jasperreports", "DEBUG");

		PropertyConfigurator.configure(props);

		CarTalkPersonFactory nameFactory = new CarTalkPersonFactory();

		nameFactory.getCarTalkNames();
	}

}
