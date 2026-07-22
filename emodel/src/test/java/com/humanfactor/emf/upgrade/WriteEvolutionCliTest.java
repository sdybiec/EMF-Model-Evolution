package com.humanfactor.emf.upgrade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

/**
 * The {@link WriteEvolutionCli} stream routing: errors go to {@code err} (so, launched from Eclipse, they
 * activate the Console view), success goes to {@code out}, and the single-stream overload stays
 * backward-compatible for in-process callers.
 */
class WriteEvolutionCliTest {

	@Test
	void routesAFacadeNotFoundErrorToStderrNotStdout() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ByteArrayOutputStream err = new ByteArrayOutputStream();
		int code = WriteEvolutionCli.execute(new String[] { "--facade", "com.acme.Nope", "--output", "x.evolution" },
				stream(out), stream(err));

		assertEquals(WriteEvolutionCli.EXIT_ERROR, code, "a missing facade is an error exit");
		assertTrue(text(err).contains("Facade class not found on the runtime classpath: com.acme.Nope"),
				"the actionable message goes to standard error");
		assertTrue(text(err).contains("generate it with emodel:generate-runtime"), "with the fix hint");
		assertEquals("", text(out), "nothing on standard out for a failure");
	}

	@Test
	void routesUsageToStderr() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ByteArrayOutputStream err = new ByteArrayOutputStream();
		int code = WriteEvolutionCli.execute(new String[] {}, stream(out), stream(err));
		assertEquals(WriteEvolutionCli.EXIT_USAGE, code);
		assertTrue(text(err).contains("usage:"), "usage goes to standard error");
		assertEquals("", text(out));
	}

	@Test
	void singleStreamOverloadKeepsErrorsOnThatStream() {
		// In-process callers (a mojo, a test) that capture one stream still see the error on it.
		ByteArrayOutputStream both = new ByteArrayOutputStream();
		int code = WriteEvolutionCli.execute(new String[] { "--facade", "com.acme.Nope", "--output", "x.evolution" },
				stream(both));
		assertEquals(WriteEvolutionCli.EXIT_ERROR, code);
		assertTrue(text(both).contains("Facade class not found"), "the single-stream overload routes the error to it");
	}

	private static PrintStream stream(ByteArrayOutputStream sink) {
		return new PrintStream(sink, true, StandardCharsets.UTF_8);
	}

	private static String text(ByteArrayOutputStream sink) {
		return new String(sink.toByteArray(), StandardCharsets.UTF_8).trim();
	}
}
