package com.humanfactor.emf.emodel.outofcore;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.util.InternalEList;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;
import com.humanfactor.emf.emodel.upgrade.copier.NameMatchingVersionCopier;
import com.humanfactor.emf.emodel.upgrade.copier.UpgradeProblem;

/**
 * A {@link NameMatchingVersionCopier} with a <em>partition-scoped</em> mode, the design's §5.1. Out of that mode it
 * is the stock copier, which is what the full-DOM path uses. In it, set by the out-of-core driver with
 * {@link #enterPartitionScope}, the copier copies one Tessera partition without ever loading another:
 * <ul>
 * <li>it never resolves a proxy: fragmenting containment is read through the list's basic view and
 * cross-references with {@code resolveProxies = false};</li>
 * <li>each proxy it meets is <em>translated</em>: replaced by a proxy of the matching class in the next version
 * ({@link #getTarget(EClass)}, the same name matching as for real objects) with the same {@code eProxyURI};</li>
 * <li>the partition root's container, a proxy into the parent partition, is carried across the same way, so the
 * migrated file keeps its {@code href} to its parent.</li>
 * </ul>
 * A step that reads other partitions (an L1 step) does so through {@link #neighbour(EObject)}, which goes to the
 * driver's {@link NeighbourReader}. A step's per-object work goes in {@link #migrateObject}, which runs, in both
 * modes, for every real (non-proxy) object after the references are copied.
 * <p>
 * Spike code: in a real implementation this is a mode of {@code VersionCopier} itself.
 */
public abstract class PartitionScopedVersionCopier extends NameMatchingVersionCopier {

	private static final long serialVersionUID = 1L;

	private boolean partitionScoped;
	private transient NeighbourReader neighbours;
	private transient EObject partitionRoot;
	private final transient Map<URI, EObject> translated = new HashMap<URI, EObject>();
	private transient MetadataExtractor extractor;

	protected PartitionScopedVersionCopier(EModel targetEModel) {
		super(targetEModel);
	}

	/**
	 * Switches this copier to partition-scoped copying. {@code neighbours} may be {@code null} for a step that
	 * reads nothing beyond its partition; an L1 step that meets a proxy then fails, naming the proxy.
	 */
	public void enterPartitionScope(NeighbourReader neighbours) {
		this.partitionScoped = true;
		this.resolveProxies = false;
		this.neighbours = neighbours;
	}

	public boolean isPartitionScoped() {
		return partitionScoped;
	}

	/** How many distinct proxies this copier translated into the next version. */
	public int getTranslatedProxyCount() {
		return translated.size();
	}

	@Override
	protected MetadataExtractor getMetadataExtractor() {
		if (extractor == null) {
			// nsURI shape http://<host>/<packageId>/<version>.
			extractor = new URISegmentMetadataExtractor(0, 0, 1, "http");
		}
		return extractor;
	}

	@Override
	public void finalize(EObject sourceEObject, EObject copiedEObject) {
		// Nothing per root: the per-object work is in migrateObject.
	}

	@Override
	public EObject copy(EObject eObject) {
		boolean top = partitionRoot == null;
		if (top) {
			partitionRoot = eObject;
		}
		EObject copy = super.copy(eObject);
		if (top && partitionScoped && copy != null) {
			carryForeignContainer(eObject, copy);
		}
		return copy;
	}

	@Override
	protected void copyContainment(EReference reference, EObject eObject, EObject copyEObject) {
		if (!partitionScoped) {
			super.copyContainment(reference, eObject, copyEObject);
			return;
		}
		if (!eObject.eIsSet(reference)) {
			return;
		}
		EStructuralFeature.Setting setting = getTarget(reference, eObject, copyEObject);
		if (setting == null) {
			return;
		}
		Object value = eObject.eGet(reference, false);
		if (reference.isMany()) {
			// The basic list holds a child in another partition as the proxy it is; copy() turns that into a proxy
			// of the next version's class with the same URI (Copier.copyProxyURI).
			@SuppressWarnings("unchecked")
			List<EObject> children = ((InternalEList<EObject>) value).basicList();
			setting.set(copyAll(children));
		} else {
			setting.set(value == null ? null : copy((EObject) value));
		}
	}

	@Override
	protected void copyReference(EReference reference, EObject eObject, EObject copyEObject) {
		if (!partitionScoped) {
			super.copyReference(reference, eObject, copyEObject);
			return;
		}
		if (reference.isContainer() || !eObject.eIsSet(reference)) {
			return;
		}
		EStructuralFeature.Setting setting = getTarget(reference, eObject, copyEObject);
		if (setting == null) {
			return;
		}
		Object value = eObject.eGet(reference, false);
		if (reference.isMany()) {
			@SuppressWarnings("unchecked")
			InternalEList<EObject> source = (InternalEList<EObject>) value;
			@SuppressWarnings("unchecked")
			InternalEList<EObject> target = (InternalEList<EObject>) setting;
			boolean bidirectional = reference.getEOpposite() != null;
			int index = 0;
			for (Iterator<EObject> it = source.basicIterator(); it.hasNext();) {
				EObject counterpart = counterpart(it.next(), eObject, reference);
				// Only basic* operations on the target: its resolving indexOf/contains/move(int, Object) would
				// try to resolve the translated proxies already in it.
				int position = bidirectional ? target.basicIndexOf(counterpart) : -1;
				if (position == -1) {
					target.addUnique(index, counterpart);
				} else if (position != index) {
					target.move(index, position);
				}
				++index;
			}
		} else {
			setting.set(value == null ? null : counterpart((EObject) value, eObject, reference));
		}
	}

	@Override
	public void copyReferences() {
		super.copyReferences();
		for (Map.Entry<EObject, EObject> entry : entrySet()) {
			if (!entry.getKey().eIsProxy()) {
				migrateObject(entry.getKey(), entry.getValue());
			}
		}
	}

	/**
	 * The step's per-object work, run for every real object after its references are copied. {@code source} is at
	 * the step's source version, {@code copy} at its target version. The default does nothing.
	 */
	protected void migrateObject(EObject source, EObject copy) {
	}

	/**
	 * The object a proxy in this partition names, read from its own partition at the step's source version. For an
	 * object in this partition (or any non-proxy) it is the object itself. Only for L1 steps.
	 */
	protected EObject neighbour(EObject object) {
		if (object == null || !object.eIsProxy()) {
			return object;
		}
		if (!partitionScoped) {
			// Full-DOM: resolve as the stock engine would.
			return EcoreUtil.resolve(object, partitionRoot);
		}
		if (neighbours == null) {
			throw new IllegalStateException("Step reads " + EcoreUtil.getURI(object)
					+ " in another partition, but runs without a neighbour reader: declare it L1");
		}
		return neighbours.resolve(object);
	}

	/** The counterpart, in the copy, of {@code referenced}: its copy, or a translated proxy. */
	private EObject counterpart(EObject referenced, EObject owner, EReference reference) {
		EObject copy = get(referenced);
		if (copy != null) {
			return copy;
		}
		if (referenced.eIsProxy()) {
			return translate(referenced);
		}
		// Loaded on its own, a partition reaches everything outside it through proxies. A real object here that
		// was not copied means a reference left the partition some other way.
		String message = "Reference " + owner.eClass().getName() + "." + reference.getName()
				+ " leaves the partition to an object that is neither in it nor a proxy: " + referenced;
		error(new UpgradeProblem(message, targetEModel));
		throw new IllegalStateException(message);
	}

	/** A proxy of the next version's matching class, with the same URI; one per URI. */
	private EObject translate(EObject proxy) {
		URI uri = ((InternalEObject) proxy).eProxyURI();
		EObject result = translated.get(uri);
		if (result == null) {
			EClass targetClass = getTarget(proxy.eClass());
			if (targetClass == null) {
				throw new IllegalStateException("No class in " + targetEModel.getVersionId() + " for proxy "
						+ uri + " of class " + proxy.eClass().getName());
			}
			result = EcoreUtil.create(targetClass);
			((InternalEObject) result).eSetProxyURI(uri);
			translated.put(uri, result);
		}
		return result;
	}

	/**
	 * A partition's root is contained, across the resource boundary, by an object in its parent partition; loaded
	 * alone, that container is a proxy. Give the copy a translated proxy as its container, without the inverse
	 * add, so the migrated file keeps the reference to its parent.
	 */
	private void carryForeignContainer(EObject source, EObject copy) {
		InternalEObject container = ((InternalEObject) source).eInternalContainer();
		if (container == null || !container.eIsProxy()) {
			return;
		}
		EReference containment = source.eContainmentFeature(); // reads the container's class, never resolves
		EObject targetContainer = translate(container);
		EReference targetContainment = (EReference) getTarget(containment);
		if (targetContainment == null) {
			throw new IllegalStateException("No containment in " + targetEModel.getVersionId() + " for "
					+ containment.getEContainingClass().getName() + "." + containment.getName());
		}
		EReference opposite = targetContainment.getEOpposite();
		int featureId = opposite != null ? copy.eClass().getFeatureID(opposite)
				: InternalEObject.EOPPOSITE_FEATURE_BASE - targetContainer.eClass().getFeatureID(targetContainment);
		((InternalEObject) copy).eBasicSetContainer((InternalEObject) targetContainer, featureId, null);
	}
}
