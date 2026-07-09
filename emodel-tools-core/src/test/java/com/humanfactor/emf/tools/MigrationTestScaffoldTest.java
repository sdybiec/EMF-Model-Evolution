package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MigrationTestScaffoldTest {

	@Test
	void rendersARedRoundTripSkeletonNamingTheFixtureAndStep() throws Exception {
		String src = MigrationTestScaffold.render("Widget", Version.parse("1.0.0"), Version.parse("2.0.0"),
				"com.acme.model.upgrade", "fixtures/widget-1.0.0.widget");

		assertTrue(src.contains("package com.acme.model.upgrade;"), "declared in the given package");
		assertTrue(src.contains("class WidgetMigrationV1_0_0ToV2_0_0Test"), "named for the step");
		assertTrue(src.contains("void upgradesV1_0_0ToV2_0_0()"), "test method named for the step");
		assertTrue(src.contains("\"fixtures/widget-1.0.0.widget\""), "wires the fixture path");
		assertTrue(src.contains("@Test"), "is a JUnit test");
		assertTrue(src.contains("fail("), "fails until implemented (red)");
		assertTrue(src.contains("TODO"), "leaves the upgrade + assertions as guided TODOs");
	}
}
