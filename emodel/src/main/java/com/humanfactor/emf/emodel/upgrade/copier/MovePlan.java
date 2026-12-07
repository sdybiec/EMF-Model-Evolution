package com.humanfactor.emf.emodel.upgrade.copier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.XMLResource;

import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * The moves an L2 step ({@link MovePlanner}) plans: each object, at the step's source version, and the parent it
 * belongs under after the step, with the containment in the target version that holds it there. Moves are applied
 * in the order of the moved objects' IDs, whatever order they were planned in, so a model migrated whole and one
 * migrated partition by partition list moved objects in the same order.
 *
 * @since 1.3.0
 */
public final class MovePlan {

	private final List<Move> moves = new ArrayList<Move>();

	/**
	 * After the step, {@code object} is held by {@code newParent}'s containment {@code targetFeature}.
	 *
	 * @param object        an object of the root being planned, at the source version
	 * @param newParent     its new parent at the source version, in this partition or, as a proxy, another
	 * @param targetFeature the name of the containment in the target version
	 */
	public void move(EObject object, EObject newParent, String targetFeature) {
		moves.add(new Move(object, newParent, null, targetFeature));
	}

	/**
	 * After the step, {@code object} is held by the parent of {@code anchor} (at the target version), in its
	 * containment {@code targetFeature}: for a parent that can only be reached through a proxy, such as "the branch
	 * that holds this loan's book".
	 *
	 * @param object        an object of the root being planned, at the source version
	 * @param anchor        an object whose container is the new parent, in this partition or, as a proxy, another
	 * @param targetFeature the name of the containment in the target version
	 */
	public void moveToContainerOf(EObject object, EObject anchor, String targetFeature) {
		moves.add(new Move(object, null, anchor, targetFeature));
	}

	/** The moves, in the order they are applied. */
	public List<Move> getMoves() {
		List<Move> ordered = new ArrayList<Move>(moves);
		Collections.sort(ordered, Comparator.comparing(Move::getObjectId,
				Comparator.nullsLast(Comparator.naturalOrder())));
		return ordered;
	}

	/** Whether no move is planned. */
	public boolean isEmpty() {
		return moves.isEmpty();
	}

	/**
	 * Applies the moves to a migrated copy held in memory, keeping each moved object's ID and its contents' IDs.
	 *
	 * @param copyOf the copy of a source object, or {@code null} if it was not copied (it is in another document)
	 * @throws ModelEvolutionException if a moved object, or its new parent, is not in the copy, or the new parent
	 *                                 has no such containment for it
	 */
	public void apply(Function<EObject, EObject> copyOf) throws ModelEvolutionException {
		for (Move move : getMoves()) {
			EObject copy = copyOf.apply(move.object);
			if (copy == null) {
				throw new ModelEvolutionException("The step moves " + describe(move.object)
						+ ", which is not in the migrated copy");
			}
			EObject parent;
			if (move.newParent != null) {
				parent = copyOf.apply(move.newParent);
			} else {
				EObject anchor = copyOf.apply(move.anchor);
				parent = anchor == null ? null : anchor.eContainer();
			}
			if (parent == null) {
				throw new ModelEvolutionException("The step moves " + describe(move.object) + " under "
						+ describe(move.newParent != null ? move.newParent : move.anchor)
						+ (move.newParent != null ? "" : "'s container")
						+ ", which is not in the migrated copy: it is in another document. Migrate a partitioned"
						+ " model with the PartitionedMigrationDriver, which moves objects between partitions");
			}
			place(copy, parent, move.targetFeature);
		}
	}

	/**
	 * Puts {@code object} under {@code parent} in its containment {@code featureName}, keeping the IDs of the object
	 * and its contents. Does nothing if it is there already.
	 *
	 * @return whether it moved: {@code false} if it was there already
	 */
	public static boolean place(EObject object, EObject parent, String featureName) throws ModelEvolutionException {
		EStructuralFeature feature = parent.eClass().getEStructuralFeature(featureName);
		if (!(feature instanceof EReference) || !((EReference) feature).isContainment()) {
			throw new ModelEvolutionException("A " + parent.eClass().getName() + " has no containment "
					+ featureName + " to move " + describe(object) + " into");
		}
		if (!feature.getEType().isInstance(object)) {
			throw new ModelEvolutionException(parent.eClass().getName() + "." + featureName + " cannot hold "
					+ describe(object));
		}
		if (object.eContainer() == parent && object.eContainmentFeature() == feature
				|| feature.isMany() && holds(parent, (EReference) feature, object)) {
			return false;
		}
		Map<EObject, String> ids = ids(object);
		if (feature.isMany()) {
			@SuppressWarnings("unchecked")
			List<EObject> list = (List<EObject>) parent.eGet(feature, false);
			list.add(object);
		} else {
			parent.eSet(feature, object);
		}
		for (Map.Entry<EObject, String> entry : ids.entrySet()) {
			Resource resource = entry.getKey().eResource();
			if (resource instanceof XMLResource) {
				((XMLResource) resource).setID(entry.getKey(), entry.getValue());
			}
		}
		return true;
	}

	/**
	 * Whether {@code parent}'s {@code feature} holds {@code object}, or a proxy to it, which it does when the object
	 * roots a partition of its own and was loaded alone; read without resolving anything.
	 */
	private static boolean holds(EObject parent, EReference feature, EObject object) {
		String id = idOf(object);
		for (EObject held : ((org.eclipse.emf.ecore.util.InternalEList<EObject>) parent.eGet(feature, false))
				.basicList()) {
			if (held == object || id != null && held.eIsProxy() && id.equals(idOf(held))) {
				return true;
			}
		}
		return false;
	}

	private static Map<EObject, String> ids(EObject object) {
		Map<EObject, String> ids = new LinkedHashMap<EObject, String>();
		for (Iterator<EObject> it = EcoreUtil.getAllProperContents(Collections.singleton(object), false); it
				.hasNext();) {
			EObject each = it.next();
			String id = idOf(each);
			if (id != null) {
				ids.put(each, id);
			}
		}
		return ids;
	}

	/**
	 * {@code object}'s ID: its resource's, or, for a proxy, its URI's fragment, which is the ID in a partitioned
	 * model's links. {@code null} if it has none.
	 */
	public static String idOf(EObject object) {
		if (object == null) {
			return null;
		}
		if (object.eIsProxy()) {
			return ((org.eclipse.emf.ecore.InternalEObject) object).eProxyURI().fragment();
		}
		Resource resource = object.eResource();
		return resource instanceof XMLResource ? ((XMLResource) resource).getID(object) : null;
	}

	private static String describe(EObject object) {
		String id = idOf(object);
		return "the " + object.eClass().getName() + (id == null ? "" : " " + id);
	}

	/** One planned move. */
	public static final class Move {
		private final EObject object;
		private final EObject newParent;
		private final EObject anchor;
		private final String targetFeature;

		Move(EObject object, EObject newParent, EObject anchor, String targetFeature) {
			if (object == null || (newParent == null && anchor == null) || targetFeature == null) {
				throw new IllegalArgumentException("A move needs an object, a new parent or anchor, and a feature");
			}
			this.object = object;
			this.newParent = newParent;
			this.anchor = anchor;
			this.targetFeature = targetFeature;
		}

		/** The object that moves, at the source version. */
		public EObject getObject() {
			return object;
		}

		/** Its new parent at the source version, or {@code null} if the move names an anchor. */
		public EObject getNewParent() {
			return newParent;
		}

		/** The object whose container is the new parent, or {@code null} if the move names the parent. */
		public EObject getAnchor() {
			return anchor;
		}

		/** The containment, in the target version, that holds the object after the move. */
		public String getTargetFeature() {
			return targetFeature;
		}

		/** The moved object's ID, if it has one. */
		public String getObjectId() {
			return idOf(object);
		}
	}
}
