package com.humanfactor.emf.tools.engine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Finds the hand-authored {@code @generated NOT} customizations in a model's <em>living</em> generated
 * code that are <b>absent</b> from the version-stamped <em>frozen</em> generated code a freeze-and-bump
 * produced — and (opt-in) copies them across.
 *
 * <p>When {@code freeze-and-bump} snapshots the living model at version <i>v</i>, it regenerates that
 * version's Java into a version-suffixed root package (the living {@code library} package's frozen twin
 * is {@code library230} for {@code 2.3.0} — see
 * {@link FreezeAndBumpEngine#versionedPackageName(String, com.humanfactor.emf.tools.identity.Version)}).
 * That regenerated code is <b>plain {@code @generated}</b>: any method the developer hand-edited and
 * marked {@code @generated NOT} in the living {@code <Prefix>Impl} — an overridden operation body, a
 * derived-feature getter, a custom {@code equals} — is not carried into the frozen twin. A migrator that
 * casts to the frozen generated class and relies on that behaviour then compiles against a stock
 * implementation and silently loses it.
 *
 * <p>Reporting every missing customization against every frozen version would be
 * <i>#customizations × #versions</i> markers. Instead {@link #detect(Path, String)} <b>aggregates</b> to
 * one {@link FrozenGap} per frozen root, each listing only that version's missing members — at most
 * <i>#versions</i> findings, and only for genuinely customized methods. {@link #migrate(FrozenGap)} is
 * the copy step behind the quick-fix: it splices each missing member (kept {@code @generated NOT}, with
 * its root package reference rewritten to the frozen root) into the matching frozen class, best-effort,
 * and reports what it could and could not place.
 *
 * <p>JDK-only and {@code Path}-based (tools-core carries no JDT/EMF); the parse is deliberately a
 * lightweight textual scan of the EMF {@code @generated NOT} Javadoc convention, not a full parser.
 */
public final class FrozenCodeCustomizationEngine {

	/** Matches the EMF {@code @generated NOT} Javadoc marker (any inner whitespace). */
	private static final Pattern GENERATED_NOT = Pattern.compile("@generated\\s+NOT\\b");
	/** First {@code identifier(} in a declaration region — the method name (annotation lines stripped first). */
	private static final Pattern METHOD_NAME = Pattern.compile("([A-Za-z_$][\\w$]*)\\s*\\(");
	/** First {@code identifier} immediately preceding {@code =} or {@code ;} — a field name, when no method is present. */
	private static final Pattern FIELD_NAME = Pattern.compile("([A-Za-z_$][\\w$]*)\\s*[=;]");

	private FrozenCodeCustomizationEngine() {
	}

	/** A hand-authored {@code @generated NOT} member in a living generated class. */
	public static final class Customization {
		private final String classRelPath;
		private final String simpleClassName;
		private final String memberName;
		private final boolean method;
		private boolean eOperation;

		Customization(String classRelPath, String simpleClassName, String memberName, boolean method) {
			this.classRelPath = classRelPath;
			this.simpleClassName = simpleClassName;
			this.memberName = memberName;
			this.method = method;
		}

		/**
		 * {@code true} when this member is a method that implements an {@code EOperation} of its class's
		 * {@code EClass} — the case whose durable fix is the operation's genmodel {@code body} annotation (rather
		 * than a per-version copy). Set by {@link FrozenCodeCustomizationEngine#tagEOperations}; {@code false}
		 * until classified (a feature accessor, a field, or when the {@code .ecore} was not consulted).
		 */
		public boolean isEOperation() {
			return eOperation;
		}

		/** Package-private: the classifier (ProjectCheckEngine / the engine) marks operation members. */
		void setEOperation(boolean eOperation) {
			this.eOperation = eOperation;
		}

		/** The living class's path relative to its root package directory (e.g. {@code impl/BookImpl.java}). */
		public String getClassRelPath() {
			return classRelPath;
		}

		public String getSimpleClassName() {
			return simpleClassName;
		}

		public String getMemberName() {
			return memberName;
		}

		/** {@code true} for a method (name followed by {@code (}), {@code false} for a field. */
		public boolean isMethod() {
			return method;
		}

		/** A compact display label, e.g. {@code BookImpl.getBooks()} or {@code BookImpl.SOME_CONSTANT}. */
		public String label() {
			return simpleClassName + "." + memberName + (method ? "()" : "");
		}

		@Override
		public String toString() {
			return label();
		}
	}

	/** The living customizations missing from one frozen version-stamped root, with the roots that pair them. */
	public static final class FrozenGap {
		private final String frozenRoot;
		private final String livingRoot;
		private final Path frozenRootDir;
		private final Path livingRootDir;
		private final List<Customization> missing;

		FrozenGap(String frozenRoot, String livingRoot, Path frozenRootDir, Path livingRootDir,
				List<Customization> missing) {
			this.frozenRoot = frozenRoot;
			this.livingRoot = livingRoot;
			this.frozenRootDir = frozenRootDir;
			this.livingRootDir = livingRootDir;
			this.missing = missing;
		}

		/** The frozen root package's simple name, e.g. {@code library230}. */
		public String getFrozenRoot() {
			return frozenRoot;
		}

		/** The living root package's simple name, e.g. {@code library}. */
		public String getLivingRoot() {
			return livingRoot;
		}

		/** The frozen root package directory on disk. */
		public Path getFrozenRootDir() {
			return frozenRootDir;
		}

		/** The living root package directory on disk. */
		public Path getLivingRootDir() {
			return livingRootDir;
		}

		/** The living customizations not carried into this frozen root, in a stable order. */
		public List<Customization> getMissing() {
			return missing;
		}
	}

	/**
	 * Detects the frozen roots under {@code sourceRoot/basePackage} and, for each, the living
	 * {@code @generated NOT} customizations that are not present (as {@code @generated NOT}) in the
	 * corresponding frozen class.
	 *
	 * @param sourceRoot  the generated-source root (e.g. {@code <project>/src} or {@code src/main/java}).
	 * @param basePackage the model's base package (scopes the scan); may be {@code null} to scan the whole root.
	 * @return one {@link FrozenGap} per frozen root that has at least one missing customization, ordered by
	 *         frozen root name; empty when the root has no frozen siblings or nothing is missing.
	 */
	public static List<FrozenGap> detect(Path sourceRoot, String basePackage) throws IOException {
		List<FrozenGap> gaps = new ArrayList<FrozenGap>();
		if (sourceRoot == null || !Files.isDirectory(sourceRoot)) {
			return gaps;
		}
		Path scanRoot = base(sourceRoot, basePackage);
		if (!Files.isDirectory(scanRoot)) {
			return gaps;
		}
		return gapsForPairs(findRootPairs(scanRoot, scanRoot));
	}

	/**
	 * The <b>cross-project split</b> counterpart of {@link #detect(Path, String)}: the living
	 * {@code @generated NOT} customizations live in the living project's generated source, while the frozen
	 * version-stamped twins were extracted to a separate legacy project's generated source. Pairs each frozen
	 * root under {@code frozenSourceRoot} with its living root at the same package location under
	 * {@code livingSourceRoot}, and reports the customizations the frozen class does not carry — so a split's
	 * legacy project is checked against the living model it was frozen from.
	 *
	 * @param livingSourceRoot the living project's generated-source root.
	 * @param frozenSourceRoot the legacy project's generated-source root.
	 * @param basePackage      the model's base package (scopes both scans).
	 */
	public static List<FrozenGap> detectAcrossProjects(Path livingSourceRoot, Path frozenSourceRoot, String basePackage)
			throws IOException {
		List<FrozenGap> gaps = new ArrayList<FrozenGap>();
		if (livingSourceRoot == null || frozenSourceRoot == null) {
			return gaps;
		}
		Path livingScan = base(livingSourceRoot, basePackage);
		Path frozenScan = base(frozenSourceRoot, basePackage);
		if (!Files.isDirectory(livingScan) || !Files.isDirectory(frozenScan)) {
			return gaps;
		}
		return gapsForPairs(findRootPairs(livingScan, frozenScan));
	}

	/** The base-package directory under a source root ({@code null}/empty base = the root itself). */
	private static Path base(Path sourceRoot, String basePackage) {
		return basePackage == null || basePackage.isEmpty() ? sourceRoot
				: sourceRoot.resolve(basePackage.replace('.', '/'));
	}

	/** For each {@code (living, frozen)} root pair, the living customizations the frozen twin does not carry. */
	private static List<FrozenGap> gapsForPairs(List<RootPair> pairs) throws IOException {
		List<FrozenGap> gaps = new ArrayList<FrozenGap>();
		for (RootPair pair : pairs) {
			List<Customization> livingCustomizations = livingCustomizations(pair.living);
			if (livingCustomizations.isEmpty()) {
				continue;
			}
			List<Customization> missing = new ArrayList<Customization>();
			Map<Path, Set<String>> frozenNotMembersCache = new LinkedHashMap<Path, Set<String>>();
			for (Customization c : livingCustomizations) {
				Path frozenClass = pair.frozen.resolve(c.getClassRelPath());
				Set<String> frozenNot = frozenNotMembersCache.get(frozenClass);
				if (frozenNot == null) {
					frozenNot = Files.isRegularFile(frozenClass) ? notMemberNames(read(frozenClass))
							: new LinkedHashSet<String>();
					frozenNotMembersCache.put(frozenClass, frozenNot);
				}
				if (!frozenNot.contains(c.getMemberName())) {
					missing.add(c);
				}
			}
			if (!missing.isEmpty()) {
				gaps.add(new FrozenGap(pair.frozen.getFileName().toString(), pair.living.getFileName().toString(),
						pair.frozen, pair.living, missing));
			}
		}
		return gaps;
	}

	/**
	 * Detects frozen gaps against a whole project, resolving the generated-source root the way the checks do:
	 * the persisted {@code outputDirectory} (when it holds the base package) else the {@code src} /
	 * {@code src-gen} / {@code src/main/java} conventions, taking the first root that yields any frozen roots
	 * (a project has one generated-source layout). Shared by the doctor check and the migrate quick-fix so both
	 * see the same gaps.
	 *
	 * @param projectRoot     the project's on-disk root.
	 * @param basePackage     the model's base package.
	 * @param outputDirectory the persisted {@code OUTPUT_DIRECTORY} setting, or {@code null} to rely on conventions.
	 */
	public static List<FrozenGap> detectInProject(Path projectRoot, String basePackage, String outputDirectory)
			throws IOException {
		List<String> sourceRoots = new ArrayList<String>();
		sourceRoots.add(com.humanfactor.emf.tools.project.ProjectLayout.detectOutputDirectory(projectRoot, basePackage,
				outputDirectory));
		for (String convention : new String[] { "src", "src-gen", "src/main/java" }) {
			if (!sourceRoots.contains(convention)) {
				sourceRoots.add(convention);
			}
		}
		for (String root : sourceRoots) {
			List<FrozenGap> gaps = detect(projectRoot.resolve(root), basePackage);
			if (!gaps.isEmpty()) {
				return gaps;
			}
		}
		return new ArrayList<FrozenGap>();
	}

	/**
	 * The <b>cross-project split</b> counterpart of {@link #detectInProject(Path, String, String)}: resolves the
	 * living project's and legacy project's generated-source roots (the persisted {@code outputDirectory} when it
	 * holds the base package, else the {@code src} / {@code src-gen} / {@code src/main/java} conventions) and
	 * detects the frozen twins in the legacy project against the living model. Shared by the split-sibling doctor
	 * check and the migrate quick-fix so both see the same gaps.
	 *
	 * @param livingProjectRoot the living project's on-disk root.
	 * @param legacyProjectRoot the legacy project's on-disk root (where the frozen code lives).
	 * @param basePackage       the model's base package.
	 * @param outputDirectory   the persisted {@code OUTPUT_DIRECTORY} setting (shared by the split), or {@code null}.
	 */
	public static List<FrozenGap> detectAcrossProjects(Path livingProjectRoot, Path legacyProjectRoot,
			String basePackage, String outputDirectory) throws IOException {
		Path livingSrc = resolveSourceRoot(livingProjectRoot, basePackage, outputDirectory);
		Path legacySrc = resolveSourceRoot(legacyProjectRoot, basePackage, outputDirectory);
		return detectAcrossProjects(livingSrc, legacySrc, basePackage);
	}

	/** The generated-source root of a project: the first candidate whose base-package directory exists, else the first. */
	private static Path resolveSourceRoot(Path projectRoot, String basePackage, String outputDirectory) {
		List<String> sourceRoots = new ArrayList<String>();
		sourceRoots.add(com.humanfactor.emf.tools.project.ProjectLayout.detectOutputDirectory(projectRoot, basePackage,
				outputDirectory));
		for (String convention : new String[] { "src", "src-gen", "src/main/java" }) {
			if (!sourceRoots.contains(convention)) {
				sourceRoots.add(convention);
			}
		}
		for (String root : sourceRoots) {
			if (Files.isDirectory(base(projectRoot.resolve(root), basePackage))) {
				return projectRoot.resolve(root);
			}
		}
		return projectRoot.resolve(sourceRoots.get(0));
	}

	/**
	 * Copies each missing customization into its matching frozen class — a best-effort textual splice that
	 * keeps the member {@code @generated NOT} and rewrites its living-root package reference
	 * ({@code <living>.} → {@code <frozen>.}) so cross-references land in the frozen package. A member whose
	 * frozen class file is absent, or whose living source can no longer be located, is left unplaced.
	 *
	 * @return the customizations that could not be placed (empty on full success); the frozen files are
	 *         rewritten in place for the ones that were.
	 */
	public static List<Customization> migrate(FrozenGap gap) throws IOException {
		List<Customization> unplaced = new ArrayList<Customization>();
		// Group by frozen class file so each file is read/parsed/written once.
		Map<Path, List<Customization>> byFrozenFile = new LinkedHashMap<Path, List<Customization>>();
		for (Customization c : gap.getMissing()) {
			Path frozenClass = gap.getFrozenRootDir().resolve(c.getClassRelPath());
			List<Customization> list = byFrozenFile.get(frozenClass);
			if (list == null) {
				list = new ArrayList<Customization>();
				byFrozenFile.put(frozenClass, list);
			}
			list.add(c);
		}
		for (Map.Entry<Path, List<Customization>> entry : byFrozenFile.entrySet()) {
			Path frozenClass = entry.getKey();
			if (!Files.isRegularFile(frozenClass)) {
				unplaced.addAll(entry.getValue());
				continue;
			}
			String frozenSrc = read(frozenClass);
			Set<String> alreadyNot = notMemberNames(frozenSrc);
			StringBuilder toSplice = new StringBuilder();
			List<Customization> placed = new ArrayList<Customization>();
			for (Customization c : entry.getValue()) {
				if (alreadyNot.contains(c.getMemberName())) {
					continue; // a prior run (or hand-edit) already placed it — idempotent
				}
				Path livingClass = gap.getLivingRootDir().resolve(c.getClassRelPath());
				if (!Files.isRegularFile(livingClass)) {
					unplaced.add(c);
					continue;
				}
				String memberText = extractMemberText(read(livingClass), c.getMemberName());
				if (memberText == null) {
					unplaced.add(c);
					continue;
				}
				memberText = rewriteRootReference(memberText, gap.getLivingRoot(), gap.getFrozenRoot());
				toSplice.append('\n').append(memberText).append('\n');
				placed.add(c);
			}
			if (placed.isEmpty()) {
				continue;
			}
			String updated = spliceBeforeClassClose(frozenSrc, toSplice.toString());
			if (updated == null) {
				unplaced.addAll(placed); // couldn't find the class body's closing brace — leave untouched
				continue;
			}
			Files.write(frozenClass, updated.getBytes(StandardCharsets.UTF_8));
		}
		return unplaced;
	}

	// ---- root-pairing ----------------------------------------------------------------------------------

	/** A living root package directory and its version-stamped frozen twin (same parent). */
	private static final class RootPair {
		final Path living;
		final Path frozen;

		RootPair(Path living, Path frozen) {
			this.living = living;
			this.frozen = frozen;
		}
	}

	/**
	 * Every {@code (living, frozen)} directory pair: a frozen root under {@code frozenScanRoot} is a directory
	 * whose name is a living root's name followed by one-or-more digits (the compact version), e.g. {@code library}
	 * + {@code 230} = {@code library230}, where the living root sits at the <b>same package location</b> under
	 * {@code livingScanRoot}. Passing the same root for both is the co-located case (living and frozen are
	 * siblings); passing the living project's and the legacy project's source roots is the cross-project split.
	 * The longest name prefix whose living twin actually exists wins, so a version-stamped name is split at the
	 * real package boundary. Ordered by frozen root name.
	 */
	private static List<RootPair> findRootPairs(Path livingScanRoot, Path frozenScanRoot) throws IOException {
		List<Path> frozenDirs = new ArrayList<Path>();
		try (Stream<Path> walk = Files.walk(frozenScanRoot)) {
			walk.filter(Files::isDirectory).forEach(frozenDirs::add);
		}
		List<RootPair> pairs = new ArrayList<RootPair>();
		for (Path frozen : frozenDirs) {
			if (frozen.equals(frozenScanRoot)) {
				continue; // the scan root itself is never a frozen twin
			}
			String name = frozen.getFileName().toString();
			Path parentRel = frozenScanRoot.relativize(frozen.getParent());
			// Longest prefix (largest cut) whose digit-suffixed name has a real living twin at the same location.
			for (int cut = name.length() - 1; cut >= 1; cut--) {
				if (!isAllDigits(name.substring(cut))) {
					continue;
				}
				Path living = livingScanRoot.resolve(parentRel).resolve(name.substring(0, cut));
				if (Files.isDirectory(living) && !living.equals(frozen)) {
					pairs.add(new RootPair(living, frozen));
					break;
				}
			}
		}
		pairs.sort((a, b) -> a.frozen.getFileName().toString().compareTo(b.frozen.getFileName().toString()));
		return pairs;
	}

	private static boolean isAllDigits(String s) {
		if (s.isEmpty()) {
			return false;
		}
		for (int i = 0; i < s.length(); i++) {
			if (!Character.isDigit(s.charAt(i))) {
				return false;
			}
		}
		return true;
	}

	// ---- scanning --------------------------------------------------------------------------------------

	/** Every {@code @generated NOT} member across the {@code .java} under a living root, class-relative. */
	private static List<Customization> livingCustomizations(Path livingRoot) throws IOException {
		List<Customization> out = new ArrayList<Customization>();
		List<Path> files = new ArrayList<Path>();
		try (Stream<Path> walk = Files.walk(livingRoot)) {
			walk.filter(Files::isRegularFile)
					.filter(p -> p.getFileName().toString().endsWith(".java"))
					.sorted()
					.forEach(files::add);
		}
		for (Path file : files) {
			String rel = livingRoot.relativize(file).toString().replace('\\', '/');
			String simpleName = file.getFileName().toString();
			simpleName = simpleName.substring(0, simpleName.length() - ".java".length());
			for (Member m : generatedNotMembers(read(file))) {
				out.add(new Customization(rel, simpleName, m.name, m.method));
			}
		}
		return out;
	}

	/** A parsed {@code @generated NOT} member: its name and whether it is a method. */
	private static final class Member {
		final String name;
		final boolean method;

		Member(String name, boolean method) {
			this.name = name;
			this.method = method;
		}
	}

	/**
	 * The {@code @generated NOT} members declared in one source: for each marker, the declaration that
	 * follows the doc block's {@code *&#47;} — the first {@code identifier(} (a method), else the first
	 * {@code identifier} before {@code =}/{@code ;} (a field). Annotation lines are stripped first so a
	 * {@code @SuppressWarnings("all")} or {@code @Override} does not masquerade as the member.
	 */
	private static List<Member> generatedNotMembers(String src) {
		List<Member> members = new ArrayList<Member>();
		Matcher marker = GENERATED_NOT.matcher(src);
		while (marker.find()) {
			int docClose = src.indexOf("*/", marker.end());
			if (docClose < 0) {
				continue;
			}
			int start = docClose + 2;
			int nextDoc = src.indexOf("/**", start);
			int end = nextDoc < 0 ? src.length() : nextDoc;
			String region = stripAnnotationLines(src.substring(start, end));
			Matcher method = METHOD_NAME.matcher(region);
			if (method.find()) {
				members.add(new Member(method.group(1), true));
				continue;
			}
			Matcher field = FIELD_NAME.matcher(region);
			if (field.find()) {
				members.add(new Member(field.group(1), false));
			}
		}
		return members;
	}

	/** Just the member names marked {@code @generated NOT} in a source. */
	private static Set<String> notMemberNames(String src) {
		Set<String> names = new LinkedHashSet<String>();
		for (Member m : generatedNotMembers(src)) {
			names.add(m.name);
		}
		return names;
	}

	/** Drops whole lines whose first non-whitespace character is {@code @} (annotations). */
	private static String stripAnnotationLines(String region) {
		StringBuilder sb = new StringBuilder();
		for (String line : region.split("\n", -1)) {
			if (line.trim().startsWith("@")) {
				continue;
			}
			sb.append(line).append('\n');
		}
		return sb.toString();
	}

	// ---- copy ------------------------------------------------------------------------------------------

	/**
	 * The full source text of the member named {@code memberName} — its leading Javadoc block (the one
	 * carrying {@code @generated NOT}) through the matching closing brace of a method body, or through the
	 * terminating {@code ;} of a field. {@code null} when the member cannot be located.
	 */
	static String extractMemberText(String src, String memberName) {
		Matcher marker = GENERATED_NOT.matcher(src);
		while (marker.find()) {
			int docClose = src.indexOf("*/", marker.end());
			if (docClose < 0) {
				continue;
			}
			int regionStart = docClose + 2;
			int nextDoc = src.indexOf("/**", regionStart);
			int regionEnd = nextDoc < 0 ? src.length() : nextDoc;
			String region = stripAnnotationLines(src.substring(regionStart, regionEnd));
			Matcher method = METHOD_NAME.matcher(region);
			boolean isThis;
			boolean asMethod;
			if (method.find()) {
				isThis = method.group(1).equals(memberName);
				asMethod = true;
			} else {
				Matcher field = FIELD_NAME.matcher(region);
				isThis = field.find() && field.group(1).equals(memberName);
				asMethod = false;
			}
			if (!isThis) {
				continue;
			}
			int docStart = docStart(src, marker.start());
			int declEnd = asMethod ? methodEnd(src, regionStart) : fieldEnd(src, regionStart);
			if (declEnd < 0) {
				return null;
			}
			return src.substring(docStart, declEnd);
		}
		return null;
	}

	/** The index of the {@code /**} that opens the doc block containing the marker at {@code markerPos}. */
	private static int docStart(String src, int markerPos) {
		int open = src.lastIndexOf("/**", markerPos);
		return open < 0 ? markerPos : open;
	}

	/** The index just past the closing brace of the method body whose signature begins at/after {@code from}. */
	private static int methodEnd(String src, int from) {
		int brace = src.indexOf('{', from);
		int semi = src.indexOf(';', from);
		if (semi >= 0 && (brace < 0 || semi < brace)) {
			return semi + 1; // abstract/interface method — no body
		}
		if (brace < 0) {
			return -1;
		}
		int depth = 0;
		for (int i = brace; i < src.length(); i++) {
			char ch = src.charAt(i);
			if (ch == '{') {
				depth++;
			} else if (ch == '}') {
				depth--;
				if (depth == 0) {
					return i + 1;
				}
			}
		}
		return -1;
	}

	/** The index just past the terminating {@code ;} of a field declaration beginning at/after {@code from}. */
	private static int fieldEnd(String src, int from) {
		int semi = src.indexOf(';', from);
		return semi < 0 ? -1 : semi + 1;
	}

	/**
	 * Rewrites a living-root package reference to the frozen root: bare {@code <living>.} segments (import
	 * lines, fully-qualified references) become {@code <frozen>.}. Deliberately conservative — it only
	 * rewrites the exact {@code word-boundary living-root '.'} token, so an unrelated identifier that merely
	 * contains the root name is untouched.
	 */
	public static String rewriteRootReference(String memberText, String livingRoot, String frozenRoot) {
		if (livingRoot == null || livingRoot.isEmpty() || livingRoot.equals(frozenRoot)) {
			return memberText;
		}
		return memberText.replaceAll("\\b" + Pattern.quote(livingRoot) + "\\.", Matcher.quoteReplacement(frozenRoot + "."));
	}

	/** Splices {@code memberText} in just before the frozen class's final closing brace. {@code null} if none. */
	private static String spliceBeforeClassClose(String src, String memberText) {
		int close = src.lastIndexOf('}');
		if (close < 0) {
			return null;
		}
		return src.substring(0, close) + memberText + src.substring(close);
	}

	// ---- EOperation classification (C) -----------------------------------------------------------------

	/** The EMF GenModel EAnnotation source whose {@code body} detail holds an EOperation's generated implementation. */
	public static final String GENMODEL_ANNOTATION_SOURCE = "http://www.eclipse.org/emf/2002/GenModel";

	/**
	 * The {@code <EClassName>#<opName>} keys of every {@code EOperation} declared in an {@code .ecore} (across all
	 * nested {@code EPackage}s), so a customization can be classified as an operation implementation. Empty when
	 * the ecore is absent or unreadable — the classification then defaults to "not an operation", which only costs
	 * the operation-specific hint, never a false positive.
	 */
	public static Set<String> eOperationKeys(Path ecore) {
		Set<String> keys = new LinkedHashSet<String>();
		if (ecore == null || !Files.isRegularFile(ecore)) {
			return keys;
		}
		try {
			Document doc = parseXml(read(ecore));
			collectOperationKeys(doc.getDocumentElement(), keys);
		} catch (Exception ignored) {
			// advisory classification — an unreadable ecore just yields no operation keys
		}
		return keys;
	}

	/** Walks the ecore DOM, keying each {@code eOperations} by its owning {@code eClassifiers} name. */
	private static void collectOperationKeys(Element pkg, Set<String> keys) {
		for (Element eclass : childElements(pkg, "eClassifiers")) {
			String className = eclass.getAttribute("name");
			if (className.isEmpty()) {
				continue;
			}
			for (Element op : childElements(eclass, "eOperations")) {
				String opName = op.getAttribute("name");
				if (!opName.isEmpty()) {
					keys.add(className + "#" + opName);
				}
			}
		}
		for (Element sub : childElements(pkg, "eSubpackages")) {
			collectOperationKeys(sub, keys);
		}
	}

	/**
	 * The {@code EClass} a generated class implements: the simple class name with a trailing {@code Impl}
	 * dropped ({@code BookImpl} → {@code Book}); an interface class ({@code Book}) maps to itself.
	 */
	public static String eclassOf(String simpleClassName) {
		return simpleClassName.endsWith("Impl") ? simpleClassName.substring(0, simpleClassName.length() - "Impl".length())
				: simpleClassName;
	}

	/** Marks each customization whose {@code <EClass>#<member>} is one of {@code operationKeys} as an EOperation. */
	public static void tagEOperations(List<Customization> customizations, Set<String> operationKeys) {
		for (Customization c : customizations) {
			c.setEOperation(c.isMethod() && operationKeys.contains(eclassOf(c.getSimpleClassName()) + "#" + c.getMemberName()));
		}
	}

	// ---- move operation bodies into the model (B) ------------------------------------------------------

	/** The outcome of {@link #moveOperationBodiesToModel}: what moved into the model, and what was skipped and why. */
	public static final class MoveResult {
		private final List<String> moved = new ArrayList<String>();
		private final List<String> skipped = new ArrayList<String>();

		/** Labels ({@code BookImpl.label()}) of the operations whose body moved into the model. */
		public List<String> getMoved() {
			return moved;
		}

		/** Human-readable {@code "<label>: <reason>"} for each operation that could not be moved. */
		public List<String> getSkipped() {
			return skipped;
		}
	}

	/**
	 * The durable fix: for each living {@code @generated NOT} method under {@code livingRootDir} that implements an
	 * {@code EOperation} of {@code livingEcore}, moves its body into that operation's GenModel {@code body}
	 * annotation in {@code livingEcore} (so every future freeze and regeneration re-emits it) and re-marks the
	 * living method {@code @generated} (the model becomes the single source of truth). Best-effort and idempotent:
	 * a method whose operation is not found, whose body cannot be read, or that is not an EOperation, is left
	 * untouched and reported as skipped. <b>Forward-looking</b>: it edits the living model only — already-frozen
	 * snapshots need a re-freeze (or the copy quick-fix) to carry it.
	 *
	 * @param livingEcore   the living model's {@code .ecore} (edited in place).
	 * @param livingRootDir the living generated-source root package (its {@code .java} are scanned for the methods).
	 */
	public static MoveResult moveOperationBodiesToModel(Path livingEcore, Path livingRootDir) throws IOException {
		MoveResult result = new MoveResult();
		if (livingEcore == null || !Files.isRegularFile(livingEcore) || livingRootDir == null
				|| !Files.isDirectory(livingRootDir)) {
			return result;
		}
		Set<String> operationKeys = eOperationKeys(livingEcore);
		Document doc;
		try {
			doc = parseXml(read(livingEcore));
		} catch (Exception e) {
			return result; // an unreadable/unparseable ecore — nothing to edit
		}
		boolean docChanged = false;
		for (Customization c : livingCustomizations(livingRootDir)) {
			if (!c.isMethod() || !operationKeys.contains(eclassOf(c.getSimpleClassName()) + "#" + c.getMemberName())) {
				continue; // only EOperation methods qualify for the body annotation
			}
			Path livingClass = livingRootDir.resolve(c.getClassRelPath());
			if (!Files.isRegularFile(livingClass)) {
				result.getSkipped().add(c.label() + ": its source file was not found");
				continue;
			}
			String src = read(livingClass);
			String body = extractMethodBody(src, c.getMemberName());
			if (body == null) {
				result.getSkipped().add(c.label() + ": its body could not be read");
				continue;
			}
			Element op = findOperation(doc.getDocumentElement(), eclassOf(c.getSimpleClassName()), c.getMemberName());
			if (op == null) {
				result.getSkipped().add(c.label() + ": its EOperation was not found in the model");
				continue;
			}
			setBodyAnnotation(doc, op, body);
			docChanged = true;
			// Re-mark the living method @generated so the model body is authoritative (the code text is unchanged,
			// so it still compiles; the next codegen regenerates it from the annotation).
			Files.write(livingClass, markGenerated(src, c.getMemberName()).getBytes(StandardCharsets.UTF_8));
			result.getMoved().add(c.label());
		}
		if (docChanged) {
			writeXml(doc, livingEcore);
		}
		return result;
	}

	/** The statements between a method's outer braces (the {@code body} annotation value), trimmed; {@code null} if none. */
	static String extractMethodBody(String src, String memberName) {
		Matcher marker = GENERATED_NOT.matcher(src);
		while (marker.find()) {
			int docClose = src.indexOf("*/", marker.end());
			if (docClose < 0) {
				continue;
			}
			int regionStart = docClose + 2;
			int nextDoc = src.indexOf("/**", regionStart);
			int regionEnd = nextDoc < 0 ? src.length() : nextDoc;
			String region = stripAnnotationLines(src.substring(regionStart, regionEnd));
			Matcher method = METHOD_NAME.matcher(region);
			if (!method.find() || !method.group(1).equals(memberName)) {
				continue;
			}
			int open = src.indexOf('{', regionStart);
			if (open < 0) {
				return null; // abstract/interface declaration — no body to move
			}
			int depth = 0;
			for (int i = open; i < src.length(); i++) {
				char ch = src.charAt(i);
				if (ch == '{') {
					depth++;
				} else if (ch == '}') {
					depth--;
					if (depth == 0) {
						return src.substring(open + 1, i).trim();
					}
				}
			}
			return null;
		}
		return null;
	}

	/** Re-marks the {@code @generated NOT} doc of the method named {@code memberName} back to {@code @generated}. */
	static String markGenerated(String src, String memberName) {
		Matcher marker = GENERATED_NOT.matcher(src);
		while (marker.find()) {
			int docClose = src.indexOf("*/", marker.end());
			if (docClose < 0) {
				continue;
			}
			int regionStart = docClose + 2;
			int nextDoc = src.indexOf("/**", regionStart);
			int regionEnd = nextDoc < 0 ? src.length() : nextDoc;
			String region = stripAnnotationLines(src.substring(regionStart, regionEnd));
			Matcher method = METHOD_NAME.matcher(region);
			if (method.find() && method.group(1).equals(memberName)) {
				return src.substring(0, marker.start()) + "@generated" + src.substring(marker.end());
			}
		}
		return src;
	}

	/** The {@code eOperations} element named {@code opName} within the {@code eClassifiers} named {@code className}. */
	private static Element findOperation(Element pkg, String className, String opName) {
		for (Element eclass : childElements(pkg, "eClassifiers")) {
			if (className.equals(eclass.getAttribute("name"))) {
				for (Element op : childElements(eclass, "eOperations")) {
					if (opName.equals(op.getAttribute("name"))) {
						return op;
					}
				}
			}
		}
		for (Element sub : childElements(pkg, "eSubpackages")) {
			Element found = findOperation(sub, className, opName);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** Sets (creating or replacing) the GenModel {@code body} detail on an {@code eOperations} element. */
	private static void setBodyAnnotation(Document doc, Element op, String body) {
		for (Element ann : childElements(op, "eAnnotations")) {
			if (GENMODEL_ANNOTATION_SOURCE.equals(ann.getAttribute("source"))) {
				for (Element detail : childElements(ann, "details")) {
					if ("body".equals(detail.getAttribute("key"))) {
						detail.setAttribute("value", body);
						return;
					}
				}
				Element detail = doc.createElement("details");
				detail.setAttribute("key", "body");
				detail.setAttribute("value", body);
				ann.appendChild(detail);
				return;
			}
		}
		Element ann = doc.createElement("eAnnotations");
		ann.setAttribute("source", GENMODEL_ANNOTATION_SOURCE);
		Element detail = doc.createElement("details");
		detail.setAttribute("key", "body");
		detail.setAttribute("value", body);
		ann.appendChild(detail);
		// EMF serializes eAnnotations before other operation children; prepend to match that ordering.
		op.insertBefore(ann, op.getFirstChild());
	}

	private static List<Element> childElements(Element parent, String name) {
		List<Element> out = new ArrayList<Element>();
		NodeList children = parent.getChildNodes();
		for (int i = 0; i < children.getLength(); i++) {
			Node n = children.item(i);
			if (n.getNodeType() == Node.ELEMENT_NODE && name.equals(n.getNodeName())) {
				out.add((Element) n);
			}
		}
		return out;
	}

	private static Document parseXml(String xml) throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(true);
		DocumentBuilder builder = factory.newDocumentBuilder();
		return builder.parse(new java.io.ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
	}

	private static void writeXml(Document doc, Path file) throws IOException {
		try {
			Transformer transformer = TransformerFactory.newInstance().newTransformer();
			transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
			transformer.transform(new DOMSource(doc), new StreamResult(file.toFile()));
		} catch (Exception e) {
			throw new IOException("Could not write " + file + ": " + e.getMessage(), e);
		}
	}

	private static String read(Path file) throws IOException {
		return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
	}
}
