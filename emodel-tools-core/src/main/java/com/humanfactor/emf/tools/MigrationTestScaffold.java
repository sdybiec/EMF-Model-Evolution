package com.humanfactor.emf.tools;

/**
 * Renders a JUnit round-trip test skeleton for one migration step: it names the sample source
 * fixture, leaves TODOs for driving the upgrade and asserting the result, and {@code fail()}s until
 * implemented — so a freshly scaffolded step shows up red until its migration is verified (the same
 * "stub you complete" model as {@link MigratorScaffold}). Pairs with {@link SampleInstanceEngine},
 * which produces the fixture the test loads.
 */
public final class MigrationTestScaffold {

	private MigrationTestScaffold() {
	}

	/**
	 * @param modelName            the model (for class/method names).
	 * @param sourceVersion        the step's source version.
	 * @param targetVersion        the step's target version.
	 * @param testPackage          the Java package the test class lives in.
	 * @param fixtureResourcePath  the classpath resource path of the sample source instance.
	 * @return the test class source.
	 */
	public static String render(String modelName, Version sourceVersion, Version targetVersion, String testPackage,
			String fixtureResourcePath) {
		String srcSuffix = sourceVersion.classSuffix();
		String tgtSuffix = targetVersion.classSuffix();
		String className = modelName + "Migration" + srcSuffix + "To" + tgtSuffix + "Test";

		StringBuilder sb = new StringBuilder();
		sb.append("package ").append(testPackage).append(";\n\n");
		sb.append("import org.junit.jupiter.api.Test;\n");
		sb.append("import static org.junit.jupiter.api.Assertions.fail;\n\n");
		sb.append("/**\n");
		sb.append(" * Round-trip test for the ").append(modelName).append(" v").append(sourceVersion)
				.append(" -> v").append(targetVersion).append(" migration.\n");
		sb.append(" *\n");
		sb.append(" * <p>It loads the sample v").append(sourceVersion)
				.append(" instance fixture, upgrades it, and asserts the migrated result. Wire the upgrade\n");
		sb.append(" * one of two ways (see docs/EModel-Tutorial.md and the EModel corpus's\n");
		sb.append(" * ModelVersionUpgradeTest):\n");
		sb.append(" * <ul>\n");
		sb.append(" *   <li>through the app's {@code BatchUpgradeConfigurer} / {@code BatchUpgrader}, or\n");
		sb.append(" *   <li>by building the {@code EModelEvolution} from ").append(modelName)
				.append("EvolutionBuilder and running\n");
		sb.append(" *       the {@code UpgradingURIConverter} + {@code EModelEvolutionModelUpgrader} pipeline.\n");
		sb.append(" * </ul>\n");
		sb.append(" */\n");
		sb.append("class ").append(className).append(" {\n\n");
		sb.append("\t/** Sample v").append(sourceVersion).append(" instance on the test classpath. */\n");
		sb.append("\tprivate static final String FIXTURE = \"").append(fixtureResourcePath).append("\";\n\n");
		sb.append("\t@Test\n");
		sb.append("\tvoid upgrades").append(srcSuffix).append("To").append(tgtSuffix).append("() throws Exception {\n");
		sb.append("\t\t// TODO 1. load FIXTURE (a v").append(sourceVersion).append(" instance) into a ResourceSet\n");
		sb.append("\t\t// TODO 2. upgrade it to v").append(targetVersion)
				.append(" through your evolution's upgrade pipeline\n");
		sb.append("\t\t// TODO 3. assert the migrated model — e.g. a renamed/added feature has its expected value\n");
		sb.append("\t\tfail(\"implement the v").append(sourceVersion).append(" -> v").append(targetVersion)
				.append(" migration assertions\");\n");
		sb.append("\t}\n");
		sb.append("}\n");
		return sb.toString();
	}
}
