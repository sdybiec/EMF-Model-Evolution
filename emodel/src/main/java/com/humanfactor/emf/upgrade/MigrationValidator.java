package com.humanfactor.emf.upgrade;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.BasicDiagnostic;
import org.eclipse.emf.common.util.Diagnostic;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.util.EObjectValidator;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.util.Diagnostician;

/**
 * The post-migration validation stage of the upgrade pipeline: runs EMF's {@link Diagnostician}
 * over a migrated model and applies a {@link ValidationPolicy}. It turns "the migration ran"
 * into "the migration produced a structurally valid model" — required features set, bounds
 * respected, enum values legal, plus any generated {@code EValidator} constraints.
 *
 * <p>Reusable outside the pipeline (e.g. by the batch upgrade tool): call {@link #validate}
 * on any {@link EObject}.
 */
public class MigrationValidator {

	private static final Logger logger = LoggerFactory.getLogger(MigrationValidator.class);

	private static final String SOURCE = "com.humanfactor.emf.upgrade";

	private ValidationPolicy policy = ValidationPolicy.WARN;
	private Diagnostic lastDiagnostic;
	private final List<MigrationInvariant> invariants = new ArrayList<MigrationInvariant>();

	public ValidationPolicy getPolicy() {
		return policy;
	}

	/**
	 * Registers an instance-level {@link MigrationInvariant} to run (in addition to EMF's structural
	 * validation) on every {@link #validate} call. Its findings fold into the same {@link ValidationPolicy}.
	 */
	public MigrationValidator addInvariant(MigrationInvariant invariant) {
		if (invariant != null) {
			invariants.add(invariant);
		}
		return this;
	}

	/** The registered instance-level invariants. */
	public List<MigrationInvariant> getInvariants() {
		return invariants;
	}

	public MigrationValidator setPolicy(ValidationPolicy policy) {
		this.policy = policy == null ? ValidationPolicy.OFF : policy;
		return this;
	}

	/** The diagnostic from the most recent {@link #validate} call (null if none / policy OFF). */
	public Diagnostic getLastDiagnostic() {
		return lastDiagnostic;
	}

	/**
	 * Validates {@code eObject} per the current policy. Returns the diagnostic (null under
	 * {@link ValidationPolicy#OFF}); under {@link ValidationPolicy#STRICT} throws when the model
	 * has an error-level diagnostic.
	 */
	public Diagnostic validate(EObject eObject) throws ModelValidationException {
		return validate(eObject, false);
	}

	/**
	 * As {@link #validate(EObject)}, for one document of several when {@code referencesToOtherDocuments} is true:
	 * references from it into other documents are not resolved, so validating loads no other document, and are not
	 * reported as unresolved. A reference that dangles within the document is still reported.
	 *
	 * @since 1.1.0
	 */
	public Diagnostic validate(EObject eObject, boolean referencesToOtherDocuments) throws ModelValidationException {
		if (policy == ValidationPolicy.OFF || eObject == null) {
			lastDiagnostic = null;
			return null;
		}
		// EMF structural validation plus any registered instance-level invariants, folded into one
		// diagnostic so the policy applies to both.
		BasicDiagnostic diagnostic = new BasicDiagnostic(SOURCE, 0,
				"Post-migration checks for " + eObject.eClass().getName(), new Object[] { eObject });
		diagnostic.merge(referencesToOtherDocuments ? validateWithoutLoading(eObject) : Diagnostician.INSTANCE.validate(eObject));
		for (MigrationInvariant invariant : invariants) {
			Diagnostic invariantResult = invariant.check(eObject);
			if (invariantResult != null && invariantResult.getSeverity() != Diagnostic.OK) {
				diagnostic.merge(invariantResult);
			}
		}
		lastDiagnostic = diagnostic;

		if (diagnostic.getSeverity() >= Diagnostic.WARNING) {
			String summary = "Post-migration validation " + severityName(diagnostic.getSeverity()) + " for "
					+ eObject.eClass().getName() + " (" + countLeaves(diagnostic) + " issue(s)): "
					+ firstMessage(diagnostic);
			if (diagnostic.getSeverity() >= Diagnostic.ERROR && policy == ValidationPolicy.STRICT) {
				throw new ModelValidationException(summary, diagnostic);
			}
			logger.warn(summary);
		}
		return diagnostic;
	}

	/**
	 * EMF's validation of {@code eObject} with its resource out of its resource set, so that no proxy can be
	 * resolved by loading another document, and without the findings that a proxy into another document is
	 * unresolved.
	 */
	private static Diagnostic validateWithoutLoading(EObject eObject) {
		Resource resource = eObject.eResource();
		ResourceSet resourceSet = resource == null ? null : resource.getResourceSet();
		int index = resourceSet == null ? -1 : resourceSet.getResources().indexOf(resource);
		if (index >= 0) {
			resourceSet.getResources().remove(index);
		}
		try {
			return withoutProxiesIntoOtherDocuments(Diagnostician.INSTANCE.validate(eObject), resource);
		} finally {
			if (index >= 0) {
				resourceSet.getResources().add(index, resource);
			}
		}
	}

	private static Diagnostic withoutProxiesIntoOtherDocuments(Diagnostic diagnostic, Resource home) {
		BasicDiagnostic kept = new BasicDiagnostic(diagnostic.getSource(), diagnostic.getCode(),
				diagnostic.getMessage(), diagnostic.getData().toArray());
		for (Diagnostic child : diagnostic.getChildren()) {
			if (!isProxyIntoAnotherDocument(child, home)) {
				kept.add(child.getChildren().isEmpty() ? child : withoutProxiesIntoOtherDocuments(child, home));
			}
		}
		return kept;
	}

	/**
	 * Whether the finding is about a reference into another document, which this validation cannot check without
	 * loading it: a proxy that does not resolve, or an opposite that is not paired because its other end is in
	 * another document (as a proxy, or as an object the caller loaded).
	 */
	private static boolean isProxyIntoAnotherDocument(Diagnostic diagnostic, Resource home) {
		if (!EObjectValidator.DIAGNOSTIC_SOURCE.equals(diagnostic.getSource())) {
			return false;
		}
		List<?> data = diagnostic.getData();
		switch (diagnostic.getCode()) {
			case EObjectValidator.EOBJECT__EVERY_PROXY_RESOLVES:
				for (Object datum : data) {
					if (datum instanceof InternalEObject && ((InternalEObject) datum).eIsProxy()) {
						return isInAnotherDocument((InternalEObject) datum, home);
					}
				}
				return false;
			case EObjectValidator.EOBJECT__EVERY_BIDIRECTIONAL_REFERENCE_IS_PAIRED:
				// data: the object, its reference, the object at the other end, the opposite reference
				return data.size() > 2 && data.get(2) instanceof InternalEObject
						&& isInAnotherDocument((InternalEObject) data.get(2), home);
			default:
				return false;
		}
	}

	private static boolean isInAnotherDocument(InternalEObject object, Resource home) {
		if (home == null || home.getURI() == null) {
			return object.eIsProxy();
		}
		if (object.eIsProxy()) {
			return !object.eProxyURI().trimFragment().equals(home.getURI());
		}
		Resource resource = object.eResource();
		return resource != null && resource != home;
	}

	/** Counts the leaf issues across the merged diagnostic tree (children of children). */
	private static int countLeaves(Diagnostic diagnostic) {
		int count = 0;
		for (Diagnostic child : diagnostic.getChildren()) {
			count += child.getChildren().isEmpty() ? 1 : child.getChildren().size();
		}
		return count == 0 ? diagnostic.getChildren().size() : count;
	}

	private static String severityName(int severity) {
		switch (severity) {
			case Diagnostic.ERROR:
				return "ERROR";
			case Diagnostic.WARNING:
				return "WARNING";
			default:
				return "OK";
		}
	}

	/** The message of the first warning-or-worse leaf in the (possibly nested) diagnostic tree. */
	private static String firstMessage(Diagnostic diagnostic) {
		if (diagnostic.getChildren().isEmpty()) {
			return diagnostic.getMessage();
		}
		for (Diagnostic child : diagnostic.getChildren()) {
			if (child.getSeverity() >= Diagnostic.WARNING) {
				return child.getChildren().isEmpty() ? child.getMessage() : firstMessage(child);
			}
		}
		return diagnostic.getChildren().get(0).getMessage();
	}
}
