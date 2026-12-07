package com.humanfactor.emf.emodel.outofcore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The emodel bundle imports {@code org.eclipse.emf.codegen.ecore.genmodel} optionally. That is safe only if nothing
 * but reading a genmodel needs it: this runs an evolution build, a stream upgrade and an out-of-core migration in a
 * JVM without any {@code codegen} jar ({@link WithoutCodegenProbe}).
 */
public class WithoutCodegenTest {

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	@Test
	public void theRuntimeNeedsNoGenModelClasses() throws Exception {
		List<String> classpath = new ArrayList<String>();
		int removed = 0;
		for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
			if (new File(entry).getName().contains("codegen")) {
				removed++;
			} else {
				classpath.add(entry);
			}
		}
		assertTrue("the test classpath has codegen jars to remove", removed > 0);
		Process process = new ProcessBuilder(Paths.get(System.getProperty("java.home"), "bin", "java").toString(),
				"-cp", String.join(File.pathSeparator, classpath), WithoutCodegenProbe.class.getName(),
				temp.getRoot().toPath().resolve("model").toString(), temp.getRoot().toPath().resolve("work").toString())
				.redirectErrorStream(true).start();
		String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		assertTrue("timed out", process.waitFor(5, TimeUnit.MINUTES));
		assertEquals(output, 0, process.exitValue());
		assertTrue(output, output.trim().endsWith("OK"));
	}
}
