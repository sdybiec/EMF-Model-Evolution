package com.humanfactor.emf.emodel.outofcore;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/** Runs {@link OutOfCoreHeapProbe} in a forked JVM with a fixed heap, and can kill it part way. */
final class ForkedProbe {

	/** How a forked run ended. */
	static final class Result {
		int exitCode;
		String output;
		/** The probe's {@code RESULT} line, without the prefix; empty if it printed none. */
		String result = "";
		/** Whether the test killed it. */
		boolean killed;
		/** Whether it ran out of time, and was killed for it. */
		boolean timedOut;

		boolean outOfMemory() {
			return exitCode != 0 && output.contains("OutOfMemoryError");
		}
	}

	private static final long TIMEOUT_MINUTES = 30;

	private ForkedProbe() {
	}

	/** Runs the probe to completion. */
	static Result run(String heap, List<String> properties, String... args) throws IOException, InterruptedException {
		return run(heap, properties, line -> false, args);
	}

	/**
	 * Runs the probe, killing it with {@link Process#destroyForcibly()} (SIGKILL on Unix, TerminateProcess on
	 * Windows: no shutdown hook or {@code finally} runs) as soon as a line of its output satisfies {@code killWhen}.
	 */
	static Result run(String heap, List<String> properties, Predicate<String> killWhen, String... args)
			throws IOException, InterruptedException {
		Result result = run(heap, properties, killWhen, TimeUnit.MINUTES.toSeconds(TIMEOUT_MINUTES), args);
		if (result.timedOut) {
			throw new IllegalStateException("Timed out after " + TIMEOUT_MINUTES + " minutes: " + Arrays.asList(args));
		}
		return result;
	}

	/** As {@link #run(String, List, Predicate, String...)}, but a run that takes too long is killed and reported. */
	static Result run(String heap, List<String> properties, Predicate<String> killWhen, long timeoutSeconds,
			String... args) throws IOException, InterruptedException {
		List<String> command = new ArrayList<String>(Arrays.asList(
				Paths.get(System.getProperty("java.home"), "bin", "java").toString(), "-Xmx" + heap,
				"-XX:+UseSerialGC", "-XX:+ExitOnOutOfMemoryError", "-Dorg.slf4j.simpleLogger.defaultLogLevel=warn"));
		for (String property : properties) {
			command.add("-D" + property);
		}
		command.addAll(Arrays.asList("-cp", System.getProperty("java.class.path"), OutOfCoreHeapProbe.class.getName()));
		command.addAll(Arrays.asList(args));
		Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
		Result result = new Result();
		StringBuilder output = new StringBuilder();
		Thread reader = new Thread(() -> {
			try (BufferedReader in = new BufferedReader(
					new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
				for (String line = in.readLine(); line != null; line = in.readLine()) {
					synchronized (output) {
						output.append(line).append('\n');
					}
					if (line.startsWith("RESULT ")) {
						result.result = line.substring("RESULT ".length());
					}
					if (!result.killed && killWhen.test(line)) {
						result.killed = true;
						process.destroyForcibly();
					}
				}
			} catch (IOException e) {
				// The stream closes when the process is killed.
			}
		}, "forked-probe-output");
		reader.setDaemon(true);
		reader.start();
		if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
			result.timedOut = true;
			process.destroyForcibly();
			process.waitFor();
		}
		reader.join(TimeUnit.SECONDS.toMillis(30));
		result.exitCode = process.exitValue();
		synchronized (output) {
			result.output = output.toString();
		}
		return result;
	}
}
