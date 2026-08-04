package com.humanfactor.emf.upgrade;

/**
 * Thrown when a migration is cancelled through its {@link org.eclipse.emf.common.util.Monitor} — the
 * caller called {@code monitor.setCanceled(true)} and the engine noticed at its next checkpoint (between
 * single-version steps, and before load/save). A chained upgrade of a large instance can run for a long
 * time; this lets an interactive or server caller stop it <b>promptly</b> instead of waiting for the whole
 * chain to finish.
 *
 * <p>It extends {@link ModelEvolutionException} so existing {@code throws}/{@code catch} clauses keep
 * working, but is a distinct type so a caller (e.g. a batch runner) can tell a deliberate cancellation
 * apart from a genuine failure.
 */
public class MigrationCancelledException extends ModelEvolutionException {

	private static final long serialVersionUID = 1L;

	public MigrationCancelledException(String message) {
		super(message);
	}
}
