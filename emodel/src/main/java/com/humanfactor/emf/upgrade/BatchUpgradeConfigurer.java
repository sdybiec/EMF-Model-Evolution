package com.humanfactor.emf.upgrade;

/**
 * The single application-provided hook the batch-upgrade entry point needs.
 *
 * <p>{@link BatchUpgrader} runs a directory of instances through an {@link UpgradingURIConverter}
 * that is <em>already wired</em> to the application's evolution: its resource set knows the model's
 * generated/dynamic packages and resource factories, and its content handlers know how the version
 * is stamped in each instance file. None of that is generic — it is the app's own bootstrap. So
 * rather than trying to reconstruct it from Maven/CLI configuration, the entry point asks the app
 * to build it, through this interface.
 *
 * <p>An implementation is typically a small class in the application that owns the model. It does
 * the same bootstrap the app's interactive upgrade path does — assemble the {@link
 * com.humanfactor.emf.emodel.EModelEvolution EModelEvolution}, register the packages and resource
 * factories, construct an {@link com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader}
 * and an {@link UpgradingURIConverter}, and add the version content-handlers — then hands back the
 * converter and the target version's content type. {@link BatchUpgradeCli} loads it by
 * fully-qualified class name (it must have a public no-argument constructor) and drives the batch
 * run.
 */
public interface BatchUpgradeConfigurer {

	/**
	 * Builds the fully-wired converter the batch run streams every instance through.
	 *
	 * @param policy the post-migration validation policy to apply (the CLI's {@code --strict} flag
	 *        selects {@link ValidationPolicy#STRICT}; otherwise the app's default applies). An
	 *        implementation should honour it — e.g. {@code upgrader.setValidationPolicy(policy)} —
	 *        so that under {@code STRICT} an invalid migration surfaces as an isolated per-file
	 *        failure rather than a silently-written bad model.
	 * @return an {@link UpgradingURIConverter} with the app's upgrader, resource set, and version
	 *         content-handlers in place.
	 */
	UpgradingURIConverter createConverter(ValidationPolicy policy) throws Exception;

	/** The content type (nsURI) of the version every instance is upgraded to. */
	String getTargetContentType();

	/**
	 * The file extension of the instances to upgrade (e.g. {@code "library"}). The CLI can override
	 * this with {@code --ext}; this is the app's default.
	 */
	String getFileExtension();
}
