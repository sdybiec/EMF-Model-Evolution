package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Random;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;

import com.humanfactor.emf.emodel.manager.test.GeneratedLibraryFactory;
import com.humanfactor.emf.upgrade.BatchUpgradeReport;
import com.humanfactor.emf.upgrade.BatchUpgrader;
import com.humanfactor.emf.upgrade.MetricsExporter;
import com.humanfactor.emf.upgrade.MigrationMetrics;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;

import junit.framework.TestCase;

/**
 * Proves PR-8's observability outputs: every batch run gets a correlation id, writes a machine-readable
 * JSON audit record ({@code run-audit.json}) describing what it did, and the per-instance
 * {@link MigrationMetrics} can be exported as JSON/CSV for a metrics pipeline.
 */
public class MetricsExportTest extends TestCase {

	private LibraryBatchUpgradeConfigurer configurer;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		configurer = new LibraryBatchUpgradeConfigurer();
	}

	public void testBatchRunStampsARunIdAndWritesAJsonAudit() throws Exception {
		File in = Files.createTempDirectory("mx-in-").toFile();
		File out = Files.createTempDirectory("mx-out-").toFile();

		ResourceSet rs = configurer.getResourceSet();
		EObject library = GeneratedLibraryFactory.generate(new Random(31));
		File file = new File(in, "lib.library");
		Resource resource = rs.createResource(URI.createFileURI(file.getAbsolutePath()),
				GeneratedLibraryFactory.currentNsUri());
		resource.getContents().add(library);
		resource.save(null);

		UpgradingURIConverter converter = configurer.createConverter(ValidationPolicy.WARN);
		BatchUpgradeReport report = new BatchUpgrader(converter, configurer.getTargetContentType())
				.upgrade(in, out, "library");

		// The run has a correlation id, and it is echoed everywhere.
		assertNotNull("the run was stamped with an id", report.getRunId());
		assertTrue("the run id has the run-<instant>-<hex> shape", report.getRunId().startsWith("run-"));
		assertTrue("the run started", report.getStartEpochMillis() > 0);
		assertTrue("the run finished after it started", report.getEndEpochMillis() >= report.getStartEpochMillis());

		// A machine-readable audit record was written and carries the run id, counts, and per-file outcome.
		File audit = new File(out, "run-audit.json");
		assertTrue("the run wrote a JSON audit record", audit.isFile());
		String json = new String(Files.readAllBytes(audit.toPath()), StandardCharsets.UTF_8);
		assertTrue("audit records the run id", json.contains("\"runId\":\"" + report.getRunId() + "\""));
		assertTrue("audit records the total", json.contains("\"total\":1"));
		assertTrue("audit records the success count", json.contains("\"succeeded\":1"));
		assertTrue("audit lists the file with its outcome", json.contains("\"file\":\"lib.library\""));
		assertTrue("audit marks the file UPGRADED", json.contains("\"status\":\"UPGRADED\""));

		// The report's own JSON matches what was written.
		assertEquals("report.toJson() is the audit content", report.toJson(), json);
	}

	public void testMigrationMetricsExportAsJsonAndCsv() {
		MigrationMetrics metrics = new MigrationMetrics("0.5.0", "2.4.0", 1200);
		metrics.addStep("0.5.0", "0.6.0", 5_000_000L); // 5.0 ms
		metrics.addStep("0.6.0", "1.0.0", 12_300_000L); // 12.3 ms

		String json = MetricsExporter.toJson(metrics);
		assertTrue(json.contains("\"sourceVersion\":\"0.5.0\""));
		assertTrue(json.contains("\"targetVersion\":\"2.4.0\""));
		assertTrue(json.contains("\"sourceObjectCount\":1200"));
		assertTrue(json.contains("\"stepCount\":2"));
		assertTrue("the slower step's timing is present", json.contains("12.3"));
		assertTrue("steps are an array", json.contains("\"steps\":["));

		String csv = MetricsExporter.toCsv(metrics);
		String[] lines = csv.split("\n");
		assertEquals("header + one row per step", 3, lines.length);
		assertEquals("fromVersion,toVersion,elapsedMillis", lines[0]);
		assertEquals("0.5.0,0.6.0,5.0", lines[1]);
		assertEquals("0.6.0,1.0.0,12.3", lines[2]);
	}

	public void testJsonEscapesQuotesAndBackslashesInValues() {
		MigrationMetrics metrics = new MigrationMetrics("a\"b", "c\\d", 0);
		String json = MetricsExporter.toJson(metrics);
		assertTrue("a double quote in a value is escaped", json.contains("\"sourceVersion\":\"a\\\"b\""));
		assertTrue("a backslash in a value is escaped", json.contains("\"targetVersion\":\"c\\\\d\""));
	}
}
