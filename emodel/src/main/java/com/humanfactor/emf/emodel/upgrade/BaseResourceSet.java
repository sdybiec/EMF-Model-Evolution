package com.humanfactor.emf.emodel.upgrade;

import java.util.List;

import org.eclipse.emf.ecore.resource.URIHandler;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;

import com.humanfactor.emf.util.TempURIHandler;

public class BaseResourceSet extends ResourceSetImpl {
	//private static Logger logger = LogManager.getLogger(BaseResourceSet.class);

	public BaseResourceSet() {
		super();
	}

	public void init() {
		populateRegistries();
		List<URIHandler> uriHandlers = getURIConverter().getURIHandlers();
		updateURIHandlers(uriHandlers);
	}

	protected void populateRegistries() {
	}

	protected void updateURIHandlers(List<URIHandler> uriHandlers) {
		// uriHandlers.add(0, new VFSURIHandlerImpl());
		uriHandlers.add(0, new TempURIHandler());
	}
}
