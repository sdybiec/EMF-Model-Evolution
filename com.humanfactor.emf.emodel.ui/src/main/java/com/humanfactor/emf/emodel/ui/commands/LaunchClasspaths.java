package com.humanfactor.emf.emodel.ui.commands;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.eclipse.core.runtime.FileLocator;
import org.eclipse.core.runtime.Path;
import org.eclipse.core.runtime.Platform;
import org.eclipse.debug.core.ILaunchConfigurationWorkingCopy;
import org.eclipse.jdt.launching.IJavaLaunchConfigurationConstants;
import org.eclipse.jdt.launching.IRuntimeClasspathEntry;
import org.eclipse.jdt.launching.JavaRuntime;
import org.osgi.framework.Bundle;
import org.osgi.framework.wiring.BundleWire;
import org.osgi.framework.wiring.BundleWiring;

import com.humanfactor.emf.emodel.ui.EModelStatus;

/**
 * Puts the Cambium framework runtime on a Java-application launch's classpath. The framework CLIs
 * ({@code WriteEvolutionCli}, {@code BatchUpgradeCli}) and the evolution-build machinery live in the
 * framework bundles ({@code com.humanfactor.emf.*}), not in the target project — so a launch that runs
 * them on the plain project classpath fails with "Could not find or load main class" whenever the
 * project does not itself depend on the framework. This appends the framework bundle jars (and their
 * EMF / SLF4J dependencies, walked from the OSGi wiring) after the project's own entries.
 *
 * <p>Best-effort: any failure leaves the default project classpath untouched, so a well-configured
 * project (one that already carries the framework) is never made worse.
 */
final class LaunchClasspaths {

	/** The tops of the framework runtime stack; their transitive framework wiring is added too. */
	private static final String[] SEED_BUNDLES = {
			"com.humanfactor.emf.emodel", // WriteEvolutionCli / BatchUpgradeCli + EModelEvolutionUtil
			"com.humanfactor.emf.emodel.evolutionbuilder.projectmap", // the scan-driven evolution builder
			"com.humanfactor.emf.util.projectmap.standalone", // the standalone project map the scan uses
	};

	/**
	 * The core Eclipse platform bundles the framework runtime (and EMF) link against — even standalone.
	 * {@code org.eclipse.osgi} provides {@code org.osgi.framework.*} (e.g. {@code FrameworkUtil}) and
	 * {@code org.eclipse.equinox.common} provides {@code org.eclipse.core.runtime.*} (e.g. {@code Platform}).
	 * The framework and EMF only <i>call</i> these on the Eclipse code path — guarded by
	 * {@code EMFPlugin.IS_ECLIPSE_RUNNING} — but their classes must still <i>resolve</i> when a referencing
	 * class is loaded, and EMF's own running-in-Eclipse probe ({@code Platform.isRunning()}) touches
	 * {@code FrameworkUtil}. When the target project does not itself carry the full platform stack, adding
	 * the framework jars without these leaves {@code Platform} loadable but {@code FrameworkUtil} missing —
	 * surfacing as {@code NoClassDefFoundError: org/osgi/framework/FrameworkUtil} on the launched CLI. These
	 * are added when resolvable to a jar; on the plain launch JVM {@code Platform.isRunning()} still returns
	 * false (no OSGi container is started), so the CLI stays on its standalone path.
	 */
	private static final String[] PLATFORM_BUNDLES = {
			"org.eclipse.osgi", // org.osgi.framework.* (FrameworkUtil)
			"org.eclipse.equinox.common", // org.eclipse.core.runtime.* (Platform, IStatus, ...)
			"org.eclipse.core.runtime",
			"org.eclipse.core.contenttype",
			"org.eclipse.equinox.registry",
			"org.eclipse.equinox.preferences",
			"org.eclipse.core.jobs",
	};

	private LaunchClasspaths() {
	}

	/**
	 * Sets the launch's classpath to the project's default entries followed by the framework bundle jars,
	 * so the framework main class resolves. A no-op (leaving the default classpath) if the framework
	 * bundles cannot be located or anything else goes wrong.
	 */
	static void addFrameworkRuntime(ILaunchConfigurationWorkingCopy wc) {
		try {
			List<String> jars = frameworkBundleJars();
			if (jars.isEmpty()) {
				return;
			}
			List<String> mementos = new ArrayList<String>();
			for (IRuntimeClasspathEntry entry : JavaRuntime.computeUnresolvedRuntimeClasspath(wc)) {
				mementos.add(entry.getMemento());
			}
			for (String jar : jars) {
				mementos.add(JavaRuntime.newArchiveRuntimeClasspathEntry(new Path(jar)).getMemento());
			}
			wc.setAttribute(IJavaLaunchConfigurationConstants.ATTR_CLASSPATH, mementos);
			wc.setAttribute(IJavaLaunchConfigurationConstants.ATTR_DEFAULT_CLASSPATH, false);
		} catch (Exception e) {
			EModelStatus.log("Could not add the Cambium framework runtime to the launch classpath; "
					+ "falling back to the project classpath.", e);
		}
	}

	private static List<String> frameworkBundleJars() {
		Set<Bundle> bundles = new LinkedHashSet<Bundle>();
		for (String bsn : SEED_BUNDLES) {
			collect(Platform.getBundle(bsn), bundles);
		}
		// The core platform bundles the framework/EMF classes bind to. Added directly (not walked), so we
		// pull in exactly the org.osgi.framework / org.eclipse.core.runtime providers and not the whole
		// platform. A bundle absent from this install is skipped.
		for (String bsn : PLATFORM_BUNDLES) {
			Bundle bundle = Platform.getBundle(bsn);
			if (bundle != null) {
				bundles.add(bundle);
			}
		}
		List<String> jars = new ArrayList<String>();
		for (Bundle bundle : bundles) {
			try {
				Optional<File> file = FileLocator.getBundleFileLocation(bundle);
				if (file.isPresent()) {
					jars.add(file.get().getAbsolutePath());
				}
			} catch (Exception ignored) {
				// skip a bundle that cannot be resolved to a file on disk
			}
		}
		return jars;
	}

	/** Adds {@code bundle} and its transitively-required framework bundles (only) to {@code acc}. */
	private static void collect(Bundle bundle, Set<Bundle> acc) {
		if (bundle == null || !isFramework(bundle) || !acc.add(bundle)) {
			return;
		}
		BundleWiring wiring = bundle.adapt(BundleWiring.class);
		if (wiring == null) {
			return;
		}
		for (BundleWire wire : wiring.getRequiredWires(null)) {
			BundleWiring provider = wire.getProviderWiring();
			if (provider != null) {
				collect(provider.getBundle(), acc);
			}
		}
	}

	/** The framework runtime + its EMF / SLF4J deps — not the whole Eclipse platform. */
	private static boolean isFramework(Bundle bundle) {
		String name = bundle.getSymbolicName();
		return name != null && (name.startsWith("com.humanfactor.emf")
				|| name.startsWith("org.eclipse.emf") || name.contains("slf4j"));
	}
}
