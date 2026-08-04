package com.humanfactor.emf.tools.scaffold;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Generates a runnable, isolated unit test for a scaffolded migrator step — so every migrator
 * {@code new-migrator} produces ships a test, rather than only the (initially TODO) copier.
 *
 * <p>The generated test is deliberately <b>dependency-light</b>: it exercises the one thing that is
 * true the moment the migrator is written and is a common wiring bug to get wrong — that the migrator
 * declares the <em>exact</em> source and target nsURIs of the version step (a transposed or wrong-version
 * pair silently skips the step at runtime). It needs no corpus, no {@code ResourceSet}, and no generated
 * model, so it is green on generation and stays a fast guard as the copier is filled in. A commented
 * TODO block shows how to extend it into a full data round-trip against the project's corpus.
 *
 * <p>JUnit 4 ({@code org.junit.Test}) is used — the broadest common denominator on a modern test
 * classpath. UI-agnostic, like {@link MigratorScaffold}.
 */
public final class MigratorTestScaffold {

	private MigratorTestScaffold() {
	}

	/**
	 * Writes {@code <MigratorClass>Test.java} under {@code testSourceRoot}, in the migrator's package.
	 *
	 * @return the file written (a singleton), or empty if it already exists and {@code overwrite} is false.
	 */
	public static List<Path> generate(MigratorSpec spec, Path testSourceRoot, boolean overwrite)
			throws ScaffoldException, IOException {
		Version source = Version.parse(spec.getSourceVersion());
		Version target = Version.parse(spec.getTargetVersion());
		if (target.compareTo(source) <= 0) {
			throw new ScaffoldException("targetVersion (" + target + ") must be greater than sourceVersion ("
					+ source + ")");
		}

		String migratorClass = spec.getMigratorClassPrefix() + source.classSuffix();
		String testClass = migratorClass + "Test";
		String content = render(spec, source, target, migratorClass, testClass);

		Path dir = testSourceRoot.resolve(spec.getMigratorPackage().replace('.', '/'));
		Path file = dir.resolve(testClass + ".java");
		List<Path> written = new ArrayList<Path>();
		if (Files.exists(file) && !overwrite) {
			return written; // create-if-absent: never clobber a hand-extended test
		}
		Files.createDirectories(dir);
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		written.add(file.toAbsolutePath());
		return written;
	}

	private static String render(MigratorSpec spec, Version source, Version target, String migratorClass,
			String testClass) {
		String sourceNsUri = spec.nsUriFor(source.toString());
		String targetNsUri = spec.nsUriFor(target.toString());
		String delta = "v" + source + " -> v" + target;

		StringBuilder sb = new StringBuilder();
		sb.append("package ").append(spec.getMigratorPackage()).append(";\n\n");
		sb.append("import static org.junit.Assert.assertEquals;\n");
		sb.append("import static org.junit.Assert.assertNotNull;\n\n");
		sb.append("import org.junit.Test;\n\n");
		sb.append("/**\n");
		sb.append(" * Isolated test for the ").append(spec.getModelName()).append(' ').append(delta)
				.append(" migrator: it declares the exact source/target nsURIs the step upgrades between.\n");
		sb.append(" * A transposed or wrong-version pair silently skips the step at runtime, so this guards a\n");
		sb.append(" * common wiring bug. Extend it into a data round-trip where the TODO indicates.\n");
		sb.append(" */\n");
		sb.append("public class ").append(testClass).append(" {\n\n");

		sb.append("\t@Test\n");
		sb.append("\tpublic void declaresTheExpectedVersionStep() {\n");
		sb.append("\t\t").append(migratorClass).append(" migrator = new ").append(migratorClass).append("();\n");
		sb.append("\t\tassertNotNull(\"the migrator instantiates via its no-arg constructor\", migrator);\n");
		sb.append("\t\tassertEquals(\"upgrades FROM the source version's nsURI\",\n");
		sb.append("\t\t\t\t\"").append(sourceNsUri).append("\", migrator.getSourceEModelPackageURI());\n");
		sb.append("\t\tassertEquals(\"upgrades TO the target version's nsURI\",\n");
		sb.append("\t\t\t\t\"").append(targetNsUri).append("\", migrator.getTargetEModelPackageURI());\n");
		sb.append("\t}\n\n");

		sb.append("\t// TODO data round-trip (needs your corpus): load a v").append(source)
				.append(" instance, run this step's\n");
		sb.append("\t// copier, and assert the v").append(target).append(" result preserves what it should. Sketch:\n");
		sb.append("\t//   EModel targetEModel = /* the ").append(target).append(" EModel from your evolution */;\n");
		sb.append("\t//   ").append(spec.getCopierClassPrefix()).append(source.classSuffix())
				.append(" copier = new ").append(spec.getCopierClassPrefix()).append(source.classSuffix())
				.append("(targetEModel);\n");
		sb.append("\t//   EObject upgraded = copier.copy(sourceInstance);\n");
		sb.append("\t//   // assert the upgraded object's changed features (see MigrationCoverageEngine for what\n");
		sb.append("\t//   // this step must touch), e.g. with InstanceComparison for data-equivalence.\n");
		sb.append("}\n");
		return sb.toString();
	}
}
