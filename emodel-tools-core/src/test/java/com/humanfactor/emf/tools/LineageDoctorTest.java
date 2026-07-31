package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.humanfactor.emf.tools.model.Lineage.Kind;
import com.humanfactor.emf.tools.model.Lineage.Status;
import com.humanfactor.emf.tools.model.Lineage.Topology;
import com.humanfactor.emf.tools.model.LineageDoctor.Finding;
import com.humanfactor.emf.tools.model.Lineage;
import com.humanfactor.emf.tools.model.LineageDoctor;

/**
 * The doctor checks a {@link Lineage}'s internal invariants over the model alone. A well-formed lineage is
 * healthy; the model-level defects — a missing tip, a duplicate version, a backwards or dangling migrator, and
 * an orphaned version with no path to the tip — are each caught with a stable code.
 */
class LineageDoctorTest {

	private static final String P = "http:///org/eclipse/emf/examples/library";

	private static Lineage.Builder base() throws Exception {
		return Lineage.builder()
				.base(P).segment("extlibrary.ecore").modelName("EXTLibrary")
				.basePackage("org.eclipse.emf.examples")
				.migrationBasePackage("org.eclipse.emf.examples.library.migration")
				.rootPackageName("extlibrary").genPackagePrefix("Extlibrary").fileBaseName("extlibrary")
				.topology(Topology.SPLIT);
	}

	private static List<String> codes(LineageDoctor.Report r) {
		return r.findings().stream().map(Finding::code).collect(Collectors.toList());
	}

	@Test
	void aWellFormedLineageIsHealthy() throws Exception {
		Lineage l = base()
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("3.0.0", Kind.GENERATED, Status.LIVING)
				.step("1.0.0", "2.0.0").step("2.0.0", "3.0.0").build();

		LineageDoctor.Report r = LineageDoctor.diagnose(l);
		assertTrue(r.isEmpty() && r.isHealthy(), "a consistent lineage passes every check:\n" + r.render());
		assertTrue(r.render().startsWith("healthy"));
	}

	@Test
	void flagsALineageWithNoLivingTip() throws Exception {
		Lineage l = base()
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.DYNAMIC, Status.FROZEN)
				.step("1.0.0", "2.0.0").build();

		LineageDoctor.Report r = LineageDoctor.diagnose(l);
		assertFalse(r.isHealthy());
		assertTrue(codes(r).contains("no-living"), r.render());
	}

	@Test
	void flagsADuplicateVersion() throws Exception {
		Lineage l = base()
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.GENERATED, Status.LIVING)
				.step("1.0.0", "2.0.0").build();

		assertTrue(codes(LineageDoctor.diagnose(l)).contains("duplicate-version"));
	}

	@Test
	void flagsABackwardsMigrator() throws Exception {
		Lineage l = base()
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.GENERATED, Status.LIVING)
				.step("2.0.0", "1.0.0") // backwards
				.build();

		List<String> codes = codes(LineageDoctor.diagnose(l));
		assertTrue(codes.contains("non-advancing-step"), codes.toString());
	}

	@Test
	void flagsAMigratorReferencingAnUndeclaredVersion() throws Exception {
		Lineage l = base()
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.GENERATED, Status.LIVING)
				.step("1.0.0", "2.0.0").step("2.0.0", "9.9.9") // 9.9.9 is not a declared version
				.build();

		assertTrue(codes(LineageDoctor.diagnose(l)).contains("dangling-step-target"));
	}

	@Test
	void flagsAnOrphanedVersionWithNoMigratorToTheTip() throws Exception {
		// 1.5.0 is frozen but no migrator carries it forward — it cannot reach the tip.
		Lineage l = base()
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("1.5.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.GENERATED, Status.LIVING)
				.step("1.0.0", "2.0.0")
				.build();

		LineageDoctor.Report r = LineageDoctor.diagnose(l);
		assertTrue(codes(r).contains("orphan-version"), r.render());
		assertTrue(r.render().contains("1.5.0"), "the orphaned version is named:\n" + r.render());
	}

	@Test
	void flagsADisconnectedVersionWhoseChainMissesTheTip() throws Exception {
		// 1.0.0 -> 1.5.0 exists, but 1.5.0 has no step onward, so 1.0.0's chain dead-ends before the 3.0.0 tip.
		Lineage l = base()
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("1.5.0", Kind.DYNAMIC, Status.FROZEN)
				.version("3.0.0", Kind.GENERATED, Status.LIVING)
				.step("1.0.0", "1.5.0")
				.build();

		LineageDoctor.Report r = LineageDoctor.diagnose(l);
		List<String> codes = codes(r);
		assertTrue(codes.contains("disconnected-version"), r.render()); // 1.0.0 chains to 1.5.0 then dead-ends
		assertTrue(codes.contains("orphan-version"), r.render());       // 1.5.0 has no outgoing step
	}
}
