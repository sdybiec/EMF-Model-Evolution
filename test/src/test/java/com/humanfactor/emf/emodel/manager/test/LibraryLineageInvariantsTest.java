package com.humanfactor.emf.emodel.manager.test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.manager.test.util.TestModelUtil;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.upgrade.VersionIdentifier;

import junit.framework.TestCase;

/**
 * Structural invariants over the assembled Library lineage — a cheap safety net for the
 * mistakes a manual "freeze-and-bump" version-add can introduce (see
 * docs/Library-Evolution-Test-Cases.md and docs/EModel-Developer-On-Ramp.md).
 *
 * <p>Version identity in this framework is carried entirely by the root nsURI (the content
 * handler detects an instance's version by matching it). So the classic slip — freezing a
 * new schema snapshot but forgetting to bump the version, leaving two schemas under one
 * nsURI — is invisible until an instance is mis-detected or a package registry collides at
 * runtime. These tests turn that into a red build:
 * <ul>
 * <li>every lineage version resolves to a distinct nsURI (and the nsURI actually carries
 * the version it claims);</li>
 * <li>every migrator step joins two distinct, present versions and strictly increases;</li>
 * <li>the chain has exactly one terminal and every version reaches it (linear, acyclic).</li>
 * </ul>
 *
 * <p>These hold regardless of whether a project adds versions "snapshot-ahead" (as this
 * corpus does) or "freeze-and-bump"; they only assert the lineage is internally consistent.
 */
public class LibraryLineageInvariantsTest extends TestCase {

	private EModelEvolution evolution;

	@Override
	protected void setUp() throws Exception {
		evolution = TestModelUtil.getLibraryEModelEvolution();
	}

	/** No two lineage versions may share an nsURI, and each nsURI must carry its version. */
	public void testEachVersionHasAUniqueVersionCarryingNsUri() {
		Map<String, VersionIdentifier> versionByNsUri = new HashMap<String, VersionIdentifier>();
		Set<String> versions = new HashSet<String>();
		for (EModel model : evolution.getModels()) {
			VersionIdentifier version = model.getVersionId();
			String nsURI = nsUriOf(model);
			assertNotNull("EModel " + version + " has no nsURI (missing resourceDescriptor/contentType)", nsURI);

			VersionIdentifier clash = versionByNsUri.put(nsURI, version);
			assertNull("Two lineage versions share nsURI '" + nsURI + "': " + clash + " and " + version
					+ " — a forgotten version bump (freeze under the old nsURI) looks exactly like this.", clash);

			assertTrue("nsURI '" + nsURI + "' does not end in the version it declares (" + version + ")",
					nsURI.endsWith("/" + version));

			assertTrue("Two EModels declare the same version " + version, versions.add(version.toString()));
		}
		assertFalse("Lineage has no versions — the evolution built empty.", versionByNsUri.isEmpty());
	}

	/** Every migrator joins two distinct versions that both exist, and strictly increases. */
	public void testMigratorStepsJoinDistinctPresentVersionsAndIncrease() {
		Set<String> lineageNsUris = new HashSet<String>();
		for (EModel model : evolution.getModels()) {
			lineageNsUris.add(nsUriOf(model));
		}

		int steps = 0;
		for (EModel model : evolution.getModels()) {
			IMigrator migrator = outgoingMigrator(model);
			if (migrator == null || migrator.getNextEModel() == null) {
				continue;
			}
			steps++;
			EModel target = migrator.getNextEModel();
			String sourceNsUri = nsUriOf(model);
			String targetNsUri = nsUriOf(target);

			assertTrue("Migrator source nsURI is not a lineage version: " + sourceNsUri,
					lineageNsUris.contains(sourceNsUri));
			assertTrue("Migrator target nsURI is not a lineage version: " + targetNsUri
					+ " — the target version was never registered.", lineageNsUris.contains(targetNsUri));
			assertFalse("Migrator maps a version to itself (" + sourceNsUri + ") — a step must change the nsURI.",
					sourceNsUri.equals(targetNsUri));
			assertTrue("Migrator does not increase the version: " + model.getVersionId() + " -> "
					+ target.getVersionId(), target.getVersionId().compareTo(model.getVersionId()) > 0);
		}
		assertTrue("Expected a multi-step chain; found " + steps + " migrator step(s).", steps >= 8);
	}

	/** Exactly one terminal version, and every version reaches it by following migrators. */
	public void testChainHasASingleTerminalAndEveryVersionReachesIt() {
		List<EModel> terminals = new ArrayList<EModel>();
		for (EModel model : evolution.getModels()) {
			IMigrator migrator = outgoingMigrator(model);
			if (migrator == null || migrator.getNextEModel() == null) {
				terminals.add(model);
			}
		}
		assertEquals("Expected exactly one terminal version (no outgoing migrator); found " + versionsOf(terminals),
				1, terminals.size());
		String terminalNsUri = nsUriOf(terminals.get(0));

		for (EModel start : evolution.getModels()) {
			Set<String> visited = new HashSet<String>();
			EModel current = start;
			while (true) {
				String nsURI = nsUriOf(current);
				assertTrue("Cycle detected in the lineage at " + nsURI, visited.add(nsURI));
				if (nsURI.equals(terminalNsUri)) {
					break;
				}
				IMigrator migrator = outgoingMigrator(current);
				assertTrue("Version " + current.getVersionId() + " is neither the terminal nor has an outgoing "
						+ "migrator — the chain is broken there.", migrator != null && migrator.getNextEModel() != null);
				current = migrator.getNextEModel();
			}
		}
	}

	private static IMigrator outgoingMigrator(EModel model) {
		return IMigrator.Registry.INSTANCE.getMigrator(nsUriOf(model));
	}

	private static String nsUriOf(EModel model) {
		ResourceDescriptor resourceDescriptor = model.getResourceDescriptor();
		return resourceDescriptor == null ? null : resourceDescriptor.getContentType();
	}

	private static String versionsOf(List<EModel> models) {
		List<String> versions = new ArrayList<String>();
		for (EModel model : models) {
			versions.add(String.valueOf(model.getVersionId()));
		}
		return versions.toString();
	}
}
