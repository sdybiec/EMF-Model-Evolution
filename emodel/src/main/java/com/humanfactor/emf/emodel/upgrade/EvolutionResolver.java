package com.humanfactor.emf.emodel.upgrade;

import com.humanfactor.emf.emodel.EModelEvolution;

/**
 * Resolves the {@link EModelEvolution} an {@link UpgradingResourceSet} upgrades against. Resolution is
 * deferred to {@link UpgradingResourceSet#init()} (and cached thereafter), so the source of the
 * evolution is a configuration choice, independent of when the resource set is constructed:
 *
 * <ul>
 *   <li><b>Caller-supplied</b> — {@link #of(EModelEvolution)}: use the evolution the caller already
 *       built or holds (the classic {@code new UpgradingResourceSet(evolution)} behavior).</li>
 *   <li><b>Global registry</b> — {@link #fromRegistry(String)}: look the evolution up from the global
 *       {@link EModelEvolution.Registry} by a version nsURI the consumer already knows, so the consumer
 *       needs no reference to the model's generated builder — it assumes the registries were populated
 *       (by Eclipse, {@code StandaloneProjectMap}, or {@code EModelUpgrades.registerScannedEvolutions}).</li>
 * </ul>
 *
 * Resolvers compose: {@link #firstAvailable(EvolutionResolver...)} builds a priority chain (e.g.
 * "prefer the registry, fall back to a caller-supplied evolution"). A resolver returns {@code null} to
 * signal "not available here", letting the next resolver in a chain try; {@code UpgradingResourceSet}
 * raises a clear error if every resolver yields {@code null}.
 */
public interface EvolutionResolver {

	/**
	 * Resolves the evolution, or returns {@code null} if this resolver cannot supply one (so a
	 * {@link #firstAvailable(EvolutionResolver...)} chain can fall through to the next).
	 */
	EModelEvolution resolve();

	/** A resolver that always returns the given, already-built evolution (the caller-supplied mode). */
	static EvolutionResolver of(final EModelEvolution evolution) {
		return new EvolutionResolver() {
			@Override
			public EModelEvolution resolve() {
				return evolution;
			}
		};
	}

	/**
	 * A resolver that looks the evolution up from the global {@link EModelEvolution.Registry} by the
	 * given version nsURI. Returns {@code null} when nothing is registered for that nsURI (so it can sit
	 * in a fallback chain); a standalone {@code UpgradingResourceSet} over it then reports the miss.
	 */
	static EvolutionResolver fromRegistry(final String versionNsUri) {
		return new EvolutionResolver() {
			@Override
			public EModelEvolution resolve() {
				return EModelEvolution.Registry.INSTANCE.getEModelEvolution(versionNsUri);
			}
		};
	}

	/**
	 * A resolver that supplies the single evolution registered in the global
	 * {@link EModelEvolution.Registry} — the common "exactly one model lineage" case, where the consumer
	 * needn't name any version nsURI (the zero-configuration default). Returns {@code null} when the
	 * registry is empty (so it can sit in a fallback chain); throws {@link IllegalStateException} when the
	 * registry holds more than one distinct lineage, since a default is then ambiguous — name one with
	 * {@link #fromRegistry(String)} instead. See {@link EModelEvolution.Registry#getEModelEvolution()}.
	 */
	static EvolutionResolver fromRegistry() {
		return new EvolutionResolver() {
			@Override
			public EModelEvolution resolve() {
				return EModelEvolution.Registry.INSTANCE.getEModelEvolution();
			}
		};
	}

	/**
	 * A resolver that returns the first non-{@code null} resolution among the given resolvers, in order
	 * — a priority chain. Returns {@code null} only if every delegate does.
	 */
	static EvolutionResolver firstAvailable(final EvolutionResolver... resolvers) {
		return new EvolutionResolver() {
			@Override
			public EModelEvolution resolve() {
				for (EvolutionResolver resolver : resolvers) {
					if (resolver == null) {
						continue;
					}
					EModelEvolution evolution = resolver.resolve();
					if (evolution != null) {
						return evolution;
					}
				}
				return null;
			}
		};
	}
}
