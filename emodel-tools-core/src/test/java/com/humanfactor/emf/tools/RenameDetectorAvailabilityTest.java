package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import com.humanfactor.emf.tools.detect.RenameDetector;

class RenameDetectorAvailabilityTest {

	@Test
	void heuristicIsAlwaysAvailableCompareOnlyWithTheModule() {
		List<String> names = RenameDetector.availableNames();
		// The built-in heuristic ships in tools-core, so it is always discoverable.
		assertTrue(names.stream().anyMatch(n -> n.equalsIgnoreCase("heuristic")), "heuristic present");
		// The compare detector lives in emodel-tools-compare, which is NOT on the default classpath,
		// so it is absent here — exactly what the wizard uses to disable the compare option.
		assertFalse(names.stream().anyMatch(n -> n.equalsIgnoreCase("compare")),
				"compare absent without the emodel-tools-compare module");
	}
}
