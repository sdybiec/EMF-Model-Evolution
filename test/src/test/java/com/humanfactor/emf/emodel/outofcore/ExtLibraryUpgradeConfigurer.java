package com.humanfactor.emf.emodel.outofcore;

import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.upgrade.BatchUpgradeConfigurer;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;

/** The ExtLibrary evolution as an application would hand it to the batch and partitioned command lines. */
public class ExtLibraryUpgradeConfigurer implements BatchUpgradeConfigurer {

	@Override
	public UpgradingURIConverter createConverter(ValidationPolicy policy) {
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(ExtLibraryEvolution.get().getEvolution());
		upgrader.setValidationPolicy(policy);
		return new UpgradingURIConverter(upgrader);
	}

	@Override
	public String getTargetContentType() {
		return ExtLibraryEvolution.V2_1_0;
	}

	@Override
	public String getFileExtension() {
		return "xmi";
	}
}
