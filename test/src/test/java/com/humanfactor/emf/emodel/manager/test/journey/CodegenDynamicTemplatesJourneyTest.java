package com.humanfactor.emf.emodel.manager.test.journey;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.humanfactor.emf.codegen.maven.GenerationEngine;
import com.humanfactor.emf.codegen.maven.GenerationException;

/**
 * The code-generation engine refuses, outside Eclipse, a genmodel that sets {@code dynamicTemplates}, and fails any
 * run that writes an empty file.
 *
 * <p><b>Why refuse.</b> EMF copies the genmodel's {@code dynamicTemplates} into the generator's options, and those
 * then skip the precompiled template classes. Outside a running Eclipse, {@code JETEmitter} compiles nothing, so
 * each template generates an empty string. Into an empty directory that writes empty files; generating in place,
 * JMerge merges the empty source into the existing files and removes every {@code @generated} member. Either way
 * the build reports success. A generated editor of 59,448 bytes came back as 5,825 bytes of package line, imports
 * and comment.
 *
 * <p><b>Why the empty-file check as well.</b> A precompiled template class that cannot be loaded produces the same
 * empty string, since EMF's adapters fail quietly when the class is missing. The test provokes that with a factory
 * naming a class that does not exist.
 */
public class CodegenDynamicTemplatesJourneyTest extends JourneyTestBase {

	private static final String BROKEN_FACTORY = "com.example.codegen.broken.BrokenManifestGeneratorAdapterFactory";

	private static final String BROKEN_FACTORY_SOURCE = String.join("\n",
			"package com.example.codegen.broken;",
			"",
			"import org.eclipse.emf.codegen.ecore.genmodel.generator.GenModelGeneratorAdapter;",
			"import org.eclipse.emf.codegen.ecore.genmodel.generator.GenModelGeneratorAdapterFactory;",
			"import org.eclipse.emf.common.notify.Adapter;",
			"",
			"/** EMF's factory, except that the model manifest names a template class that does not exist. */",
			"public class BrokenManifestGeneratorAdapterFactory extends GenModelGeneratorAdapterFactory {",
			"  @Override public Adapter createGenModelAdapter() {",
			"    if (genModelGeneratorAdapter == null) {",
			"      genModelGeneratorAdapter = new GenModelGeneratorAdapter(this) {",
			"        @Override protected JETEmitterDescriptor[] getJETEmitterDescriptors() {",
			"          JETEmitterDescriptor[] descriptors = super.getJETEmitterDescriptors().clone();",
			"          descriptors[MODEL_MANIFEST_MF_ID] =",
			"              new JETEmitterDescriptor(\"model/manifest.mfjet\", \"com.example.codegen.broken.NoSuchTemplate\");",
			"          return descriptors;",
			"        }",
			"      };",
			"    }",
			"    return genModelGeneratorAdapter;",
			"  }",
			"}",
			"");

	public void testADynamicTemplatesGenmodelIsRefusedBeforeAnythingIsWritten() throws Exception {
		Path out = work.resolve("gen");
		generate(genmodel("plain", false), out, false, null);
		Path library = find(out, "Library.java");
		byte[] before = Files.readAllBytes(library);
		assertTrue("the first, plain generation wrote a real Library.java", before.length > 1000);

		try {
			generate(genmodel("dynamic", true), out, false, null);
			fail("a genmodel with dynamicTemplates must be refused outside Eclipse, not generated as empty strings");
		} catch (GenerationException expected) {
			String message = expected.getMessage();
			assertTrue(message, message.contains("dynamicTemplates"));
			assertTrue(message, message.contains("ignoreDynamicTemplates"));
			assertTrue(message, message.contains("Nothing has been written"));
		}
		assertTrue("the refused run left the existing output exactly as it was",
				java.util.Arrays.equals(before, Files.readAllBytes(library)));
	}

	public void testIgnoringTheAttributeGeneratesFromThePrecompiledTemplatesWithAWarning() throws Exception {
		Path out = work.resolve("gen");
		List<String> warnings = new ArrayList<String>();
		generate(genmodel("dynamic", true), out, true, warnings::add);
		assertTrue("the precompiled templates generated a real Library.java",
				Files.size(find(out, "Library.java")) > 1000);
		assertEquals(warnings.toString(), 1, warnings.size());
		assertTrue(warnings.get(0), warnings.get(0).contains("dynamicTemplates"));
		assertTrue("the genmodel file itself is not changed",
				new String(Files.readAllBytes(work.resolve("model/dynamic.genmodel")), StandardCharsets.UTF_8)
						.contains("dynamicTemplates=\"true\""));
	}

	public void testARunThatWritesAnEmptyFileFails() throws Exception {
		if (!InProcessBuild.compilerAvailable()) {
			System.out.println("SKIP " + getName() + ": no system Java compiler (JRE runtime)");
			return;
		}
		Path sources = work.resolve("factory-src/com/example/codegen/broken");
		Files.createDirectories(sources);
		Files.write(sources.resolve("BrokenManifestGeneratorAdapterFactory.java"),
				BROKEN_FACTORY_SOURCE.getBytes(StandardCharsets.UTF_8));
		Path classes = work.resolve("factory-classes");
		InProcessBuild.Result build = InProcessBuild.compile(work.resolve("factory-src"), classes);
		assertTrue("the test's factory must compile; diagnostics:\n" + build.diagnostics, build.success);

		Map<String, String> outputs = new TreeMap<String, String>();
		Path out = work.resolve("gen");
		outputs.put(GenerationEngine.MODEL, out.toString());
		try {
			GenerationEngine.run(genmodel("plain", false).toString(), outputs, true, null,
					Collections.singletonList(BROKEN_FACTORY), Collections.singletonList(classes.toString()), false,
					null);
			fail("a run whose manifest template had no class wrote an empty MANIFEST.MF and must fail");
		} catch (GenerationException expected) {
			String message = expected.getMessage();
			assertTrue(message, message.contains("empty"));
			assertTrue(message, message.replace('\\', '/').contains("META-INF/MANIFEST.MF"));
		}
	}

	// -------------------------------------------------------------------------------------------------------------

	private void generate(Path genmodel, Path out, boolean ignoreDynamicTemplates,
			java.util.function.Consumer<String> warnings) throws Exception {
		Map<String, String> outputs = new TreeMap<String, String>();
		outputs.put(GenerationEngine.MODEL, out.toString());
		GenerationEngine.run(genmodel.toString(), outputs, true, null, null, null, ignoreDynamicTemplates, warnings);
	}

	/** The corpus Library 1.0.0 genmodel and its ecore, with {@code dynamicTemplates} set or not. */
	private Path genmodel(String name, boolean dynamicTemplates) throws Exception {
		Path modelDir = work.resolve("model");
		Files.createDirectories(modelDir);
		Path ecore = modelDir.resolve("library.ecore");
		if (!Files.exists(ecore)) {
			try (InputStream in = open("model/www.humanfactor.com/Library/1.0.0/library.ecore")) {
				Files.copy(in, ecore);
			}
		}
		String genmodel;
		try (InputStream in = open("model/www.humanfactor.com/Library/1.0.0/library.genmodel")) {
			genmodel = new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		if (dynamicTemplates) {
			String marked = genmodel.replaceFirst("<genmodel:GenModel ", "<genmodel:GenModel dynamicTemplates=\"true\" ");
			assertFalse("the fixture took the dynamicTemplates attribute", marked.equals(genmodel));
			genmodel = marked;
		}
		Path file = modelDir.resolve(name + ".genmodel");
		Files.write(file, genmodel.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private InputStream open(String resource) {
		InputStream in = getClass().getClassLoader().getResourceAsStream(resource);
		assertNotNull("corpus fixture resource on the classpath: " + resource, in);
		return in;
	}

	private static Path find(Path root, String simpleName) throws Exception {
		for (Path java : InProcessBuild.javaFilesUnder(root)) {
			if (java.getFileName().toString().equals(simpleName)) {
				return java;
			}
		}
		fail("no " + simpleName + " under " + root);
		return null;
	}
}
