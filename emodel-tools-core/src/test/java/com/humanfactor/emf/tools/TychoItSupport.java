package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Shared plumbing for the opt-in Tycho build ITs (JUnit&nbsp;5): launch a real {@code mvn clean verify} on a
 * generated reactor, inheriting the environment (proxy/CA), and <em>skip</em> — rather than fail — when the
 * Maven binary cannot be launched (so a machine without {@code mvn} on the path degrades gracefully). The
 * binary is {@code -Demf.mvn} (default {@code mvn}).
 */
public final class TychoItSupport {

	private TychoItSupport() {
	}

	/** Runs {@code mvn -B -e -f <reactor>/pom.xml clean verify}; assume-skips if the binary won't launch. */
	public static ProcessRunner.Result runMavenVerify(Path reactor, int timeoutMinutes) throws Exception {
		String mvn = System.getProperty("emf.mvn", "mvn");
		try {
			return ProcessRunner.run(
					Arrays.asList(mvn, "-B", "-e", "-f", reactor.resolve("pom.xml").toString(), "clean", "verify"),
					reactor, timeoutMinutes);
		} catch (IOException e) {
			assumeTrue(false, "could not launch '" + mvn + "' (set -Demf.mvn): " + e);
			throw new IllegalStateException(e); // unreachable
		}
	}
}
