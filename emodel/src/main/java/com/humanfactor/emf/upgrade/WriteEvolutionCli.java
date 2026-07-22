package com.humanfactor.emf.upgrade;

import java.io.PrintStream;
import java.lang.reflect.Method;

/**
 * A thin command-line entry point that <b>re-emits a portable {@code <model>.evolution} snapshot</b>
 * by invoking a generated runtime facade's {@code writeEvolutionResource(String)}.
 *
 * <p>Building the evolution is application-specific (it scans the app's model contributions), so the
 * CLI does not reconstruct it. Instead it loads the app's {@code <Model>Upgrade} facade (by
 * fully-qualified name) and calls its static {@code writeEvolutionResource(outputFile)}, which builds
 * the evolution and writes it with portable {@code platform:/plugin} URIs:
 *
 * <pre>
 *   java com.humanfactor.emf.upgrade.WriteEvolutionCli \
 *       --facade com.acme.model.runtime.LibraryUpgrade \
 *       --output src/main/resources/library.evolution
 * </pre>
 *
 * <p>Run it after {@code add-version} / {@code freeze-and-bump} so a committed snapshot stays current
 * for read-mode. Exit code {@code 0} on success, {@code 1} on a write/reflection error, {@code 2} on
 * a usage error. {@link #main(String[])} adds {@link System#exit}; {@link #execute(String[],
 * PrintStream)} returns the code without exiting, so a Maven mojo (loading this off the project's
 * runtime classpath) or a test can drive it in-process.
 */
public class WriteEvolutionCli {

	public static final int EXIT_OK = 0;
	public static final int EXIT_ERROR = 1;
	public static final int EXIT_USAGE = 2;

	public static void main(String[] args) {
		System.exit(execute(args, System.out, System.err));
	}

	/** As {@link #execute(String[], PrintStream, PrintStream)} with a single stream for both output and
	 *  errors (in-process callers that capture one stream, e.g. tests). */
	public static int execute(String[] argv, PrintStream out) {
		return execute(argv, out, out);
	}

	/**
	 * Parses {@code argv}, re-emits the snapshot, and returns the exit code without calling exit. Success
	 * goes to {@code out}; errors and usage go to {@code err} so that, launched from Eclipse, the failure
	 * activates the Console view (Eclipse shows it on standard-error output by default) instead of being
	 * missed on a hidden console.
	 */
	public static int execute(String[] argv, PrintStream out, PrintStream err) {
		String facade = null;
		String output = null;
		for (int i = 0; i + 1 < argv.length; i += 2) {
			if ("--facade".equals(argv[i])) {
				facade = argv[i + 1];
			} else if ("--output".equals(argv[i])) {
				output = argv[i + 1];
			}
		}
		if (facade == null || output == null) {
			err.println("usage: WriteEvolutionCli --facade <Model>Upgrade-FQN --output <path.evolution>");
			return EXIT_USAGE;
		}
		try {
			Class<?> facadeClass = Class.forName(facade, true, Thread.currentThread().getContextClassLoader());
			Method write = facadeClass.getMethod("writeEvolutionResource", String.class);
			write.invoke(null, output);
			out.println("Wrote portable evolution snapshot: " + output);
			return EXIT_OK;
		} catch (ClassNotFoundException e) {
			err.println("Facade class not found on the runtime classpath: " + facade
					+ " (generate it with emodel:generate-runtime).");
			return EXIT_ERROR;
		} catch (NoSuchMethodException e) {
			err.println("Facade " + facade + " has no writeEvolutionResource(String); regenerate the runtime adapter.");
			return EXIT_ERROR;
		} catch (Exception e) {
			Throwable cause = e.getCause() != null ? e.getCause() : e;
			err.println("Failed to write the evolution snapshot: " + cause);
			return EXIT_ERROR;
		}
	}
}
