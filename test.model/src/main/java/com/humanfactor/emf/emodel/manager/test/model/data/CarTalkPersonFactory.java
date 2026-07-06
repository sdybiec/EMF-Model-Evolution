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
		InputStreamReader isr = new InputStreamReader(is);

		return new BufferedReader(isr);
	}

	public List<Person> getCarTalkNames() throws FileNotFoundException, IOException {
		List<Person> sillyNames = new ArrayList<Person>();

		CSVFileReader csvReader = new CSVFileReader(
				"../com.humanfactor.emf.emodel.manager.test.model/gutenberg-book-data/car-talk-credits-updated.csv");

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
