package com.humanfactor.emf.emodel.manager.test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import com.humanfactor.emf.tools.engine.MigrationCoverageEngine;
import com.humanfactor.emf.tools.engine.MigrationCoverageEngine.CoverageReport;
import com.humanfactor.emf.tools.detect.SchemaDelta;
import com.humanfactor.emf.tools.engine.SchemaDiffEngine;

import junit.framework.TestCase;

/**
 * In-reactor coverage guard: the hand-written copier for the {@code 2.3.0 -> 2.4.0} step must
 * address every schema change of that step. Diffs the two versions' Ecores and cross-references
 * the delta against the copier's source ({@code emodel:check-coverage} run as a build guard).
 *
 * <p>If someone edits the {@code 2.4.0} Ecore to add a change (a retype, a new required feature)
 * without updating {@code LibraryUpgradeNameMatchingCopierV2_3_0}, this fails — the same slip
 * the {@code check-coverage} goal is built to catch, wired into {@code mvn test}.
 */
public class MigrationCoverageGuardTest extends TestCase {

	public void testV2_3_0CopierCoversItsStepChanges() throws Exception {
		Path sourceEcore = locate("test.model.library/src/main/resources/model/library.ecore");
		Path targetEcore = locate(
				"test.model/src/main/resources/model/www.humanfactor.com/Library/2.4.0/library.ecore");
		Path copier = locate("test/src/test/java/com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV2_3_0.java");

		SchemaDelta delta = SchemaDiffEngine.diff(sourceEcore, targetEcore, true);
		String copierSource = new String(Files.readAllBytes(copier), StandardCharsets.UTF_8);
		CoverageReport report = MigrationCoverageEngine.check(delta, copierSource);

		assertTrue("The coverage check evaluated no changes — the 2.3.0->2.4.0 delta looks empty, "
				+ "which means the corpus or the diff is broken.", report.getAddressed().size() > 0);
		assertFalse("LibraryUpgradeNameMatchingCopierV2_3_0 leaves schema changes of its step unaddressed:\n"
				+ report.render(), report.hasGaps());
	}

	/** Resolves a repo-root-relative path whether the test runs from the repo root or the module dir. */
	private static Path locate(String repoRelative) {
		Path direct = Paths.get(repoRelative);
		if (Files.exists(direct)) {
			return direct;
		}
		Path fromModule = Paths.get("..").resolve(repoRelative);
		if (Files.exists(fromModule)) {
			return fromModule;
		}
		fail("Could not locate " + repoRelative + " (cwd=" + Paths.get("").toAbsolutePath() + ")");
		return null; // unreachable
	}
}
