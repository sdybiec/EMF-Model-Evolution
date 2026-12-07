package com.humanfactor.emf.tools.maven;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.io.File;
import java.lang.reflect.Field;

import org.junit.jupiter.api.Test;

/** The {@code partitioned-upgrade} goal's parameters become PartitionedUpgradeCli's command line. */
class PartitionedUpgradeMojoTest {

	@Test
	void onlyTheRequiredParametersAndTheDefaults() throws Exception {
		PartitionedUpgradeMojo mojo = new PartitionedUpgradeMojo();
		set(mojo, "configurer", "com.acme.Configurer");
		set(mojo, "model", new File("model"));
		set(mojo, "verify", true);
		assertArrayEquals(new String[] { "--configurer", "com.acme.Configurer", "--model",
				new File("model").getAbsolutePath() }, mojo.arguments());
	}

	@Test
	void everyParameter() throws Exception {
		PartitionedUpgradeMojo mojo = new PartitionedUpgradeMojo();
		set(mojo, "configurer", "com.acme.Configurer");
		set(mojo, "model", new File("model"));
		set(mojo, "work", new File("work"));
		set(mojo, "target", "http://acme/2.0.0");
		set(mojo, "resume", true);
		set(mojo, "dryRun", true);
		set(mojo, "verify", false);
		set(mojo, "lruReader", true);
		set(mojo, "neighbourBudget", 8);
		set(mojo, "maxBytes", "50m");
		set(mojo, "onOversize", "warn");
		set(mojo, "partition", new File("library.xmi"));
		set(mojo, "fragmentOn", "Library.writers");
		set(mojo, "partitionOnly", true);
		assertArrayEquals(new String[] { "--configurer", "com.acme.Configurer", "--model",
				new File("model").getAbsolutePath(), "--work", new File("work").getAbsolutePath(), "--target",
				"http://acme/2.0.0", "--resume", "--dry-run", "--no-verify", "--lru-reader", "--neighbour-budget", "8",
				"--max-bytes", "50m", "--on-oversize", "warn", "--partition", new File("library.xmi").getAbsolutePath(),
				"--fragment-on", "Library.writers", "--partition-only" }, mojo.arguments());
	}

	private static void set(Object target, String name, Object value) throws ReflectiveOperationException {
		Field field = target.getClass().getDeclaredField(name);
		field.setAccessible(true);
		field.set(target, value);
	}
}
