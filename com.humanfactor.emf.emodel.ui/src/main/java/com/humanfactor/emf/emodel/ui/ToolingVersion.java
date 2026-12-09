package com.humanfactor.emf.emodel.ui;

import com.humanfactor.emf.tools.spec.EModelProjectSpec;

/** The framework version that projects the tooling generates depend on. */
public final class ToolingVersion {

	private ToolingVersion() {
	}

	/**
	 * The framework version the generated modules should depend on: the version of the <b>running</b>
	 * tooling, so a scaffolded project resolves against the same framework build that produced it. Read
	 * authoritatively from the tools bundle's OSGi version (which cannot go stale like a packaged
	 * resource), keeping the resource-derived Maven version only when it agrees with that bundle (so a dev
	 * {@code -SNAPSHOT} suffix is preserved). Falls back to the resource version outside OSGi.
	 */
	public static String framework() {
		String maven = new EModelProjectSpec().getEmodelVersion();
		try {
			org.osgi.framework.Bundle bundle = org.osgi.framework.FrameworkUtil.getBundle(EModelProjectSpec.class);
			if (bundle != null && bundle.getVersion() != null) {
				org.osgi.framework.Version v = bundle.getVersion();
				String numeric = v.getMajor() + "." + v.getMinor() + "." + v.getMicro();
				if (maven != null && maven.replace("-SNAPSHOT", "").equals(numeric)) {
					return maven; // the resource matches the running bundle — trust its exact (maybe -SNAPSHOT) form
				}
				return numeric; // the resource is stale/missing — the bundle's own version is authoritative
			}
		} catch (Throwable notOsgi) {
			// not in an OSGi runtime — use the resource-based version
		}
		return maven;
	}

}
