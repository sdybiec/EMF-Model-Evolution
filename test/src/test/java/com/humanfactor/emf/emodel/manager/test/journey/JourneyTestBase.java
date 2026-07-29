package com.humanfactor.emf.emodel.manager.test.journey;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import junit.framework.TestCase;

/**
 * Shared scaffolding for the journey integration tests: a per-test temporary {@link #work} directory (named
 * after the concrete test) that is recursively deleted in {@code tearDown}. Folds the identical {@code work} /
 * {@code setUp} / {@code tearDown} / {@code deleteRecursively} boilerplate that every journey test carried into
 * one base.
 */
public abstract class JourneyTestBase extends TestCase {

	/** The per-test temporary working directory, created before each test and deleted after. */
	protected Path work;

	@Override
	protected void setUp() throws Exception {
		work = Files.createTempDirectory("journey-" + getClass().getSimpleName() + "-");
	}

	@Override
	protected void tearDown() throws Exception {
		deleteRecursively(work);
	}

	/** Best-effort recursive delete of a temp tree (deepest-first); no-op if {@code dir} is null or absent. */
	protected static void deleteRecursively(Path dir) throws Exception {
		if (dir == null || !Files.exists(dir)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(dir)) {
			walk.sorted(Comparator.reverseOrder()).forEach(p -> {
				try {
					Files.delete(p);
				} catch (Exception ignore) {
					// best-effort temp cleanup
				}
			});
		}
	}
}
