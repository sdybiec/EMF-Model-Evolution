package com.humanfactor.emf.tools;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Runs an external process for the heavyweight integration/journey tests and captures its merged
 * stdout/stderr — the loop every {@code mvn clean verify} / forked-CLI test hand-rolled identically (a
 * reader thread draining the stream, a bounded {@code waitFor}, forcible kill on timeout).
 *
 * <p>Framework-neutral on purpose: the two JUnit&nbsp;5 tools-core ITs and the two JUnit&nbsp;3 journey
 * tests in the acceptance harness both depend on it (via the {@code emodel-tools-core} test-jar). It calls
 * no assertion API — a timeout throws {@link AssertionError} (which both frameworks treat as a failure) and
 * a launch failure propagates the raw {@link java.io.IOException} so each caller can skip or fail as it sees
 * fit.
 */
public final class ProcessRunner {

	private ProcessRunner() {
	}

	/** The exit code and merged stdout/stderr of a finished process. */
	public static final class Result {
		public final int exitCode;
		public final String output;

		public Result(int exitCode, String output) {
			this.exitCode = exitCode;
			this.output = output;
		}
	}

	/**
	 * Runs {@code command} in {@code workingDir}, draining its merged output, and returns the exit code and
	 * captured text. Throws {@link java.io.IOException} if the process cannot be launched and
	 * {@link AssertionError} (after a forcible kill) if it does not finish within {@code timeoutMinutes}.
	 */
	public static Result run(List<String> command, Path workingDir, int timeoutMinutes) throws Exception {
		ProcessBuilder pb = new ProcessBuilder(command).directory(workingDir.toFile()).redirectErrorStream(true);
		Process process = pb.start();
		StringBuilder out = new StringBuilder();
		Thread reader = new Thread(() -> {
			try (BufferedReader r = new BufferedReader(
					new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
				for (String line; (line = r.readLine()) != null;) {
					synchronized (out) {
						out.append(line).append('\n');
					}
				}
			} catch (Exception ignored) {
				// stream closed on process exit
			}
		});
		reader.setDaemon(true);
		reader.start();
		if (!process.waitFor(timeoutMinutes, TimeUnit.MINUTES)) {
			process.destroyForcibly();
			reader.join(2000);
			synchronized (out) {
				throw new AssertionError(
						"process timed out after " + timeoutMinutes + " min. Tail:\n" + tail(out.toString(), 60));
			}
		}
		reader.join(5000);
		synchronized (out) {
			return new Result(process.exitValue(), out.toString());
		}
	}

	/** The last {@code lines} lines of {@code text} — for compact failure messages that quote a build log. */
	public static String tail(String text, int lines) {
		String[] all = text.split("\n");
		int from = Math.max(0, all.length - lines);
		StringBuilder sb = new StringBuilder();
		for (int i = from; i < all.length; i++) {
			sb.append(all[i]).append('\n');
		}
		return sb.toString();
	}
}
