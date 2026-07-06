package com.humanfactor.emf.codegen.maven;

import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.emf.codegen.ecore.generator.Generator;
import org.eclipse.emf.codegen.ecore.genmodel.GenModel;
import org.eclipse.emf.codegen.ecore.genmodel.GenModelPackage;
import org.eclipse.emf.codegen.ecore.genmodel.generator.GenBaseGeneratorAdapter;
import org.eclipse.emf.codegen.ecore.genmodel.generator.GenModelGeneratorAdapterFactory;
import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.Diagnostic;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.URIConverter;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.impl.EcoreResourceFactoryImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;

/**
 * Standalone (headless, no Eclipse workbench) EMF code-generation engine. Given a
 * {@code .genmodel}, it regenerates the requested project types (MODEL / EDIT /
 * EDITOR / TESTS) into a single output directory, using JMerge so
 * {@code @generated NOT} hand edits survive.
 *
 * <p>
 * This is a plain library class with no Maven or Eclipse-runtime dependency, so
 * it is equally usable from the {@link GenerateMojo}, a JUnit test, or a
 * {@code main}. Two things make it work without an Eclipse runtime:
 * </p>
 * <ul>
 * <li>the {@code usedGenPackages} reference to
 * {@code platform:/plugin/org.eclipse.emf.ecore/model/Ecore.genmodel} is
 * URI-mapped to the copy bundled inside the {@code org.eclipse.emf.ecore}
 * jar;</li>
 * <li>the genmodel's {@code modelDirectory} is routed to the chosen output
 * directory via the global {@code URIConverter.URI_MAP}.</li>
 * </ul>
 *
 * <p>
 * The engine mutates process-global EMF statics ({@code URIConverter.URI_MAP},
 * the package registries). It snapshots and restores the {@code URI_MAP} keys it
 * adds so repeated in-process invocations do not leak; for stronger isolation in
 * large parallel reactors, run it in a dedicated class loader (as
 * {@link GenerateMojo} does).
 * </p>
 */
public final class GenerationEngine {

	/** Project types the engine can generate, mapping to EMF's adapter constants. */
	public static final String MODEL = "MODEL";
	public static final String EDIT = "EDIT";
	public static final String EDITOR = "EDITOR";
	public static final String TESTS = "TESTS";

	/** Sentinel the genmodel directories are pointed at, mapped to the output dir. */
	private static final String OUTPUT_SENTINEL = "/emf-codegen-out";

	private GenerationEngine() {
	}

	/**
	 * Generates the requested project types from a genmodel into an output
	 * directory. Signature uses only JDK types so it can be invoked reflectively
	 * across an isolating class loader.
	 *
	 * @param genmodelPath  path to the {@code .genmodel}.
	 * @param outputDir     directory the generated sources are written to.
	 * @param projectTypes  which project types to generate (MODEL / EDIT / EDITOR /
	 *                      TESTS); MODEL if null/empty.
	 * @param forceOverwrite overwrite even where JMerge would otherwise skip.
	 * @param uriMappings   extra {@code sourceURI -> targetURI} mappings applied to
	 *                      the global URI map (e.g. to resolve referenced models);
	 *                      may be null.
	 * @return a human-readable summary line.
	 * @throws GenerationException on a missing genmodel, consistency errors, or a
	 *                             generator ERROR diagnostic.
	 */
	public static String run(String genmodelPath, String outputDir, String[] projectTypes, boolean forceOverwrite,
			Map<String, String> uriMappings) throws GenerationException {

		File genmodelFile = new File(genmodelPath).getAbsoluteFile();
		if (!genmodelFile.isFile()) {
			throw new GenerationException("GenModel not found: " + genmodelFile);
		}
		File outDir = new File(outputDir).getAbsoluteFile();
		outDir.mkdirs();

		Set<String> types = new LinkedHashSet<String>();
		if (projectTypes == null || projectTypes.length == 0) {
			types.add(MODEL);
		} else {
			for (String t : projectTypes) {
				types.add(t.trim().toUpperCase());
			}
		}

		// Register the metamodels used to read the genmodel/ecore.
		EcorePackage.eINSTANCE.eClass();
		GenModelPackage.eINSTANCE.eClass();

		ResourceSet resourceSet = new ResourceSetImpl();
		Resource.Factory.Registry factories = resourceSet.getResourceFactoryRegistry();
		factories.getExtensionToFactoryMap().put("ecore", new EcoreResourceFactoryImpl());
		factories.getExtensionToFactoryMap().put("genmodel", new EcoreResourceFactoryImpl());
		factories.getExtensionToFactoryMap().put(Resource.Factory.Registry.DEFAULT_EXTENSION,
				new XMIResourceFactoryImpl());
		resourceSet.getPackageRegistry().put(EcorePackage.eNS_URI, EcorePackage.eINSTANCE);
		resourceSet.getPackageRegistry().put(GenModelPackage.eNS_URI, GenModelPackage.eINSTANCE);

		// Use EMF's GLOBAL URI map so every URIConverter the generator creates
		// internally (not just this resource set's) sees these mappings. Track the
		// keys we add so we can remove them afterwards (in-process leak avoidance).
		Map<URI, URI> uriMap = URIConverter.URI_MAP;
		List<URI> addedKeys = new ArrayList<URI>();
		try {
			addMapping(uriMap, addedKeys, "platform:/plugin/org.eclipse.emf.ecore/model/Ecore.genmodel",
					jarModelURI("/model/Ecore.genmodel"));
			addMapping(uriMap, addedKeys, "platform:/plugin/org.eclipse.emf.ecore/model/Ecore.ecore",
					jarModelURI("/model/Ecore.ecore"));
			if (uriMappings != null) {
				for (Map.Entry<String, String> e : uriMappings.entrySet()) {
					addMapping(uriMap, addedKeys, e.getKey(), URI.createURI(e.getValue()));
				}
			}

			// Route generated output: the genmodel directories are pointed at a sentinel
			// which is mapped to the real output dir.
			URI outputSentinel = URI.createURI("platform:/resource" + OUTPUT_SENTINEL + "/");
			URI outputTarget = URI.createFileURI(outDir.getAbsolutePath() + File.separator);
			uriMap.put(outputSentinel, outputTarget);
			addedKeys.add(outputSentinel);

			Resource genResource = resourceSet.getResource(URI.createFileURI(genmodelFile.getAbsolutePath()), true);
			GenModel genModel = (GenModel) genResource.getContents().get(0);
			EcoreUtil.resolveAll(resourceSet);

			// Override the Eclipse-workspace directories with our routed location.
			if (types.contains(MODEL)) {
				genModel.setModelDirectory(OUTPUT_SENTINEL);
			}
			if (types.contains(EDIT)) {
				genModel.setEditDirectory(OUTPUT_SENTINEL);
			}
			if (types.contains(EDITOR)) {
				genModel.setEditorDirectory(OUTPUT_SENTINEL);
			}
			if (types.contains(TESTS)) {
				genModel.setTestsDirectory(OUTPUT_SENTINEL);
			}
			genModel.setCanGenerate(true);
			genModel.setValidateModel(false);

			Diagnostic consistency = genModel.diagnose();
			if (consistency.getSeverity() == Diagnostic.ERROR) {
				throw new GenerationException("GenModel failed its consistency check:\n" + format(consistency));
			}

			Generator generator = new Generator();
			// Without this descriptor the generator finds no adapter and silently
			// produces nothing.
			generator.getAdapterFactoryDescriptorRegistry().addDescriptor(GenModelPackage.eNS_URI,
					GenModelGeneratorAdapterFactory.DESCRIPTOR);
			generator.setInput(genModel);
			generator.getOptions().resourceSet = resourceSet;
			generator.getOptions().forceOverwrite = forceOverwrite;

			for (String type : types) {
				Diagnostic result = generator.generate(genModel, projectTypeConstant(type),
						new BasicMonitor());
				if (result.getSeverity() == Diagnostic.ERROR) {
					throw new GenerationException("EMF generation failed for project type " + type + ":\n"
							+ format(result));
				}
			}

			return "Generated " + types + " from " + genmodelFile.getName() + " into " + outDir;
		} finally {
			for (URI key : addedKeys) {
				uriMap.remove(key);
			}
		}
	}

	private static String projectTypeConstant(String type) throws GenerationException {
		if (MODEL.equals(type)) {
			return GenBaseGeneratorAdapter.MODEL_PROJECT_TYPE;
		} else if (EDIT.equals(type)) {
			return GenBaseGeneratorAdapter.EDIT_PROJECT_TYPE;
		} else if (EDITOR.equals(type)) {
			return GenBaseGeneratorAdapter.EDITOR_PROJECT_TYPE;
		} else if (TESTS.equals(type)) {
			return GenBaseGeneratorAdapter.TESTS_PROJECT_TYPE;
		}
		throw new GenerationException("Unknown project type '" + type + "' (expected MODEL, EDIT, EDITOR or TESTS)");
	}

	private static void addMapping(Map<URI, URI> uriMap, List<URI> addedKeys, String sourceUri, URI targetUri) {
		URI key = URI.createURI(sourceUri);
		uriMap.put(key, targetUri);
		addedKeys.add(key);
	}

	private static URI jarModelURI(String jarResource) throws GenerationException {
		URL url = EcorePackage.class.getResource(jarResource);
		if (url == null) {
			throw new GenerationException("Could not locate " + jarResource
					+ " on the classpath (is org.eclipse.emf.ecore a plugin dependency?)");
		}
		return URI.createURI(url.toString());
	}

	private static String format(Diagnostic diagnostic) {
		StringBuilder sb = new StringBuilder();
		format(diagnostic, sb, "");
		return sb.toString();
	}

	private static void format(Diagnostic diagnostic, StringBuilder sb, String indent) {
		if (diagnostic.getSeverity() != Diagnostic.OK && diagnostic.getMessage() != null) {
			sb.append(indent).append(diagnostic.getMessage()).append('\n');
		}
		for (Diagnostic child : diagnostic.getChildren()) {
			format(child, sb, indent + "  ");
		}
	}
}
