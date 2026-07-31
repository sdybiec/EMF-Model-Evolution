package com.humanfactor.emf.tools.render;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.humanfactor.emf.tools.spec.EModelProjectSpec.PackagingStyle;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;

/**
 * The one place that maps a bundle's <b>packaging</b> to its <b>file locations</b> — where the {@code
 * plugin.xml}, the Java source, and the Ecore corpus live within a module, and how the {@code plugin.xml}
 * ships (the {@code BundleLayout} seam of the v2 design, §8). Two shapes: <b>native PDE</b> (bundle-root
 * {@code plugin.xml}, {@code src/} + {@code model/}, {@code plugin.xml} listed in {@code bin.includes}) and
 * <b>Maven/Tycho</b> (the Maven layout — {@code src/main/java} + {@code src/main/resources}, {@code plugin.xml}
 * shipped via the resources copy). Callers ask the layout for a path instead of branching on packaging
 * themselves, so the packaging conditionals that were scattered across the scaffolds live here once.
 *
 * <p>The <em>jar-relative</em> resource directory ({@code model/}) is packaging-independent (Maven/Tycho copy
 * {@code src/main/resources} to the jar root, so the Ecores land at the same {@code model/…} location a native
 * PDE bundle ships them at) — see {@link #jarResourceDir()} and {@link Lineage}'s location derivation.
 * Immutable; JDK-only.
 */
public final class BundleLayout {

	private final boolean nativePde;

	private BundleLayout(boolean nativePde) {
		this.nativePde = nativePde;
	}

	/** The layout for a packaging style ({@link PackagingStyle#PDE} is native PDE; {@code MAVEN}/{@code TYCHO} use the Maven layout). */
	public static BundleLayout of(PackagingStyle packaging) {
		return new BundleLayout(packaging == PackagingStyle.PDE);
	}

	/** The layout for a project spec. */
	public static BundleLayout of(EModelProjectSpec spec) {
		return of(spec.getPackaging());
	}

	/** Whether this is the native-PDE layout (bundle-root {@code plugin.xml}, {@code src/} + {@code model/}). */
	public boolean isNativePde() {
		return nativePde;
	}

	/** The module-relative Java source folder — {@code src} (native PDE) or {@code src/main/java} (Maven/Tycho). */
	public String javaDir() {
		return nativePde ? "src" : "src/main/java";
	}

	/** The module-relative source-tree corpus (Ecore) folder — {@code model} (PDE) or {@code src/main/resources/model}. */
	public String modelDir() {
		return nativePde ? "model" : "src/main/resources/model";
	}

	/** The module-relative resource root — the bundle root ({@code ""}) (PDE) or {@code src/main/resources} (Maven/Tycho). */
	public String resourceRoot() {
		return nativePde ? "" : "src/main/resources";
	}

	/** The module-relative {@code plugin.xml} path — {@code plugin.xml} at the bundle root (PDE) or {@code src/main/resources/plugin.xml}. */
	public String pluginXmlPath() {
		return nativePde ? "plugin.xml" : "src/main/resources/plugin.xml";
	}

	/** {@code plugin.xml} resolved under {@code moduleRoot}. */
	public Path pluginXml(Path moduleRoot) {
		return moduleRoot.resolve(pluginXmlPath());
	}

	/**
	 * Whether {@code plugin.xml} must be listed in {@code bin.includes} to ship — true for native PDE (it sits at
	 * the bundle root, so a PDE build only packages it if {@code bin.includes} names it); false for Maven/Tycho
	 * (it sits under {@code src/main/resources} and ships via the resources copy).
	 */
	public boolean pluginXmlShippedViaBinIncludes() {
		return nativePde;
	}

	/** The jar-relative resource directory the Ecores/genmodels ship under — {@code model} for every packaging. */
	public String jarResourceDir() {
		return "model";
	}

	/**
	 * The source-tree directory that holds the Ecore corpus / resources and must exist for the build — {@code
	 * model} (native PDE: the corpus dir at the bundle root) or {@code src/main/resources} (Maven/Tycho: the
	 * resource root). A {@code build.properties} {@code source..} / {@code bin.includes} or a {@code .classpath}
	 * entry that names an absent folder fails a PDE/Tycho plug-in build, so callers ensure it exists — even for a
	 * module with no content of that kind yet (an empty legacy, a dynamic model with no Java).
	 */
	public String resourceSourceDir() {
		return nativePde ? modelDir() : resourceRoot();
	}

	/**
	 * The framework-managed {@code build.properties} {@code bin.includes} entries a bundle must ship: always
	 * {@code META-INF/} and the bundle root ({@code .}), plus — for a <em>native PDE</em> corpus-bearing bundle —
	 * the {@code model/} corpus directory. On native PDE there is no resources copy, so the Ecores ship only if
	 * {@code bin.includes} names {@code model/}; on Maven/Tycho the corpus is copied to the output root and ships
	 * through {@code .}, so listing {@code model/} (i.e. {@code src/main/resources/}) would package a stray second
	 * copy — hence it is omitted. This is the {@code build.properties} counterpart to {@link
	 * BundleDependencies}'s manifest content: the layout half of a bundle's managed shipping set.
	 *
	 * @param shipsCorpus whether the bundle carries the Ecore corpus (the model/legacy/migration bundles do; a
	 *            dedicated runtime bundle does not)
	 */
	public List<String> managedBinIncludes(boolean shipsCorpus) {
		List<String> entries = new ArrayList<String>();
		entries.add("META-INF/");
		entries.add(".");
		if (nativePde && shipsCorpus) {
			entries.add(jarResourceDir() + "/");
		}
		return entries;
	}
}
