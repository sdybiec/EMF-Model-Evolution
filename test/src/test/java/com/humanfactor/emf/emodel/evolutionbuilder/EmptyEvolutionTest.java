package com.humanfactor.emf.emodel.evolutionbuilder;

import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.evolutionbuilder.projectmap.EModelUpgrades;

import junit.framework.TestCase;

/**
 * An evolution with no versions, what a scan that found none of the model's packages builds, fails with a message
 * that says what to check, not a NullPointerException. The Batch Upgrade and Write Evolution launches reach it
 * through the generated facade's {@code targetContentType()}.
 */
public class EmptyEvolutionTest extends TestCase {

	public void testTargetContentTypeOfAnEmptyEvolutionSaysWhatToCheck() {
		EModelEvolution empty = EModelFactory.eINSTANCE.createEModelEvolution();
		try {
			EModelUpgrades.targetContentType(empty);
			fail("an evolution with no versions has no target");
		} catch (IllegalStateException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("has no versions"));
			assertTrue(expected.getMessage(), expected.getMessage().contains("plugin.xml"));
		}
	}
}
