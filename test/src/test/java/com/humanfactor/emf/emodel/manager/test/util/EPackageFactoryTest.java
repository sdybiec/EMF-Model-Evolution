package com.humanfactor.emf.emodel.manager.test.util;

import java.util.Properties;

import org.apache.log4j.Logger;
import org.apache.log4j.PropertyConfigurator;

public class EPackageFactoryTest {
	
	private static Logger logger = Logger.getLogger(EPackageFactoryTest.class);
	
	
	public static void main(String[] args) throws Exception {
		Properties props = new Properties();
		props.setProperty("log4j.rootLogger", "DEBUG, stdout");
		props.setProperty("log4j.appender.stdout", "org.apache.log4j.ConsoleAppender");
		props.setProperty("log4j.appender.stdout.layout", "org.apache.log4j.PatternLayout");
		props.setProperty("log4j.appender.stdout.layout.ConversionPattern", "%-4r [%t] %-5p %c %x - %m%n");
		props.setProperty("log4j.logger.com.humanfactor", "DEBUG");
		props.setProperty("log4j.logger.org.apache", "ERROR");

		PropertyConfigurator.configure(props);

	}
}
