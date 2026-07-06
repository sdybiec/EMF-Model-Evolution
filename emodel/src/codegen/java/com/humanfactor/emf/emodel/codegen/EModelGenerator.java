package com.humanfactor.emf.emodel.codegen;

import java.io.File;
import java.net.URL;
import java.util.Map;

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
 * Standalone (headless, no Eclipse workbench) EMF code generator for the EModel
 * metamodel. Loads {@code model/emodel.genmodel} and regenerates the model code
 * (Model project type) into a target directory.
 *
 * <p>
 * Usage: {@code EModelGenerator <genmodel-path> <output-src-dir>}. Invoked by the
 * {@code generate-model} Maven profile; see the project README / Phase 1 notes.
 * </p>
 *
 * <p>
 * Two things make this work without an Eclipse runtime:
 * </p>
 * <ul>
 * <li>The {@code usedGenPackages} reference to
 * {@code platform:/plugin/org.eclipse.emf.ecore/model/Ecore.genmodel} is URI-mapped
 * to the copy bundled inside the {@code org.eclipse.emf.ecore} jar.</li>
 * <li>The JMerge facade is forced to the JDOM implementation so JDT is not
 * required.</li>
 * </ul>
 */
public final class EModelGenerator {

	private EModelGenerator() {
	}

	public static void main(String[] args) throws Exception {
		String genmodelPath = args.length > 0 ? args[0] : "model/emodel.genmodel";
		String outputDir = args.length > 1 ? args[1] : "target/generated-sources/emodel";

		File genmodelFile = new File(genmodelPath).getAbsoluteFile();
		if (!genmodelFile.isFile()) {
			throw new IllegalArgumentException("GenModel not found: " + genmodelFile);
		}
		File outDir = new File(outputDir).getAbsoluteFile();
		outDir.mkdirs();

		System.out.println("[EModelGenerator] genmodel : " + genmodelFile);
		System.out.println("[EModelGenerator] output   : " + outDir);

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
		// internally (not just this resource set's) sees these mappings.
		Map<URI, URI> uriMap = URIConverter.URI_MAP;

		// Resolve the platform reference to the Ecore genmodel/ecore against the jar.
		mapJarModel(uriMap, "platform:/plugin/org.eclipse.emf.ecore/model/Ecore.genmodel", "/model/Ecore.genmodel");
		mapJarModel(uriMap, "platform:/plugin/org.eclipse.emf.ecore/model/Ecore.ecore", "/model/Ecore.ecore");

		// Route generated output: genModel.modelDirectory "/gen" becomes
		// platform:/resource/gen/... which we rewrite to the real output dir.
		uriMap.put(URI.createURI("platform:/resource/gen/"),
				URI.createFileURI(outDir.getAbsolutePath() + File.separator));

		Resource genResource = resourceSet.getResource(URI.createFileURI(genmodelFile.getAbsolutePath()), true);
		GenModel genModel = (GenModel) genResource.getContents().get(0);
		EcoreUtil.resolveAll(resourceSet);

		// Override the Eclipse-workspace modelDirectory with our routed location.
		genModel.setModelDirectory("/gen");
		genModel.setCanGenerate(true);
		genModel.setValidateModel(false);

		Diagnostic consistency = genModel.diagnose();
		if (consistency.getSeverity() == Diagnostic.ERROR) {
			System.err.println("[EModelGenerator] GenModel consistency errors:");
			printDiagnostic(consistency);
			throw new IllegalStateException("GenModel failed consistency check");
		}

		Generator generator = new Generator();
		// Register the genmodel generator adapter factory; without it the generator
		// finds no adapter and silently produces nothing.
		generator.getAdapterFactoryDescriptorRegistry().addDescriptor(GenModelPackage.eNS_URI,
				GenModelGeneratorAdapterFactory.DESCRIPTOR);
		generator.setInput(genModel);
		// The generator writes output through its options' resource set; use the one
		// that carries our platform:/resource/gen -> outputDir mapping.
		generator.getOptions().resourceSet = resourceSet;
		generator.getOptions().forceOverwrite = true;

		Diagnostic result = generator.generate(genModel, GenBaseGeneratorAdapter.MODEL_PROJECT_TYPE,
				new BasicMonitor.Printing(System.out));

		System.out.println("[EModelGenerator] result severity = " + result.getSeverity());
		printDiagnostic(result);
		long javaCount;
		try (java.util.stream.Stream<java.nio.file.Path> walk = java.nio.file.Files.walk(outDir.toPath())) {
			javaCount = walk.filter(p -> p.toString().endsWith(".java")).count();
		}
		System.out.println("[EModelGenerator] .java files written = " + javaCount);
		if (result.getSeverity() == Diagnostic.ERROR) {
			throw new IllegalStateException("EMF generation failed");
		}
		System.out.println("[EModelGenerator] Done. Generated model code under " + outDir);
	}

	private static void mapJarModel(Map<URI, URI> uriMap, String platformUri, String jarResource) {
		URL url = EcorePackage.class.getResource(jarResource);
		if (url == null) {
			throw new IllegalStateException("Could not locate " + jarResource + " on the classpath");
		}
		uriMap.put(URI.createURI(platformUri), URI.createURI(url.toString()));
	}

	private static void printDiagnostic(Diagnostic diagnostic) {
		if (diagnostic.getSeverity() != Diagnostic.OK) {
			System.out.println(diagnostic.getMessage());
			for (Diagnostic child : diagnostic.getChildren()) {
				System.out.println("  - " + child.getMessage());
			}
		}
	}
}
