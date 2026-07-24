package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Resolves where a project keeps its Java sources and its model {@code .ecore}s, so the scaffolding
 * writes into the folders the project actually uses rather than the Maven convention baked into
 * {@code EModelProjectContext}. This lets Cambium adopt a standard EMF/PDE plug-in project — whose
 * source folder is {@code src} and whose Ecores live in {@code model/} — as cleanly as a Maven project.
 *
 * <p>JDK-only (DOM over the genmodel and {@code .classpath}); no EMF, Maven, or Eclipse dependency, so
 * the same detection runs from the Eclipse wizards and (if ever needed) the command line.
 */
public final class ProjectLayout {

	private ProjectLayout() {
	}

	/**
	 * The project-relative Java source directory to generate into, resolved in order of authority:
	 * <ol>
	 * <li>the EMF genmodel's {@code modelDirectory} ({@code /MyModel/src} → {@code src}) — where an
	 * EMF-wizard project already emits its generated model code, so Cambium's copier/builder land beside
	 * it;</li>
	 * <li>the project's {@code .classpath} source folders — the one that already holds {@code basePackage},
	 * else the first non-test source folder;</li>
	 * <li>{@code fallback} (the Maven {@code src/main/java} convention).</li>
	 * </ol>
	 */
	public static String resolveOutputDirectory(Path projectRoot, Path genmodel, String basePackage, String fallback)
			throws IOException {
		String fromGenmodel = genmodelSourceDirectory(genmodel);
		if (fromGenmodel != null) {
			return fromGenmodel;
		}
		String fromClasspath = classpathSourceDirectory(projectRoot, basePackage);
		if (fromClasspath != null) {
			return fromClasspath;
		}
		return fallback;
	}

	/**
	 * The project-relative model (corpus) directory: the selected Ecore's ancestor named {@code model}
	 * (the corpus root — {@code model/My.ecore} → {@code model}, {@code src/main/resources/model/…} →
	 * {@code src/main/resources/model}), else the Ecore's own folder, else {@code fallback}.
	 */
	public static String resolveModelDirectory(Path projectRoot, Path selectedEcore, String fallback) {
		if (selectedEcore == null) {
			return fallback;
		}
		Path rel;
		try {
			rel = projectRoot.toAbsolutePath().normalize().relativize(selectedEcore.toAbsolutePath().normalize());
		} catch (RuntimeException e) {
			return fallback;
		}
		Path dirs = rel.getParent();
		if (dirs == null || dirs.startsWith("..")) {
			return fallback; // the Ecore is at the project root, or outside the project entirely
		}
		Path acc = null;
		for (Path seg : dirs) {
			acc = acc == null ? seg : acc.resolve(seg);
			if ("model".equals(seg.toString())) {
				return acc.toString().replace('\\', '/');
			}
		}
		return dirs.toString().replace('\\', '/');
	}

	/**
	 * The project-relative model (corpus) directory for a project with no selected Ecore to key off — the
	 * Lineage overview and the builder's checks, which have only the project root and its settings. Honors
	 * {@code preferred} (the persisted {@code MODEL_DIRECTORY}) when its {@code <host>/<Model>} corpus
	 * actually exists; otherwise probes the conventional roots ({@code src/main/resources/model} for Maven,
	 * {@code model} for a PDE plug-in) and finally scans the project for a {@code <host>/<Model>} corpus —
	 * so a PDE project's versions are found even without the persisted setting. Falls back to
	 * {@code preferred} (or the Maven default) when nothing is located.
	 */
	public static String detectModelDirectory(Path projectRoot, String host, String modelName, String preferred) {
		String pref = preferred == null ? "" : preferred.trim();
		if (!pref.isEmpty() && hasCorpus(projectRoot.resolve(pref), host, modelName)) {
			return pref;
		}
		for (String candidate : new String[] { "src/main/resources/model", "model" }) {
			if (hasCorpus(projectRoot.resolve(candidate), host, modelName)) {
				return candidate;
			}
		}
		String scanned = scanForCorpus(projectRoot, host, modelName);
		if (scanned != null) {
			return scanned;
		}
		return pref.isEmpty() ? "src/main/resources/model" : pref;
	}

	/**
	 * The corpus grouping directory (the level under the model dir that a model's versioned
	 * {@code <host>/<segment>/<version>/} corpus lives under) for a versioned nsURI's <b>base</b> (the
	 * nsURI with the segment and version removed).
	 *
	 * <p>It is the URI authority when present — {@code http://acme.com/Foo} &rarr; {@code acme.com}. When
	 * the nsURI has no authority (e.g. the EMF sample's {@code http:///org/eclipse/emf/examples/library}),
	 * it falls back to the base's last path segment ({@code library}) rather than an empty string, so the
	 * corpus does not collapse onto the model directory and collide with a living {@code <segment>.ecore}
	 * file that already lives there (which would fail directory creation on any OS).
	 */
	public static String corpusHost(String nsUriBase) {
		if (nsUriBase == null) {
			return "";
		}
		String noScheme = nsUriBase.replaceFirst("^[a-zA-Z][a-zA-Z0-9+.-]*://", "");
		int slash = noScheme.indexOf('/');
		String authority = slash < 0 ? noScheme : noScheme.substring(0, slash);
		if (!authority.isEmpty()) {
			return authority;
		}
		String path = slash < 0 ? "" : noScheme.substring(slash + 1);
		while (path.endsWith("/")) {
			path = path.substring(0, path.length() - 1);
		}
		int last = path.lastIndexOf('/');
		return last < 0 ? path : path.substring(last + 1);
	}

	/**
	 * The project-relative model directory that directly holds the version-free tip Ecore
	 * ({@code <modelDir>/<modelFileBaseName>.ecore}) — the PDE {@code model} or the Maven
	 * {@code src/main/resources/model}, whichever actually contains the tip. Unlike
	 * {@link #detectModelDirectory}, this keys off the tip <b>file</b> rather than a
	 * {@code <host>/<segment>} corpus, so it does not need to know the corpus segment (which a brown-field
	 * project may not carry in its settings). Falls back to {@code preferred} (or the Maven default) when
	 * no candidate holds the tip.
	 */
	public static String detectModelDirectoryForTip(Path projectRoot, String modelFileBaseName, String preferred) {
		String pref = preferred == null ? "" : preferred.trim();
		String base = modelFileBaseName == null ? "" : modelFileBaseName.trim();
		if (!base.isEmpty()) {
			if (!pref.isEmpty() && Files.isRegularFile(projectRoot.resolve(pref).resolve(base + ".ecore"))) {
				return pref;
			}
			for (String candidate : new String[] { "src/main/resources/model", "model" }) {
				if (Files.isRegularFile(projectRoot.resolve(candidate).resolve(base + ".ecore"))) {
					return candidate;
				}
			}
		}
		return pref.isEmpty() ? "src/main/resources/model" : pref;
	}

	/** Whether {@code <modelDir>/<host>/<modelName>} is a directory — the corpus root the scan reads under. */
	private static boolean hasCorpus(Path modelDir, String host, String modelName) {
		return host != null && !host.isEmpty() && modelName != null && !modelName.isEmpty()
				&& Files.isDirectory(modelDir.resolve(host).resolve(modelName));
	}

	/** Scans the project (skipping build output) for a {@code <host>/<Model>} corpus, returning its parent
	 *  (the model directory), project-relative, or {@code null}. */
	private static String scanForCorpus(Path projectRoot, String host, String modelName) {
		if (host == null || host.isEmpty() || modelName == null || modelName.isEmpty()
				|| !Files.isDirectory(projectRoot)) {
			return null;
		}
		try (java.util.stream.Stream<Path> walk = Files.walk(projectRoot)) {
			for (Path p : (Iterable<Path>) walk::iterator) {
				if (!Files.isDirectory(p) || !modelName.equals(p.getFileName().toString())) {
					continue;
				}
				Path parent = p.getParent();
				if (parent == null || !host.equals(String.valueOf(parent.getFileName())) || excluded(projectRoot, p)) {
					continue;
				}
				Path modelDir = parent.getParent();
				if (modelDir == null || !modelDir.startsWith(projectRoot)) {
					continue;
				}
				return modelDir.equals(projectRoot) ? "" : projectRoot.relativize(modelDir).toString().replace('\\', '/');
			}
		} catch (IOException e) {
			return null;
		}
		return null;
	}

	private static boolean excluded(Path projectRoot, Path p) {
		for (Path seg : projectRoot.relativize(p)) {
			String s = seg.toString();
			if (s.equals("target") || s.equals("bin") || s.equals(".git") || s.equals(".metadata")) {
				return true;
			}
		}
		return false;
	}

	/**
	 * The project-relative Java source directory the generated copier/migrator/runtime code lives under,
	 * for a project with no genmodel selection to key off — the Lineage overview and the builder's checks,
	 * which have only the project root and its settings. The generated code sits under
	 * {@code <outputDir>/<basePackage>/…}, so this is keyed on the base package: it honors {@code preferred}
	 * (the persisted {@code OUTPUT_DIRECTORY}) when its {@code <basePackage>} directory is present; otherwise
	 * a genmodel's declared source folder, then the {@code .classpath} source folder holding the base
	 * package, then the conventional roots ({@code src/main/java} for Maven, {@code src}/{@code src-gen} for
	 * a PDE plug-in). This lets a PDE project's copier/migrator badges resolve against the real source folder
	 * even without the persisted setting. Falls back to a located genmodel/{@code .classpath} source (even if
	 * empty), else {@code preferred} (or the Maven default). Best-effort: an unreadable genmodel or
	 * {@code .classpath} never fails detection — it drops through to conventional probing.
	 */
	public static String detectOutputDirectory(Path projectRoot, String basePackage, String preferred) {
		String pref = preferred == null ? "" : preferred.trim();
		if (!pref.isEmpty() && holdsPackage(projectRoot.resolve(pref), basePackage)) {
			return pref;
		}
		String fromGenmodel = null;
		String fromClasspath = null;
		try {
			fromGenmodel = firstGenmodelSourceDirectory(projectRoot);
			if (fromGenmodel != null && holdsPackage(projectRoot.resolve(fromGenmodel), basePackage)) {
				return fromGenmodel;
			}
			fromClasspath = classpathSourceDirectory(projectRoot, basePackage);
			if (fromClasspath != null && holdsPackage(projectRoot.resolve(fromClasspath), basePackage)) {
				return fromClasspath;
			}
		} catch (IOException e) {
			// unreadable genmodel / .classpath — fall through to conventional probing
		}
		for (String candidate : new String[] { "src/main/java", "src", "src-gen" }) {
			if (holdsPackage(projectRoot.resolve(candidate), basePackage)) {
				return candidate;
			}
		}
		if (fromGenmodel != null) {
			return fromGenmodel;
		}
		if (fromClasspath != null) {
			return fromClasspath;
		}
		return pref.isEmpty() ? "src/main/java" : pref;
	}

	/** Whether {@code <sourceDir>/<basePackage>} (the base package as a folder path) is a directory. */
	private static boolean holdsPackage(Path sourceDir, String basePackage) {
		return basePackage != null && !basePackage.isEmpty()
				&& Files.isDirectory(sourceDir.resolve(basePackage.replace('.', '/')));
	}

	/** The declared source folder of the first genmodel found in the project (skipping build output), or
	 *  {@code null} when there is none or it declares no usable {@code modelDirectory}. */
	private static String firstGenmodelSourceDirectory(Path projectRoot) throws IOException {
		if (!Files.isDirectory(projectRoot)) {
			return null;
		}
		try (java.util.stream.Stream<Path> walk = Files.walk(projectRoot)) {
			for (Path p : (Iterable<Path>) walk::iterator) {
				if (Files.isRegularFile(p) && p.getFileName().toString().endsWith(".genmodel")
						&& !excluded(projectRoot, p)) {
					String src = genmodelSourceDirectory(p);
					if (src != null) {
						return src;
					}
				}
			}
		}
		return null;
	}

	/**
	 * The project-relative resource root a portable {@code <model>.evolution} ships from — the bundle /
	 * classpath root, which the model folder sits under. By convention the model folder is the corpus's
	 * {@code model} directory, so this strips a trailing {@code model} segment: {@code
	 * src/main/resources/model} → {@code src/main/resources} (Maven), {@code model} → {@code ""} (a PDE
	 * plug-in's project root). A model folder that is not the conventional {@code model} is treated as the
	 * resource root itself. The {@code ""} result means the project root.
	 */
	public static String resolveResourceDirectory(String modelDirectory) {
		if (modelDirectory == null) {
			return "";
		}
		String d = modelDirectory.trim().replace('\\', '/');
		while (d.endsWith("/")) {
			d = d.substring(0, d.length() - 1);
		}
		if (d.equals("model")) {
			return "";
		}
		if (d.endsWith("/model")) {
			return d.substring(0, d.length() - "/model".length());
		}
		return d;
	}

	/**
	 * The project-relative source directory an EMF genmodel emits into — its {@code modelDirectory}
	 * ({@code /MyModel/src}) with the leading {@code /<project>/} stripped — or {@code null} if the
	 * genmodel is absent/unreadable or declares no usable {@code modelDirectory}.
	 */
	static String genmodelSourceDirectory(Path genmodel) throws IOException {
		if (genmodel == null || !Files.isRegularFile(genmodel)) {
			return null;
		}
		try {
			Document doc = newDocumentBuilderFactory().newDocumentBuilder().parse(genmodel.toFile());
			String stripped = stripLeadingProjectSegment(doc.getDocumentElement().getAttribute("modelDirectory"));
			return stripped == null || stripped.isEmpty() ? null : stripped;
		} catch (IOException e) {
			throw e;
		} catch (Exception e) {
			return null; // not parseable as a genmodel — fall through to the next detector
		}
	}

	/** The {@code .classpath} source folder that best fits {@code basePackage}, else the first, else null. */
	static String classpathSourceDirectory(Path projectRoot, String basePackage) throws IOException {
		List<String> sources = classpathSourceDirectories(projectRoot);
		if (sources.isEmpty()) {
			return null;
		}
		if (basePackage != null && !basePackage.isEmpty()) {
			String pkgPath = basePackage.replace('.', '/');
			for (String source : sources) {
				if (Files.isDirectory(projectRoot.resolve(source).resolve(pkgPath))) {
					return source;
				}
			}
		}
		return sources.get(0);
	}

	/**
	 * Every {@code kind="src"} source folder declared in the project's {@code .classpath}, project-relative,
	 * with test source folders sorted last. Project-reference entries ({@code path="/OtherProject"}) are
	 * skipped. Empty when there is no {@code .classpath} or it declares no source folders.
	 */
	static List<String> classpathSourceDirectories(Path projectRoot) throws IOException {
		List<String> main = new ArrayList<String>();
		List<String> test = new ArrayList<String>();
		Path dotClasspath = projectRoot.resolve(".classpath");
		if (!Files.isRegularFile(dotClasspath)) {
			return main;
		}
		try {
			Document doc = newDocumentBuilderFactory().newDocumentBuilder().parse(dotClasspath.toFile());
			NodeList entries = doc.getElementsByTagName("classpathentry");
			for (int i = 0; i < entries.getLength(); i++) {
				Element entry = (Element) entries.item(i);
				if (!"src".equals(entry.getAttribute("kind"))) {
					continue;
				}
				String path = entry.getAttribute("path");
				if (path == null || path.isEmpty() || path.startsWith("/")) {
					continue; // a "/OtherProject" reference, not a source folder in this project
				}
				(isTestEntry(path, entry) ? test : main).add(path);
			}
		} catch (Exception e) {
			return main; // unreadable .classpath — no detection
		}
		main.addAll(test);
		return main;
	}

	private static boolean isTestEntry(String path, Element entry) {
		if ("true".equals(entry.getAttribute("test"))) {
			return true;
		}
		NodeList attrs = entry.getElementsByTagName("attribute");
		for (int i = 0; i < attrs.getLength(); i++) {
			Element attr = (Element) attrs.item(i);
			if ("test".equals(attr.getAttribute("name")) && "true".equals(attr.getAttribute("value"))) {
				return true;
			}
		}
		return path.contains("test");
	}

	/** {@code /MyModel/src} → {@code src}; {@code /my-model/src/main/java} → {@code src/main/java}; a
	 *  path with no leading {@code /project} segment is returned as-is (trimmed). */
	static String stripLeadingProjectSegment(String modelDirectory) {
		if (modelDirectory == null) {
			return null;
		}
		String d = modelDirectory.trim().replace('\\', '/');
		if (d.startsWith("/")) {
			int second = d.indexOf('/', 1);
			return second < 0 ? "" : d.substring(second + 1);
		}
		return d;
	}

	private static DocumentBuilderFactory newDocumentBuilderFactory() {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(true);
		return factory;
	}
}
