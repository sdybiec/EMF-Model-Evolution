package com.humanfactor.emf.emodel.registry;

import java.util.HashMap;

import com.humanfactor.emf.emodel.EModelEvolution;

/**
 * Global implementation of {@link EModelEvolution.Registry}. Maps a model
 * instance's namespace URI to the {@link EModelEvolution} that describes its
 * evolution, resolving {@link EModelEvolution.Descriptor} wrappers to loaded
 * evolutions on demand and caching the result. Supports an optional delegate
 * registry for failed lookups.
 */
public class EModelEvolutionRegistry extends HashMap<String, Object> implements EModelEvolution.Registry {

	private static final long serialVersionUID = 1L;

	protected EModelEvolution.Registry delegateRegistry;

	public static EModelEvolution.Registry createGlobalRegistry() {
		return new EModelEvolutionRegistry();
	}

	public EModelEvolutionRegistry() {
		super();
	}

	public EModelEvolutionRegistry(EModelEvolution.Registry delegateRegistry) {
		this.delegateRegistry = delegateRegistry;
	}

	@Override
	public EModelEvolution getEModelEvolution(String nsURI) {
		Object evolution = get(nsURI);
		if (evolution instanceof EModelEvolution) {
			return (EModelEvolution) evolution;
		} else if (evolution instanceof EModelEvolution.Descriptor) {
			EModelEvolution result = ((EModelEvolution.Descriptor) evolution).getEModelEvolution();
			if (result != null) {
				put(nsURI, result);
			}
			return result;
		} else if (delegateRegistry != null) {
			return delegateRegistry.getEModelEvolution(nsURI);
		}
		return null;
	}

	@Override
	public boolean containsKey(Object key) {
		return super.containsKey(key) || (delegateRegistry != null && delegateRegistry.containsKey(key));
	}
}
