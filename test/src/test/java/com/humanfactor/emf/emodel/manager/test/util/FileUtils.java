/*******************************************************************************
 * Copyright (c) 2006, 2007, 2008 Obeo.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v10.html
 * 
 * Contributors:
 *     Obeo - initial API and implementation
 *******************************************************************************/
package com.humanfactor.emf.emodel.manager.test.util;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileFilter;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.Properties;

import org.apache.log4j.PropertyConfigurator;
import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.Path;
import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.manager.test.EMFModelManagerTestPlugin;

/**
 * File utilities for Unit tests getting expected results from the JUnit
 * project.
 * 
 * @author <a href="mailto:cedric.brun@obeo.fr">Cedric Brun</a>
 */
public final class FileUtils {

	private FileUtils() {
		// hidden, since this class only provides static helper methods
	}

	/**
	 * Lists all subdirectories contained within a given folder, with the exception
	 * of directories starting with a "." or directories named "CVS".
	 * 
	 * @param aDirectory
	 *            Directory from which we need to list subfolders.
	 * @return Array composed by all <code>aDirectory</code> subfolders.
	 */
	public static File[] listDirectories(File aDirectory) {
		File[] directories = null;

		if (aDirectory.exists() && aDirectory.isDirectory()) {
			directories = aDirectory.listFiles(new FileFilter() {
				public boolean accept(File file) {
					return file.isDirectory() && !file.getName().startsWith(".") //$NON-NLS-1$
							&& !"CVS".equals(file.getName()); //$NON-NLS-1$
				}
			});
		}
		Arrays.sort(directories);
		return directories;
	}

	public static void main(String[] args) {
		Properties props = new Properties();
		props.setProperty("log4j.rootLogger", "DEBUG, stdout");
		props.setProperty("log4j.appender.stdout", "org.apache.log4j.ConsoleAppender");
		props.setProperty("log4j.appender.stdout.layout", "org.apache.log4j.PatternLayout");
		props.setProperty("log4j.appender.stdout.layout.ConversionPattern", "%-4r [%t] %-5p %c %x - %m%n");
		props.setProperty("log4j.logger.com.humanfactor", "DEBUG");
		props.setProperty("log4j.logger.org.apache", "ERROR");

		PropertyConfigurator.configure(props);
		URI uri = URI.createFileURI("model/0.5.0/library.ecore");
		System.out.println("Path: " + uri.path());
		System.out.println("Last segment: " + uri.lastSegment());
		System.out.println("File string: " + uri.toFileString());
		System.out.println("File isRelative(): " + uri.isRelative());
		System.out.println("File platformString: " + uri.toPlatformString(true));
		uri = URI.createFileURI("model/0.5.0");
		System.out.println("Path: " + uri.path());
		System.out.println("File name: " + uri.lastSegment());
		System.out.println("Last segment: " + uri.toFileString());
		System.out.println("File isRelative(): " + uri.isRelative());
		System.out.println("File platformString: " + uri.toPlatformString(false));
	}
}
