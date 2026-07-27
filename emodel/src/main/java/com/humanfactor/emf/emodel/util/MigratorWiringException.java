package com.humanfactor.emf.emodel.util;

import java.util.List;

/**
 * Thrown by {@link ResourceEvolutionSource#wireMigratorsByClassName} in its default (fail-hard) mode
 * when a {@code .evolution} snapshot <b>declares</b> a migrator class ({@code migratorClassName}) that
 * cannot be resolved and instantiated on the runtime classpath.
 *
 * <p>This is the read path's guard against a silent wrong answer: a declared-but-missing migrator would
 * otherwise drop an upgrade step unnoticed, leaving an instance partially migrated. If a migrator is
 * genuinely optional in some runtime, wire leniently
 * ({@link ResourceEvolutionSource#wireMigratorsByClassName(com.humanfactor.emf.emodel.EModelEvolution, ClassLoader, boolean)}
 * with {@code false}); do not silence this in the default path. Unchecked so it surfaces through
 * {@code ResourceEvolutionSource.load} without widening checked-exception signatures.
 */
public class MigratorWiringException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final List<String> unresolvable;

	public MigratorWiringException(String message, List<String> unresolvable) {
		super(message);
		this.unresolvable = unresolvable;
	}

	/** The declared migrator classes that could not be wired, each with the failure that stopped it. */
	public List<String> getUnresolvable() {
		return unresolvable;
	}
}
