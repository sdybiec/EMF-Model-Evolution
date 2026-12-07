package com.humanfactor.emf.emodel.impl;

/**
 * The bundle's optional imports, and whether each is present. The emodel bundle imports
 * {@code org.eclipse.emf.codegen.ecore.genmodel} and {@code org.osgi.framework} with
 * {@code resolution:=optional}: an application that builds its evolution from {@code .ecore} files or from
 * descriptors that name their classes, and upgrades its models, needs neither. The code paths that do need
 * one check here first and fail with a message that says what is missing, rather than with a
 * {@link NoClassDefFoundError}.
 * <p>
 * Internal: not API. The package is exported with {@code x-internal:=true}.
 *
 * @since 1.1.0
 */
public final class OptionalDependencies {

	private static final String GEN_MODEL = "org.eclipse.emf.codegen.ecore.genmodel.GenModel";
	private static final String BUNDLE = "org.osgi.framework.Bundle";

	private static final boolean CODEGEN = isPresent(GEN_MODEL);
	private static final boolean OSGI_FRAMEWORK = isPresent(BUNDLE);

	private OptionalDependencies() {
	}

	/** Whether EMF's GenModel ({@code org.eclipse.emf.codegen.ecore}) can be loaded. */
	public static boolean isCodegenAvailable() {
		return CODEGEN;
	}

	/** Whether the OSGi framework API ({@code org.osgi.framework}) can be loaded. */
	public static boolean isOsgiFrameworkAvailable() {
		return OSGI_FRAMEWORK;
	}

	/**
	 * The message for a step that needs EMF's GenModel when it is not there.
	 *
	 * @param what what needed it, as in "Reading the GenModel x.genmodel"
	 */
	public static String codegenMissing(String what) {
		return what + " needs EMF's GenModel (org.eclipse.emf.codegen.ecore), which is not available. Add it to the"
				+ " classpath or install the bundle, or name the package's classes in its descriptor so that no"
				+ " GenModel has to be read.";
	}

	/**
	 * The message for a step that needs the OSGi framework when it is not there.
	 *
	 * @param what what needed it
	 */
	public static String osgiFrameworkMissing(String what) {
		return what + " needs the OSGi framework (org.osgi.framework), which is not available.";
	}

	private static boolean isPresent(String className) {
		try {
			Class.forName(className, false, OptionalDependencies.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException | LinkageError e) {
			return false;
		}
	}
}
