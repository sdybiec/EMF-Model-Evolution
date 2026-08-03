package com.humanfactor.emf.upgrade;

import org.eclipse.emf.common.util.Diagnostic;
import org.eclipse.emf.ecore.EObject;

/**
 * An instance-level check run over a migrated model, complementing EMF's structural {@code Diagnostician}
 * (which asks "is the result a valid model?") with "did the migration preserve what it should?". Register
 * invariants on a {@link MigrationValidator}; each runs after every migration step and its findings fold into
 * the same {@link ValidationPolicy} — a violation is an {@link Diagnostic#ERROR} the {@code STRICT} policy
 * isolates and {@code WARN} logs.
 *
 * <p>The framework ships {@link ReferentialIntegrityInvariant} (no unresolved cross-references left behind);
 * applications add domain invariants (e.g. "every Book still has an author", "patron count is conserved") by
 * implementing this interface. Compare-against-a-golden checks can be expressed with
 * {@link InstanceComparison}.
 */
public interface MigrationInvariant {

	/** A short name for this invariant, used in diagnostics. */
	String getName();

	/**
	 * Checks {@code upgraded} (a fully-migrated model, contained in a resource) and returns a diagnostic —
	 * {@link Diagnostic#OK} severity when satisfied, otherwise a diagnostic (typically {@link Diagnostic#ERROR})
	 * whose children describe the violations. Never returns {@code null}.
	 */
	Diagnostic check(EObject upgraded);
}
