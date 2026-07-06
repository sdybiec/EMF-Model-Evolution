package com.humanfactor.emf.util.projectmap;

import java.util.Map;

import org.eclipse.emf.common.EMFPlugin;
import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.util.projectmap.standalone.StandaloneProjectDescriptor;

public class ProjectDescriptor extends StandaloneProjectDescriptor
{
	public ProjectDescriptor(String name, URI locationURI) {
		super(name, locationURI);
	}

	@Override
	public void initializeURIMap(Map<URI, URI> uriMap) {
		if (!EMFPlugin.IS_ECLIPSE_RUNNING) {
			super.initializeURIMap(uriMap);
		}
		else {
			if (locationURI.isPlatformResource()) {
				URI resourceURI = locationURI;
				URI pluginURI = getPlatformPluginURI();
				uriMap.put(resourceURI, resourceURI);
				uriMap.put(pluginURI, resourceURI);
			}
		}
	}
}