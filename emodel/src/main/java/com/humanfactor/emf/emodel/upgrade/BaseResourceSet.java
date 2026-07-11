package com.humanfactor.emf.emodel.upgrade;

import java.util.List;

import org.eclipse.emf.ecore.resource.URIHandler;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;

import com.humanfactor.emf.util.TempURIHandler;

/**
 * A {@link ResourceSetImpl} with an {@link #init()} seam: subclasses override
 * {@link #populateRegistries()} to load their package/resource-factory registrations, and this base
 * front-loads a {@link TempURIHandler} onto the URI-handler chain (so {@code temp:} URIs used during
 * migration resolve). {@link UpgradingResourceSet} is the concrete upgrading subclass; this class
 * holds only the setup common to any evolution-aware resource set.
 */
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
