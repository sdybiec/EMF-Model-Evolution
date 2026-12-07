package com.humanfactor.emf.emodel.outofcore;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;

/**
 * Run by {@link WithoutCodegenTest} in a JVM with no {@code org.eclipse.emf.codegen*} jar: builds the ExtLibrary
 * evolution, upgrades one partition with the stream upgrade, and migrates a model out-of-core, then prints
 * {@code OK}. Proves the runtime needs the genmodel classes only to read genmodels.
 */
public final class WithoutCodegenProbe {

	private WithoutCodegenProbe() {
	}

	public static void main(String[] args) throws Exception {
		try {
			Class.forName("org.eclipse.emf.codegen.ecore.genmodel.GenModel");
			throw new IllegalStateException("the genmodel classes are on the classpath");
		} catch (ClassNotFoundException expected) {
			// as it should be
		}
		Path base = Paths.get(args[0]);
		ExtLibraryEvolution extLibrary = ExtLibraryEvolution.get();
		ExtLibraryModels.generate(base, 5, 4);
		Path partition = PartitionedMigrationDriver.listPartitions(base).get(0);
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(extLibrary.getEvolution());
		try (InputStream in = Files.newInputStream(partition);
				InputStream upgraded = upgrader.upgradeModel(in, URI.createFileURI(partition.toString()),
						ExtLibraryEvolution.V1_0_0, ExtLibraryEvolution.V2_1_0, new BasicMonitor())) {
			if (!new String(upgraded.readAllBytes(), "UTF-8").contains(ExtLibraryEvolution.V2_1_0)) {
				throw new IllegalStateException("not upgraded");
			}
		}
		extLibrary.driver().migrate(base, ExtLibraryEvolution.V2_1_0, Paths.get(args[1]),
				PartitionedMigrationDriver.directorySwap(base), new PartitionedMigrationDriver.Options());
		System.out.println("OK");
	}
}
