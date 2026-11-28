package com.humanfactor.emf.emodel.ui.codegen;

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
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.impl.EcoreResourceFactoryImpl;

/**
 * Runs EMF's model-code generator on a {@code .genmodel} <b>inside the Eclipse workbench</b> — the engine
 * behind the <b>Cambium: Generate Model Code</b> action, the IDE / native-PDE equivalent of {@code mvn
 * emodel:generate-all} (which does not run without a pom).
 *
 * <p>Unlike the headless Maven-side generator ({@code GenerationEngine} in ModelForge, {@code modelforge-maven-plugin},
 * which routes output through the global URI map because there is no workspace), this runs in the workbench,
 * so the genmodel's own {@code modelDirectory} ({@code platform:/resource/<bundle>/src}) resolves against
 * the open workspace project — the same thing the EMF genmodel editor's <i>Generate Model Code</i> does.
 * Only the {@code MODEL} project type is generated (the framework's copiers/builders are model code; EDIT /
 * EDITOR / TESTS are not part of an evolution). JMerge preserves {@code @generated NOT} hand edits.
 */
public final class ModelCodeGenerator {

	private ModelCodeGenerator() {
	}

	/**
	 * Generates model code from the genmodel at {@code genmodelURI} (a {@code platform:/resource} URI for a
	 * workspace file, so output lands in the workspace). Returns the generator's {@link Diagnostic}; the
	 * caller checks its severity and refreshes the affected projects.
	 */
	public static Diagnostic generate(URI genmodelURI) {
		EcorePackage.eINSTANCE.eClass();
		GenModelPackage.eINSTANCE.eClass();

		ResourceSet resourceSet = new ResourceSetImpl();
		// Read the genmodel/ecore explicitly (robust even if the global factory registry is not primed).
		resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap().put("ecore",
				new EcoreResourceFactoryImpl());
		resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap().put("genmodel",
				new EcoreResourceFactoryImpl());

		Resource resource = resourceSet.getResource(genmodelURI, true);
		GenModel genModel = (GenModel) resource.getContents().get(0);
		EcoreUtil.resolveAll(resourceSet);

		genModel.setCanGenerate(true);
		genModel.setValidateModel(false);
		Diagnostic consistency = genModel.diagnose();
		if (consistency.getSeverity() == Diagnostic.ERROR) {
			return consistency;
		}

		Generator generator = new Generator();
		// Without this descriptor the generator finds no adapter and silently produces nothing.
		generator.getAdapterFactoryDescriptorRegistry().addDescriptor(GenModelPackage.eNS_URI,
				GenModelGeneratorAdapterFactory.DESCRIPTOR);
		generator.setInput(genModel);
		generator.getOptions().resourceSet = resourceSet;

		return generator.generate(genModel, GenBaseGeneratorAdapter.MODEL_PROJECT_TYPE, new BasicMonitor());
	}

	/** Renders a generator {@link Diagnostic} tree into a human-readable message (for an error dialog). */
	public static String format(Diagnostic diagnostic) {
		StringBuilder sb = new StringBuilder();
		format(diagnostic, sb, "");
		return sb.toString().trim();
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
