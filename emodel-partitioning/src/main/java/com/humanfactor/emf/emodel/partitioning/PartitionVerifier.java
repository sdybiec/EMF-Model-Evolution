package com.humanfactor.emf.emodel.partitioning;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EClassifier;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.util.InternalEList;
import org.eclipse.emf.ecore.xmi.XMLResource;

/**
 * Checks a partitioned model one partition at a time, never loading the whole model, so it can check models too
 * large to load. Its memory is one partition plus that partition's outgoing links, about what the out-of-core
 * migration itself needs. {@link PartitionedMigrationDriver} runs it on the staged model before publishing
 * ({@link PartitionedMigrationDriver.Options#verify}); it can also check any model in Tessera's directory layout.
 * <p>
 * It makes two passes over the partitions. The first reads each partition alone, without resolving a proxy, and
 * <ul>
 * <li>adds the partition's objects to a {@link Fingerprint}: counts per class, and order-independent checksums of
 * every attribute value and every link, keyed by object ID, so the fingerprint does not depend on where the
 * partition boundaries fall;</li>
 * <li>checks every link that stays in the partition: the target's class conforms, the {@code eOpposite} points
 * back, and any {@link Join} holds;</li>
 * <li>runs the {@link LocalCheck}s on each object;</li>
 * <li>and spills every link that leaves the partition to a file per target partition.</li>
 * </ul>
 * The second reads each partition alone again, with its spill file, and checks the links that arrive there: the
 * target exists, it is at the version the link's proxy names, its class conforms to the proxy's, the
 * {@code eOpposite} (or, for a partition root, the containment in its parent) points back, and any {@link Join}
 * holds. A spill file for a partition that does not exist is a set of dangling links.
 *
 * @since 1.1.0
 */
public final class PartitionVerifier {

	/** At most this many problems are kept, as text; {@link Result#problemCount} counts them all. */
	static final int MAX_PROBLEMS = 50;

	/**
	 * An expected equality across a reference, for a step that copies a value from another object (an L1 step):
	 * on every {@code sourceClass} object, {@code sourceAttribute} equals the {@code targetAttribute} of the object
	 * its {@code reference} names, wherever that object is. A version whose class has no {@code sourceAttribute}
	 * is not checked.
	 */
	public static final class Join {
		final String sourceClass;
		final String reference;
		final String sourceAttribute;
		final String targetAttribute;

		public Join(String sourceClass, String reference, String sourceAttribute, String targetAttribute) {
			this.sourceClass = sourceClass;
			this.reference = reference;
			this.sourceAttribute = sourceAttribute;
			this.targetAttribute = targetAttribute;
		}
	}

	/** A check of one object on its own: a problem, or {@code null}. */
	public interface LocalCheck {
		String check(EObject object);
	}

	/**
	 * Counts per class and checksums per attribute and per reference, each keyed {@code Class.feature}. Each
	 * checksum is a sum (modulo 2<sup>64</sup>) of a hash of the object's ID, the position in the feature and the
	 * value (an attribute's value, or a link's target ID), so it is independent of the order in which partitions
	 * and objects are read, and of which links cross a partition boundary.
	 */
	public static final class Fingerprint {
		final Map<String, Long> counts = new TreeMap<String, Long>();
		final Map<String, Long> attributes = new TreeMap<String, Long>();
		final Map<String, Long> links = new TreeMap<String, Long>();

		void count(String eClass) {
			counts.merge(eClass, 1L, Long::sum);
		}

		void attribute(String key, String id, int index, String value) {
			attributes.merge(key, hash(id, Integer.toString(index), value), Long::sum);
		}

		void link(String key, String id, int index, String target) {
			links.merge(key, hash(id, Integer.toString(index), target), Long::sum);
		}

		/** A copy with feature {@code Class.from} renamed {@code Class.to}, for a chain that renames it. */
		public Fingerprint renamed(String from, String to) {
			Fingerprint copy = copy();
			for (Map<String, Long> map : Arrays.asList(copy.attributes, copy.links)) {
				Long value = map.remove(from);
				if (value != null) {
					map.put(to, value);
				}
			}
			return copy;
		}

		/** A copy without the given {@code Class.feature} keys, for features a chain adds or changes. */
		public Fingerprint without(String... keys) {
			Fingerprint copy = copy();
			for (String key : keys) {
				copy.attributes.remove(key);
				copy.links.remove(key);
			}
			return copy;
		}

		private Fingerprint copy() {
			Fingerprint copy = new Fingerprint();
			copy.counts.putAll(counts);
			copy.attributes.putAll(attributes);
			copy.links.putAll(links);
			return copy;
		}

		/** Every line on which the two differ; empty if they are equal. */
		public List<String> differences(Fingerprint other) {
			List<String> differences = new ArrayList<String>();
			Map<String, String> mine = lines();
			Map<String, String> theirs = other.lines();
			Set<String> keys = new java.util.TreeSet<String>(mine.keySet());
			keys.addAll(theirs.keySet());
			for (String key : keys) {
				if (!Objects.equals(mine.get(key), theirs.get(key))) {
					differences.add(key + ": " + mine.get(key) + " vs " + theirs.get(key));
				}
			}
			return differences;
		}

		/** The fingerprint as sorted {@code kind key = value} lines. */
		Map<String, String> lines() {
			Map<String, String> lines = new TreeMap<String, String>();
			counts.forEach((k, v) -> lines.put("count " + k, Long.toString(v)));
			attributes.forEach((k, v) -> lines.put("attribute " + k, Long.toHexString(v)));
			links.forEach((k, v) -> lines.put("link " + k, Long.toHexString(v)));
			return lines;
		}

		public void write(Path file) throws IOException {
			List<String> out = new ArrayList<String>();
			lines().forEach((k, v) -> out.add(k + " = " + v));
			Files.write(file, out, StandardCharsets.UTF_8);
		}

		public static Fingerprint read(Path file) throws IOException {
			Fingerprint fingerprint = new Fingerprint();
			for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
				int space = line.indexOf(' ');
				int equals = line.lastIndexOf(" = ");
				String kind = line.substring(0, space);
				String key = line.substring(space + 1, equals);
				String value = line.substring(equals + 3);
				if ("count".equals(kind)) {
					fingerprint.counts.put(key, Long.parseLong(value));
				} else {
					("attribute".equals(kind) ? fingerprint.attributes : fingerprint.links).put(key,
							Long.parseUnsignedLong(value, 16));
				}
			}
			return fingerprint;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Fingerprint && lines().equals(((Fingerprint) other).lines());
		}

		@Override
		public int hashCode() {
			return lines().hashCode();
		}

		@Override
		public String toString() {
			return lines().toString();
		}
	}

	/** What a check found. */
	public static final class Result {
		public final Fingerprint fingerprint = new Fingerprint();
		public final List<String> problems = new ArrayList<String>();
		public long problemCount;
		public int partitions;
		public long objects;
		public long localLinks;
		public long crossPartitionLinks;
		public long joinsChecked;
		/** The partition with the most objects. */
		public String largestPartition;
		public long largestPartitionObjects;
		/** The partition with the most links to other partitions: the model's hub, if it has one. */
		public String busiestPartition;
		public long busiestPartitionLinks;

		void problem(String problem) {
			problemCount++;
			if (problems.size() < MAX_PROBLEMS) {
				problems.add(problem);
			}
		}

		@Override
		public String toString() {
			return "partitions=" + partitions + " objects=" + objects + " localLinks=" + localLinks
					+ " crossPartitionLinks=" + crossPartitionLinks + " joinsChecked=" + joinsChecked
					+ " largestPartition=" + largestPartition + " (" + largestPartitionObjects + " objects)"
					+ " busiestPartition=" + busiestPartition + " (" + busiestPartitionLinks + " outgoing links)"
					+ " problems=" + problemCount;
		}
	}

	private enum Kind {
		/** A non-containment reference to an object in another partition. */
		REFERENCE,
		/** A containment reference to the root of another partition. */
		CONTAINMENT,
		/** A partition root's reference to its container, in another partition. */
		CONTAINER
	}

	/** A link that leaves its partition, spilled to its target's file. */
	private static final class Link {
		Kind kind;
		String sourceFile;
		String sourceId;
		String sourceClass;
		String feature;
		String targetId;
		String proxyNsURI;
		String proxyClass;
		String opposite;
		String joinSource;
		String joinAttribute;
		String joinExpected;

		void write(DataOutputStream out) throws IOException {
			out.writeByte(kind.ordinal());
			for (String s : new String[] { sourceFile, sourceId, sourceClass, feature, targetId, proxyNsURI, proxyClass,
					opposite, joinSource, joinAttribute, joinExpected }) {
				out.writeBoolean(s != null);
				if (s != null) {
					out.writeUTF(s);
				}
			}
		}

		static Link read(DataInputStream in) throws IOException {
			int kind;
			try {
				kind = in.readByte();
			} catch (EOFException end) {
				return null;
			}
			Link link = new Link();
			link.kind = Kind.values()[kind];
			String[] s = new String[11];
			for (int i = 0; i < s.length; i++) {
				s[i] = in.readBoolean() ? in.readUTF() : null;
			}
			link.sourceFile = s[0];
			link.sourceId = s[1];
			link.sourceClass = s[2];
			link.feature = s[3];
			link.targetId = s[4];
			link.proxyNsURI = s[5];
			link.proxyClass = s[6];
			link.opposite = s[7];
			link.joinSource = s[8];
			link.joinAttribute = s[9];
			link.joinExpected = s[10];
			return link;
		}

		String describe() {
			return sourceClass + "." + feature + " of " + sourceFile + "#" + sourceId;
		}
	}

	private static final String NULL = "\u0000null";

	private final Supplier<ResourceSet> resourceSets;
	private final List<Join> joins = new ArrayList<Join>();
	private final List<LocalCheck> localChecks = new ArrayList<LocalCheck>();

	/** @param resourceSets a fresh resource set for each partition, able to load every version of the model */
	public PartitionVerifier(Supplier<ResourceSet> resourceSets) {
		this.resourceSets = resourceSets;
	}

	/** Adds a value check across a reference, such as one an L1 step copied; returns this verifier. */
	public PartitionVerifier join(Join join) {
		joins.add(join);
		return this;
	}

	/** Adds a check of each object on its own; returns this verifier. */
	public PartitionVerifier localCheck(LocalCheck check) {
		localChecks.add(check);
		return this;
	}

	/**
	 * Checks the model under {@code base} (Tessera's layout, {@code base/partitions/*.xmi}), spilling links to
	 * {@code spill}, which it empties first and deletes after.
	 */
	public Result check(Path base, Path spill) throws IOException {
		Result result = new Result();
		PartitionedMigrationDriver.deleteRecursively(spill);
		Files.createDirectories(spill);
		List<Path> partitions = PartitionedMigrationDriver.listPartitions(base);
		result.partitions = partitions.size();
		for (Path partition : partitions) {
			scan(partition, spill, result);
		}
		checkUniqueIds(spill, result);
		Set<String> names = new HashSet<String>();
		for (Path partition : partitions) {
			names.add(partition.getFileName().toString());
			Path links = spill.resolve(partition.getFileName() + ".links");
			if (Files.exists(links)) {
				verifyIncoming(partition, links, result);
			}
		}
		try (DirectoryStream<Path> files = Files.newDirectoryStream(spill, "*.links")) {
			for (Path links : files) {
				String spilled = links.getFileName().toString();
				String target = spilled.substring(0, spilled.length() - ".links".length());
				if (!names.contains(target)) {
					forEachLink(links, link -> result.problem("dangling: " + link.describe() + " names "
							+ target + "#" + link.targetId + ", and there is no partition " + target));
				}
			}
		}
		PartitionedMigrationDriver.deleteRecursively(spill);
		return result;
	}

	/** IDs are spilled to this many files by hash, so that finding duplicates holds a fraction of them at once. */
	private static final int ID_BUCKETS = 64;

	private static int bucket(String id) {
		return Math.floorMod(id.hashCode(), ID_BUCKETS);
	}

	/**
	 * Every ID is in one partition only. An ID in two is an object a step copied or moved into another partition:
	 * the work of an L2 or L3 step, which the out-of-core path does not run.
	 */
	private static void checkUniqueIds(Path spill, Result result) throws IOException {
		for (int b = 0; b < ID_BUCKETS; b++) {
			Path bucket = spill.resolve("ids-" + b + ".txt");
			if (!Files.exists(bucket)) {
				continue;
			}
			Map<String, String> seen = new HashMap<String, String>();
			for (String line : Files.readAllLines(bucket, StandardCharsets.UTF_8)) {
				int tab = line.indexOf('\t');
				String id = line.substring(0, tab);
				String file = line.substring(tab + 1);
				String first = seen.putIfAbsent(id, file);
				if (first != null) {
					result.problem("duplicate ID: " + id + " is in " + first
							+ (first.equals(file) ? " twice" : " and in " + file)
							+ "; an object copied or moved between partitions needs an L2 or L3 step");
				}
			}
			Files.delete(bucket);
		}
	}

	/** The first pass over one partition. */
	private void scan(Path partition, Path spill, Result result) throws IOException {
		String file = partition.getFileName().toString();
		Resource resource = load(partition, result);
		if (resource == null) {
			return;
		}
		Map<String, List<Link>> outgoing = new HashMap<String, List<Link>>();
		Map<Integer, List<String>> ids = new HashMap<Integer, List<String>>();
		long objects = 0;
		long crossLinksBefore = result.crossPartitionLinks;
		Deque<EObject> pending = new ArrayDeque<EObject>(resource.getContents());
		while (!pending.isEmpty()) {
			EObject object = pending.pop();
			objects++;
			String id = id(object);
			if (id == null) {
				result.problem("no ID: a " + object.eClass().getName() + " in " + file);
				continue;
			}
			ids.computeIfAbsent(bucket(id), k -> new ArrayList<String>()).add(id);
			EClass eClass = object.eClass();
			result.fingerprint.count(eClass.getName());
			for (EAttribute attribute : eClass.getEAllAttributes()) {
				if (!object.eIsSet(attribute)) {
					continue;
				}
				String key = eClass.getName() + "." + attribute.getName();
				if (attribute.isMany()) {
					int index = 0;
					for (Object value : (List<?>) object.eGet(attribute)) {
						result.fingerprint.attribute(key, id, index++, string(attribute, value));
					}
				} else {
					result.fingerprint.attribute(key, id, -1, string(attribute, object.eGet(attribute)));
				}
			}
			for (EReference reference : eClass.getEAllReferences()) {
				if (reference.isContainer() || !object.eIsSet(reference)) {
					continue;
				}
				String key = eClass.getName() + "." + reference.getName();
				int index = reference.isMany() ? 0 : -1;
				for (EObject target : targets(object, reference)) {
					boolean proxy = target.eIsProxy();
					String targetId = proxy ? ((InternalEObject) target).eProxyURI().fragment() : id(target);
					result.fingerprint.link(key, id, index, targetId);
					if (reference.isMany()) {
						index++;
					}
					if (proxy) {
						result.crossPartitionLinks++;
						Link link = link(reference.isContainment() ? Kind.CONTAINMENT : Kind.REFERENCE, file, object,
								id, reference.getName(), target);
						link.opposite = reference.isContainment() || reference.getEOpposite() == null ? null
								: reference.getEOpposite().getName();
						Join join = join(eClass, reference);
						if (join != null) {
							link.joinSource = join.sourceAttribute;
							link.joinAttribute = join.targetAttribute;
							link.joinExpected = value(object, join.sourceAttribute);
						}
						outgoing.computeIfAbsent(fileOf(target), k -> new ArrayList<Link>()).add(link);
					} else {
						result.localLinks++;
						if (reference.isContainment()) {
							pending.push(target);
						}
						checkLocal(file, object, id, reference, target, result);
					}
				}
			}
			for (LocalCheck check : localChecks) {
				String problem = check.check(object);
				if (problem != null) {
					result.problem(file + "#" + id + ": " + problem);
				}
			}
			// A partition root contained in another partition: its container link goes to its parent's partition.
			InternalEObject container = ((InternalEObject) object).eInternalContainer();
			if (container != null && container.eIsProxy()) {
				result.crossPartitionLinks++;
				Link link = link(Kind.CONTAINER, file, object, id, object.eContainmentFeature().getName(), container);
				outgoing.computeIfAbsent(fileOf(container), k -> new ArrayList<Link>()).add(link);
			}
		}
		result.objects += objects;
		if (objects > result.largestPartitionObjects) {
			result.largestPartitionObjects = objects;
			result.largestPartition = file;
		}
		long crossLinks = result.crossPartitionLinks - crossLinksBefore;
		if (crossLinks > result.busiestPartitionLinks) {
			result.busiestPartitionLinks = crossLinks;
			result.busiestPartition = file;
		}
		unload(resource);
		for (Map.Entry<Integer, List<String>> entry : ids.entrySet()) {
			Path bucket = spill.resolve("ids-" + entry.getKey() + ".txt");
			List<String> lines = new ArrayList<String>(entry.getValue().size());
			for (String id : entry.getValue()) {
				lines.add(id + "\t" + file);
			}
			Files.write(bucket, lines, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		}
		for (Map.Entry<String, List<Link>> entry : outgoing.entrySet()) {
			Path links = spill.resolve(entry.getKey() + ".links");
			try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(links,
					StandardOpenOption.CREATE, StandardOpenOption.APPEND)))) {
				for (Link link : entry.getValue()) {
					link.write(out);
				}
			}
		}
	}

	/**
	 * Whether {@code actual} is {@code expected} or a subclass of it. Classes are compared by namespace and name, not
	 * by identity: a metamodel that refers to another package's {@code .ecore} can load that package twice, once
	 * through the reference and once registered on its own, and the two copies are the same classes.
	 */
	static boolean conforms(EClass actual, EClass expected) {
		if (expected.isSuperTypeOf(actual) || sameClass(actual, expected)) {
			return true;
		}
		for (EClass superType : actual.getEAllSuperTypes()) {
			if (sameClass(superType, expected)) {
				return true;
			}
		}
		return false;
	}

	private static boolean sameClass(EClass a, EClass b) {
		return a.getName().equals(b.getName()) && a.getEPackage() != null && b.getEPackage() != null
				&& Objects.equals(a.getEPackage().getNsURI(), b.getEPackage().getNsURI());
	}

	private static String qualified(EClass eClass) {
		return eClass.getName() + (eClass.getEPackage() == null ? "" : " (" + eClass.getEPackage().getNsURI() + ")");
	}

	/** A link that stays in its partition: the target's class, the opposite and any join. */
	private void checkLocal(String file, EObject object, String id, EReference reference, EObject target,
			Result result) {
		String where = object.eClass().getName() + "." + reference.getName() + " of " + file + "#" + id;
		if (!conforms(target.eClass(), reference.getEReferenceType())) {
			result.problem(where + " holds a " + qualified(target.eClass()) + ", not a "
					+ qualified(reference.getEReferenceType()));
		}
		EReference opposite = reference.getEOpposite();
		if (opposite != null && !reference.isContainment() && !targets(target, opposite).contains(object)) {
			result.problem(where + " is not mirrored by " + opposite.getName() + " of " + id(target));
		}
		Join join = join(object.eClass(), reference);
		if (join != null) {
			result.joinsChecked++;
			String expected = value(object, join.sourceAttribute);
			String actual = value(target, join.targetAttribute);
			if (!expected.equals(actual)) {
				result.problem(where + ": " + join.sourceAttribute + " is " + shown(expected) + " but its "
						+ reference.getName() + "'s " + join.targetAttribute + " is " + shown(actual));
			}
		}
	}

	/** The second pass: the links that arrive at one partition. */
	private void verifyIncoming(Path partition, Path links, Result result) throws IOException {
		String file = partition.getFileName().toString();
		Resource resource = load(partition, result);
		if (resource == null) {
			return;
		}
		forEachLink(links, link -> verify(link, file, resource, result));
		unload(resource);
	}

	private void verify(Link link, String file, Resource resource, Result result) {
		EObject target = resource.getEObject(link.targetId);
		if (target == null || target.eIsProxy()) {
			result.problem("dangling: " + link.describe() + " names " + file + "#" + link.targetId
					+ ", which is not there");
			return;
		}
		EClass eClass = target.eClass();
		String nsURI = eClass.getEPackage().getNsURI();
		if (!nsURI.equals(link.proxyNsURI)) {
			result.problem(link.describe() + " names a " + link.proxyClass + " of " + link.proxyNsURI + ", but "
					+ file + "#" + link.targetId + " is at " + nsURI);
			return;
		}
		EClassifier proxyClass = eClass.getEPackage().getEClassifier(link.proxyClass);
		if (!(proxyClass instanceof EClass) || !conforms(eClass, (EClass) proxyClass)) {
			result.problem(link.describe() + " names a " + link.proxyClass + ", but " + file + "#" + link.targetId
					+ " is a " + eClass.getName());
			return;
		}
		switch (link.kind) {
		case REFERENCE:
			if (link.opposite != null && !pointsBack(target, eClass.getEStructuralFeature(link.opposite), link)) {
				result.problem(link.describe() + " is not mirrored by " + link.opposite + " of " + file + "#"
						+ link.targetId);
			}
			break;
		case CONTAINMENT:
			// The child must be its partition's root. It knows its container only if the containment has an
			// eOpposite, which its file then stores (Library.branches has parentBranch; Library.loans has none);
			// if it does, the container must be this one.
			InternalEObject container = ((InternalEObject) target).eInternalContainer();
			if (!resource.getContents().contains(target)) {
				result.problem(link.describe() + " contains " + file + "#" + link.targetId
						+ ", which is not that partition's root");
			} else if (container != null && (!container.eIsProxy() || !names(container, link)
					|| !link.feature.equals(target.eContainmentFeature().getName()))) {
				result.problem(link.describe() + " contains " + file + "#" + link.targetId
						+ ", whose own container is " + EcoreUtil.getURI(container));
			}
			break;
		case CONTAINER:
			if (!pointsBack(target, eClass.getEStructuralFeature(link.feature), link)) {
				result.problem(link.describe() + " is contained by " + file + "#" + link.targetId + ", whose "
						+ link.feature + " does not hold it");
			}
			break;
		default:
			throw new IllegalStateException(link.kind.toString());
		}
		if (link.joinAttribute != null) {
			result.joinsChecked++;
			String actual = value(target, link.joinAttribute);
			if (!link.joinExpected.equals(actual)) {
				result.problem(link.describe() + ": " + link.joinSource + " is " + shown(link.joinExpected) + " but "
						+ file + "#" + link.targetId + "'s " + link.joinAttribute + " is " + shown(actual));
			}
		}
	}

	/** Whether {@code feature} of {@code target} holds a proxy back to the link's source. */
	private static boolean pointsBack(EObject target, EStructuralFeature feature, Link link) {
		if (!(feature instanceof EReference)) {
			return false;
		}
		for (EObject back : targets(target, (EReference) feature)) {
			if (back.eIsProxy() && names(back, link)) {
				return true;
			}
		}
		return false;
	}

	private static boolean names(EObject proxy, Link link) {
		URI uri = ((InternalEObject) proxy).eProxyURI();
		return link.sourceId.equals(uri.fragment()) && link.sourceFile.equals(uri.trimFragment().lastSegment());
	}

	private Link link(Kind kind, String file, EObject object, String id, String feature, EObject proxy) {
		Link link = new Link();
		link.kind = kind;
		link.sourceFile = file;
		link.sourceId = id;
		link.sourceClass = object.eClass().getName();
		link.feature = feature;
		link.targetId = ((InternalEObject) proxy).eProxyURI().fragment();
		link.proxyNsURI = proxy.eClass().getEPackage().getNsURI();
		link.proxyClass = proxy.eClass().getName();
		return link;
	}

	/** The join on this reference, if the class is at a version that has the join's attribute. */
	private Join join(EClass eClass, EReference reference) {
		for (Join join : joins) {
			if (join.sourceClass.equals(eClass.getName()) && join.reference.equals(reference.getName())
					&& eClass.getEStructuralFeature(join.sourceAttribute) != null) {
				return join;
			}
		}
		return null;
	}

	/** The objects a reference holds, proxies as they are: nothing is resolved. */
	@SuppressWarnings("unchecked")
	static List<EObject> targets(EObject object, EReference reference) {
		Object value = object.eGet(reference, false);
		if (reference.isMany()) {
			return ((InternalEList<EObject>) value).basicList();
		}
		return value == null ? java.util.Collections.<EObject>emptyList()
				: java.util.Collections.singletonList((EObject) value);
	}

	private Resource load(Path partition, Result result) {
		ResourceSet resourceSet = resourceSets.get();
		try {
			return resourceSet.getResource(URI.createFileURI(partition.toAbsolutePath().toString()), true);
		} catch (RuntimeException e) {
			result.problem("cannot read partition " + partition.getFileName() + ": " + e.getMessage());
			return null;
		}
	}

	private static void unload(Resource resource) {
		resource.unload();
		resource.getResourceSet().getResources().remove(resource);
	}

	private interface LinkConsumer {
		void accept(Link link);
	}

	private static void forEachLink(Path links, LinkConsumer consumer) throws IOException {
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(links)))) {
			for (Link link = Link.read(in); link != null; link = Link.read(in)) {
				consumer.accept(link);
			}
		}
	}

	private static String fileOf(EObject proxy) {
		return ((InternalEObject) proxy).eProxyURI().trimFragment().lastSegment();
	}

	private static String id(EObject object) {
		Resource resource = object.eResource();
		return resource instanceof XMLResource ? ((XMLResource) resource).getID(object) : null;
	}

	/** An attribute's value as text, or a marker for unset or absent. */
	private static String value(EObject object, String attribute) {
		EStructuralFeature feature = object.eClass().getEStructuralFeature(attribute);
		if (!(feature instanceof EAttribute)) {
			return NULL + " (no attribute " + attribute + ")";
		}
		Object value = object.eGet(feature);
		return value == null ? NULL : string((EAttribute) feature, value);
	}

	private static String string(EAttribute attribute, Object value) {
		return value == null ? NULL : EcoreUtil.convertToString(attribute.getEAttributeType(), value);
	}

	private static String shown(String value) {
		return value.startsWith(NULL) ? "unset" + value.substring(NULL.length()) : "'" + value + "'";
	}

	/** A 64-bit FNV-1a hash of the parts, separated, with a final mix so that sums of hashes spread well. */
	static long hash(String... parts) {
		long h = 0xcbf29ce484222325L;
		for (String part : parts) {
			for (int i = 0; i < part.length(); i++) {
				h ^= part.charAt(i);
				h *= 0x100000001b3L;
			}
			h ^= 0x1f;
			h *= 0x100000001b3L;
		}
		h ^= h >>> 33;
		h *= 0xff51afd7ed558ccdL;
		h ^= h >>> 33;
		h *= 0xc4ceb9fe1a85ec53L;
		h ^= h >>> 33;
		return h;
	}
}
