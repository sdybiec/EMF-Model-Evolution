package com.humanfactor.emf.emodel.example.library.generated.runtime;

import com.humanfactor.emf.upgrade.BatchUpgradeConfigurer;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;

/**
 * Adapts the generated Library example to {@code BatchUpgradeCli}: it hands the CLI a fully-wired
 * {@link UpgradingURIConverter} (built by {@link LibraryUpgrade}), the tip content type every file is
 * upgraded to, and the instance file extension. Run a directory of instances through it with:
 *
 * <pre>
 *   java com.humanfactor.emf.upgrade.BatchUpgradeCli \
 *       --configurer com.humanfactor.emf.emodel.example.library.generated.runtime.LibraryBatchUpgradeConfigurer \
 *       --input ./instances-old --output ./instances-new
 * </pre>
 */
public class LibraryBatchUpgradeConfigurer implements BatchUpgradeConfigurer {

	private final LibraryUpgrade upgrade = new LibraryUpgrade();

	@Override
	public UpgradingURIConverter createConverter(ValidationPolicy policy) {
		return upgrade.createConverter(policy);
	}

	@Override
	public String getTargetContentType() {
		return upgrade.getTerminalContentType();
	}

	@Override
	public String getFileExtension() {
		return LibraryUpgrade.FILE_EXTENSION;
	}
}
