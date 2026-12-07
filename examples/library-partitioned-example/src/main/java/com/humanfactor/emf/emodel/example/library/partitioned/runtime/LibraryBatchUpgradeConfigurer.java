package com.humanfactor.emf.emodel.example.library.partitioned.runtime;

import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.upgrade.BatchUpgradeConfigurer;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;

/**
 * The example's evolution as the command lines take it: {@code PartitionedUpgradeCli} and the
 * {@code partitioned-upgrade} goal run the evolution of the upgrader in the converter this builds.
 */
public class LibraryBatchUpgradeConfigurer implements BatchUpgradeConfigurer {

	@Override
	public UpgradingURIConverter createConverter(ValidationPolicy policy) {
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(PartitionedLibrary.get().getEvolution());
		upgrader.setValidationPolicy(policy);
		return new UpgradingURIConverter(upgrader);
	}

	@Override
	public String getTargetContentType() {
		return PartitionedLibrary.V2_0_0;
	}

	@Override
	public String getFileExtension() {
		return "xmi";
	}
}
