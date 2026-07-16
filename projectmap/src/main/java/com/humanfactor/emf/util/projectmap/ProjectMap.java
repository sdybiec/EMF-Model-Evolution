/**
 * <copyright>
 * 
 * Copyright (c) 2011, 2013 E.D.Willink and others.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v10.html
 *
 * Contributors:
 *     E.D.Willink - initial API and implementation
 * 
 * </copyright>
 *
 * $Id$
 */
package com.humanfactor.emf.util.projectmap;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.EMFPlugin;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.plugin.EcorePlugin;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.URIConverter;
import org.eclipse.emf.ecore.util.EcoreUtil;

import com.humanfactor.emf.util.projectmap.standalone.IPackageDescriptor;
import com.humanfactor.emf.util.projectmap.standalone.IProjectDescriptor;
import com.humanfactor.emf.util.projectmap.standalone.StandaloneProjectMap;

/**
 * ProjectMap extends {@link StandaloneProjectMap} to support polymorphic access in either plugin or
 * standalone environments to EMF resources and EPackages.
 * 
 * <h4>Plugin Environment</h4>
 * 
 * A resolvable location is perhaps <tt>platform:/plugin/org.antlr.runtime/</tt> for a bundle or
 * <tt>platform:/resource/org.eclipse.ocl.examples.common/</tt> for an open project.
 * <p>
 * {@link #getProjectMap()} returns a map of project names, but not bundle names, to resolvable
 * location.
 * <p>
 * {@link #initializePackageRegistry(ResourceSet)} augments the default EMF startup in a plugin
 * environment whereby the global package registry acquires a registration for each namespace URI
 * (e.g. <tt>http://www.eclipse.org/emf/2002/Ecore</tt>) defined by the
 * <tt>org.eclipse.emf.ecore.generated_package</tt> extension point in plugins. The standard
 * reguistration is auugmented where appropriate, by two further registrations for the project URI
 * (e.g. <tt>platform:/resource/org.eclipse.emf.ecore/model/Ecore.ecore</tt>) and the plugin URI
 * (e.g. <tt>platform:/plugin/org.eclipse.emf.ecore/model/Ecore.ecore</tt>). These extra
 * registrations derived from the <tt>genPackages.ecorePackage</tt> referenced by the
 * <tt>genmodel</tt> <tt>org.eclipse.emf.ecore.generated_package</tt> declarations ensure that all
 * three URIs resolve to the same Resource eliminating most opportunities for meta-model
 * schizophrenia.
 * <p>
 * {@link #initializePlatformResourceMap()} does nothing since the standard EMF Platform URI Handler
 * can open platform resources directly.
 * <p>
 * {@link #initializeGenModelLocationMap(ResourceSet)} does nothing, since the standard EMF startup
 * in a plugin environment populates the {@link EcorePlugin#getEPackageNsURIToGenModelLocationMap()}
 * .
 * <p>
 * {@link #initializeURIMap(URIConverter)} installs explicit URI mappings into the
 * {@link URIConverter} so that for each project so that both <tt>platform:/resource/project</tt>
 * and <tt>platform:/plugin/<i>project</i></tt> reference <tt>platform:/resource/<i>project</i></tt>
 * . An additional backstop URI mapping redirects <tt>platform:/resource</tt> to
 * <tt>platform:/plugin</tt>.
 * <p>
 * The explicit mapping ensures that projects are accessible as either
 * <tt>platform:/resource/<i>project</i></tt> or <tt>platform:/plugin/<i>project</i></tt>. The
 * backstop mapping ensures that plugins, that are not occluded by projects, are accessible as
 * <tt>platform:/plugin/<i>project</i></tt> or <tt>platform:/resource/<i>project</i></tt>, without
 * needing to create an explicit URI map entry for each of the many hundreds of bundles in typical
 * use.
 */
public class ProjectMap extends StandaloneProjectMap {

	private static Logger logger = LoggerFactory.getLogger(ProjectMap.class);

	public static StandaloneProjectMap findProjectMap(ResourceSet resourceSet) {
		//return (ProjectMap) EcoreUtil.getAdapter(resourceSet.eAdapters(), ProjectMap.class);
		if (!EcorePlugin.IS_ECLIPSE_RUNNING) {
			return StandaloneProjectMap.findProjectMap(resourceSet);
		}
		return (StandaloneProjectMap) EcoreUtil.getAdapter(resourceSet.eAdapters(), ProjectMap.class);
	}

	public static StandaloneProjectMap findOrCreateProjectMap(ResourceSet resourceSet) {
		if (!EcorePlugin.IS_ECLIPSE_RUNNING) {
			return StandaloneProjectMap.findOrCreateProjectMap(resourceSet);
		}
		StandaloneProjectMap projectMap = findProjectMap(resourceSet);
		if (projectMap == null) {
			projectMap = new ProjectMap();
			resourceSet.eAdapters().add(projectMap);
			projectMap.initializeResourceSet(resourceSet);
		}
		return projectMap;
	}

	public ProjectMap() {
		super();
		this.projectScanner = new ProjectScanner();
	}

	@Override
	public URI getLocation(String projectName) {
		URI uri = super.getLocation(projectName);
		if ((uri == null) && EMFPlugin.IS_ECLIPSE_RUNNING) {
			uri = URI.createPlatformPluginURI("/" + projectName + "/", true);
		}
		return uri;
	}

	@Override
	public synchronized void initializeGenModelLocationMap(boolean force) {
		if (force || (!initializedGenModelLocationMap && !EMFPlugin.IS_ECLIPSE_RUNNING)) {
			super.initializeGenModelLocationMap(force);
		}
	}

	@Override
	public synchronized void initializePackageRegistry(ResourceSet resourceSet) {
		if (!EMFPlugin.IS_ECLIPSE_RUNNING) {
			super.initializePackageRegistry(resourceSet);
		} else {
			EPackage.Registry packageRegistry = getPackageRegistry(resourceSet);
			Map<String, URI> ePackageNsURIToGenModelLocationMap = EcorePlugin
					.getEPackageNsURIToGenModelLocationMap(false);
			for (String ePackageNsURI : ePackageNsURIToGenModelLocationMap.keySet()) {
				URI genModelURI = ePackageNsURIToGenModelLocationMap.get(ePackageNsURI);
				if (genModelURI.isPlatformPlugin()) {
					IProjectDescriptor.Internal projectDescriptor = projectScanner.updateProjectDescriptor(genModelURI);
					Object ePackageDescriptor = EPackage.Registry.INSTANCE.get(ePackageNsURI);
					packageRegistry.put(ePackageNsURI, ePackageDescriptor);
					IPackageDescriptor packageDescriptor = projectDescriptor
							.getPackageDescriptor(URI.createURI(ePackageNsURI));
					// System.out.println(key + " ==> ");
					URI localModelURI = packageDescriptor.getDynamicEcoreModelURI();
					if (localModelURI != null) {
						URI ecorePackageResourceURI = localModelURI.resolve(projectDescriptor.getPlatformResourceURI());
						URI ecorePackagePluginURI = localModelURI.resolve(projectDescriptor.getPlatformPluginURI());
						packageRegistry.put(ecorePackageResourceURI.toString(), packageDescriptor);
						packageRegistry.put(ecorePackagePluginURI.toString(), packageDescriptor);
						// System.out.println(ecorePackageResourceURI +
						// " ==> ");
						// System.out.println(ecorePackagePluginURI + " ==> ");
					}
				}
			}
		}
	}

	@Override
	public synchronized void initializePlatformResourceMap(boolean force) {
		if (force || (!initializedPlatformResourceMap && !EMFPlugin.IS_ECLIPSE_RUNNING)) {
			super.initializePlatformResourceMap(force);
		}
	}

	@Override
	public synchronized void initializeURIMap(ResourceSet resourceSet) {
		super.initializeURIMap(resourceSet);
		if (EMFPlugin.IS_ECLIPSE_RUNNING) {
			Map<URI, URI> uriMap = getURIMap(resourceSet);
			URI resourceURI = URI.createPlatformResourceURI("/", true);
			URI pluginURI = URI.createPlatformPluginURI("/", true);
			uriMap.put(resourceURI, pluginURI);
		}
	}

	@Override
	public boolean isAdapterForType(Object type) {
		return (type instanceof Class<?>) && ((Class<?>) type).isAssignableFrom(ProjectMap.class);
	}

}
