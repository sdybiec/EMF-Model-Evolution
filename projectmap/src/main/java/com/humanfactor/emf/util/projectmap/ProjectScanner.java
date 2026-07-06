package com.humanfactor.emf.util.projectmap;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

import javax.xml.parsers.SAXParser;

import org.apache.log4j.Logger;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IWorkspaceRoot;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.IBundleGroup;
import org.eclipse.core.runtime.IBundleGroupProvider;
import org.eclipse.core.runtime.Platform;
import org.eclipse.emf.common.EMFPlugin;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.plugin.EcorePlugin;
import org.eclipse.emf.ecore.resource.URIConverter;
import org.eclipse.emf.ecore.resource.impl.ExtensibleURIConverterImpl;
import org.osgi.framework.Bundle;

import com.humanfactor.emf.util.projectmap.standalone.GenModelEcorePackageHandler;
import com.humanfactor.emf.util.projectmap.standalone.IPackageDescriptor;
import com.humanfactor.emf.util.projectmap.standalone.IProjectDescriptor;
import com.humanfactor.emf.util.projectmap.standalone.StandaloneProjectScanner;

public class ProjectScanner extends StandaloneProjectScanner {

	private static Logger logger = Logger.getLogger(ProjectMap.class);

	@Override
	protected void scanClassPath(Map<String, IProjectDescriptor.Internal> projectDescriptors, SAXParser saxParser) {
		if (!EMFPlugin.IS_ECLIPSE_RUNNING) {
			super.scanClassPath(projectDescriptors, saxParser);
		} else {
			// scanBundles(); -- no need to scan hundreds of bundles when a
			// single URI map entry will handle them all.
			// scanBundles(projectDescriptors);
			scanProjects(projectDescriptors);
			scanGenModels(saxParser);
		}
	}

	@Override
	protected IProjectDescriptor.Internal createProjectDescriptor(String projectName, URI locationURI) {
		return new ProjectDescriptor(projectName, locationURI);
	}

	protected void scanBundles(Map<String, IProjectDescriptor.Internal> projectDescriptors) {
		for (IBundleGroupProvider bundleGroupProvider : Platform.getBundleGroupProviders()) {
			for (IBundleGroup bundleGroup : bundleGroupProvider.getBundleGroups()) {
				for (Bundle bundle : bundleGroup.getBundles()) {
					String bundleName = bundle.getSymbolicName();
					String projectKey = "/" + bundleName + "/";
					// project2location.put(bundleName, URI.createPlatformPluginURI(projectKey,
					// true));
					projectDescriptors.put(bundleName,
							createProjectDescriptor(bundleName, URI.createPlatformResourceURI(projectKey, true)));
					logger.debug("Added bundle " + bundleName);
				}
			}
		}
	}

	protected void scanGenModels(SAXParser saxParser) {
		URIConverter uriConverter = new ExtensibleURIConverterImpl();
		Map<String, URI> ePackageNsURIToGenModelLocationMap = EcorePlugin.getEPackageNsURIToGenModelLocationMap(false);
		for (String ePackageNsURI : ePackageNsURIToGenModelLocationMap.keySet()) {
			URI genModelURI = ePackageNsURIToGenModelLocationMap.get(ePackageNsURI);
			// System.out.println(ePackageNsURI + " -> " + genModelURI);
			if (genModelURI.isPlatformPlugin()) {
				IProjectDescriptor.Internal projectDescriptor = updateProjectDescriptor(genModelURI);
				URI nsURI = URI.createURI(ePackageNsURI);
				IPackageDescriptor.Internal packageDescriptor = (IPackageDescriptor.Internal) projectDescriptor
						.getPackageDescriptor(nsURI);
				if (packageDescriptor == null) {
					packageDescriptor = projectDescriptor.createPackageDescriptor(nsURI,
							genModelURI.deresolve(projectDescriptor.getLocationURI(), true, true, true));
				}
				GenModelEcorePackageHandler genModelEcorePackageHandler = packageDescriptor
						.createGenModelEcorePackageHandler();
				InputStream inputStream = null;
				try {
					inputStream = uriConverter.createInputStream(genModelURI);
					saxParser.parse(inputStream, genModelEcorePackageHandler);
				} catch (Exception e) {
					logException(new File(genModelURI.toString()), e);
				} finally {
					try {
						if (inputStream != null) {
							inputStream.close();
						}
					} catch (IOException e) {
					}
				}
			}
		}
	}

	protected void scanProjects(Map<String, IProjectDescriptor.Internal> projectDescriptors) {
		IWorkspaceRoot root = ResourcesPlugin.getWorkspace().getRoot();
		for (IProject project : root.getProjects()) {
			logger.debug("Found project " + project.getName());
			if (project.isOpen()) {
				String projectName = project.getName();
				String projectKey = "/" + projectName + "/";
				projectDescriptors.put(projectName,
						createProjectDescriptor(projectName, URI.createPlatformResourceURI(projectKey, true)));
				logger.debug("Added project " + project.getName());
			}
		}
	}

}
