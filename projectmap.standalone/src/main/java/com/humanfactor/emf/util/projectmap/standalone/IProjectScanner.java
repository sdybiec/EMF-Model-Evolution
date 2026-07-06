package com.humanfactor.emf.util.projectmap.standalone;

import java.util.Map;

import org.eclipse.emf.common.util.URI;

public interface IProjectScanner {
	public Map<String, ? extends IProjectDescriptor> getProjectDescriptors();

	public IProjectDescriptor.Internal updateProjectDescriptor(URI genModelURI);
}
