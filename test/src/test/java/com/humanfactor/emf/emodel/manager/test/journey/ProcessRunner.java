package com.humanfactor.emf.emodel.manager.test.journey;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Runs an external process for the split-migration journey tests and captures its merged stdout/stderr — a
 * reader thread draining the stream, a bounded {@code waitFor}, forcible kill on timeout.
 *
 * <p>A deliberate sibling of {@code com.humanfactor.emf.tools.ProcessRunner} in emodel-tools-core (which the
 * two tools-core ITs share): the ~40 lines are duplicated across the module boundary <em>on purpose</em>,
 * rather than shared via a cross-module test-jar dependency — that dependency made a fresh {@code -Prelease}
 * reactor build fragile (a stale negative-cache entry for the {@code tests} classifier blocks resolution).
 * A self-contained test module is worth the small copy.
 *
 * <p>Framework-neutral: it calls no assertion API — a timeout throws {@link AssertionError} and a launch
 * failure propagates the raw {@link java.io.IOException}, so each caller can skip or fail as it sees fit.
 */
final class ProcessRunner {

	private ProcessRunner() {
	}

	/** The exit code and merged stdout/stderr of a finished process. */
	static final class Result {
		final int exitCode;
		final String output;

		Result(int exitCode, String output) {
			this.exitCode = exitCode;
			this.output = output;
		}
	}

	/**
	 * Runs {@code command} in {@code workingDir}, draining its merged output, and returns the exit code and
	 * captured text. Throws {@link java.io.IOException} if the process cannot be launched and
	 * {@link AssertionError} (after a forcible kill) if it does not finish within {@code timeoutMinutes}.
	 */
	static Result run(List<String> command, Path workingDir, int timeoutMinutes) throws Exception {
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
	static String tail(String text, int lines) {
		String[] all = text.split("\n");
		int from = Math.max(0, all.length - lines);
		StringBuilder sb = new StringBuilder();
		for (int i = from; i < all.length; i++) {
			sb.append(all[i]).append('\n');
		}
		return sb.toString();
	}
}
