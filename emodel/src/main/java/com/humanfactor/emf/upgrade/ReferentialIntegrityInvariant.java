package com.humanfactor.emf.upgrade;

import java.util.Collection;
import java.util.Map;

import org.eclipse.emf.common.util.BasicDiagnostic;
import org.eclipse.emf.common.util.Diagnostic;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.util.EcoreUtil;

/**
 * A built-in {@link MigrationInvariant}: the migrated model must have <b>no unresolved cross-references</b> —
 * every reference target still resolves. A migration that drops an object another still points at, or rewrites
 * a reference to a target that no longer exists, leaves a dangling proxy that EMF's structural
 * {@code Diagnostician} does not flag; this catches that class of silent data-loss bug.
 */
public class ReferentialIntegrityInvariant implements MigrationInvariant {

	private static final String SOURCE = "com.humanfactor.emf.upgrade";

	@Override
	public String getName() {
		return "referential-integrity";
	}

	@Override
	public Diagnostic check(EObject upgraded) {
		BasicDiagnostic result = new BasicDiagnostic(SOURCE, 0,
				"Referential integrity of the migrated " + upgraded.eClass().getName(), new Object[] { upgraded });
		Map<EObject, Collection<EStructuralFeature.Setting>> unresolved =
				EcoreUtil.UnresolvedProxyCrossReferencer.find(upgraded);
		for (Map.Entry<EObject, Collection<EStructuralFeature.Setting>> entry : unresolved.entrySet()) {
			EObject proxy = entry.getKey();
			for (EStructuralFeature.Setting setting : entry.getValue()) {
				result.add(new BasicDiagnostic(Diagnostic.ERROR, SOURCE, 0,
						"Unresolved reference '" + setting.getEStructuralFeature().getName() + "' on a "
								+ setting.getEObject().eClass().getName() + " points at a missing "
								+ (proxy.eIsProxy() ? EcoreUtil.getURI(proxy) : proxy.eClass().getName()),
						new Object[] { setting.getEObject(), setting.getEStructuralFeature() }));
			}
		}
		return result;
	}
}
