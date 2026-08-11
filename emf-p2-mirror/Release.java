import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Release — build the whole mirror for a given EMF release in one step, by chaining the two tools you would
 * otherwise run by hand:
 *
 * <ol>
 *   <li>{@code BundlesTsvBuilder --emf-release <version> --repin bundles.tsv -o bundles-<version>.tsv} —
 *       pin the current {@code bundles.tsv} set to that release's exact bundle versions; then</li>
 *   <li>{@code Mirror --release <version> --manifest bundles-<version>.tsv [--sources]} — download those
 *       bundles from the release's p2 site and build the flat-file Maven repo.</li>
 * </ol>
 *
 * <p>Same zero-dependency, source-launch style as the other tools (JDK 11+):
 * <pre>{@code   java Release.java 2.43.0            (from the emf-p2-mirror directory)
 *   java Release.java 2.43.0 --no-sources}</pre>
 *
 * <p>It is a thin orchestrator: it runs {@code BundlesTsvBuilder.java} and {@code Mirror.java} as separate
 * {@code java} source-launches (inheriting this console, so their reports stream live) rather than
 * duplicating their logic, so every fix/behaviour stays in one place. Source mirroring ({@code --sources})
 * is on by default; pass {@code --no-sources} to skip it. The generated per-release manifest
 * ({@code bundles-<version>.tsv}) is left beside {@code bundles.tsv} for review/reuse.
 *
 * <p>The version may be given positionally or as {@code --release <version>} / {@code --emf-release <version>}.
 * A satellite row (its own 4th-column update site) is not re-pinned by step 1 (repin only touches rows served
 * by the release site) — it is mirrored at its existing pin, as documented for {@code BundlesTsvBuilder}.
 */
public class Release {

    public static void main(String[] args) throws Exception {
        String version = null;
        boolean sources = true;
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--release":
                case "--emf-release":
                    version = requireValue(args, ++i, arg);
                    break;
                case "--sources":
                    sources = true;
                    break;
                case "--no-sources":
                    sources = false;
                    break;
                case "--help":
                case "-h":
                    printUsage();
                    return;
                default:
                    if (arg.startsWith("-")) {
                        fail("unknown argument: " + arg + "  (try --help)");
                    } else if (version == null) {
                        version = arg;
                    } else {
                        fail("unexpected argument: " + arg + " (version already given as '" + version + "')");
                    }
            }
        }
        if (version == null || version.isEmpty()) {
            fail("an EMF release version is required, e.g. `java Release.java 2.43.0`  (try --help)");
        }

        Path home = resolveHome();
        Path builder = home.resolve("BundlesTsvBuilder.java");
        Path mirror = home.resolve("Mirror.java");
        Path baseManifest = home.resolve("bundles.tsv");
        Path releaseManifest = home.resolve("bundles-" + version + ".tsv");
        requireFile(builder, "BundlesTsvBuilder.java");
        requireFile(mirror, "Mirror.java");
        requireFile(baseManifest, "bundles.tsv (the template to re-pin)");

        String java = javaExe();

        System.out.println("=== Building the EMF " + version + " mirror ===");
        System.out.println();
        System.out.println("== Step 1/2: pin bundles.tsv to EMF " + version + " -> " + releaseManifest.getFileName());
        run(home, list(java, builder.toString(), "--emf-release", version,
                "--repin", baseManifest.toString(), "-o", releaseManifest.toString()));

        System.out.println();
        System.out.println("== Step 2/2: mirror EMF " + version + (sources ? " (with sources)" : ""));
        List<String> cmd = list(java, mirror.toString(), "--release", version,
                "--manifest", releaseManifest.toString());
        if (sources) {
            cmd.add("--sources");
        }
        run(home, cmd);

        System.out.println();
        System.out.println("Done. EMF " + version + " mirror built from " + releaseManifest.getFileName()
                + ". Next: java Verify.java");
    }

    /** Runs a command in {@code dir}, streaming its output to this console; fails the run on a non-zero exit. */
    static void run(Path dir, List<String> command) throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(command).directory(dir.toFile()).inheritIO();
        // Pin the child's module dir so its bundles.tsv / outputs resolve to the same place regardless of CWD.
        pb.environment().put("MIRROR_HOME", dir.toString());
        int code = pb.start().waitFor();
        if (code != 0) {
            fail("step failed (exit " + code + "): " + String.join(" ", command));
        }
    }

    /** The {@code java} launcher of the running JDK, so the child uses the same JDK; falls back to {@code java}. */
    static String javaExe() {
        String javaHome = System.getProperty("java.home");
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        if (javaHome != null && !javaHome.isEmpty()) {
            Path p = Paths.get(javaHome, "bin", windows ? "java.exe" : "java");
            if (Files.isExecutable(p)) {
                return p.toString();
            }
        }
        return "java";
    }

    /** The module dir holding the tools + bundles.tsv: MIRROR_HOME, else CWD or ./emf-p2-mirror if it has them. */
    static Path resolveHome() {
        String env = System.getenv("MIRROR_HOME");
        if (env != null && !env.isEmpty()) {
            return Paths.get(env).toAbsolutePath();
        }
        Path cwd = Paths.get("").toAbsolutePath();
        if (Files.isRegularFile(cwd.resolve("Mirror.java"))) {
            return cwd;
        }
        Path sub = cwd.resolve("emf-p2-mirror");
        if (Files.isRegularFile(sub.resolve("Mirror.java"))) {
            return sub;
        }
        fail("cannot find the tools; run from the emf-p2-mirror directory or set MIRROR_HOME");
        return cwd; // unreachable
    }

    static List<String> list(String... items) {
        List<String> out = new ArrayList<>();
        for (String item : items) {
            out.add(item);
        }
        return out;
    }

    static String requireValue(String[] args, int index, String option) {
        if (index >= args.length) {
            fail(option + " requires a value");
        }
        return args[index];
    }

    static void requireFile(Path file, String what) {
        if (!Files.isRegularFile(file)) {
            fail("not found: " + what + " (expected at " + file + ")");
        }
    }

    static void printUsage() {
        System.out.println("Usage: java Release.java <version> [--no-sources]");
        System.out.println("       java Release.java --release <version> [--no-sources]");
        System.out.println();
        System.out.println("Builds the whole mirror for one EMF release in two steps:");
        System.out.println("  1. BundlesTsvBuilder --emf-release <version> --repin bundles.tsv -o bundles-<version>.tsv");
        System.out.println("  2. Mirror --release <version> --manifest bundles-<version>.tsv [--sources]");
        System.out.println();
        System.out.println("  <version>      the EMF p2 release, e.g. 2.43.0 (the EMF that ships in Eclipse 2025-09)");
        System.out.println("  --no-sources   skip mirroring the -sources.jar bundles (sources are included by default)");
        System.out.println("  --help, -h     show this help");
        System.out.println();
        System.out.println("Run from the emf-p2-mirror directory (or set MIRROR_HOME). Then: java Verify.java");
    }

    static void fail(String msg) {
        System.err.println("ERROR: " + msg);
        System.exit(1);
    }
}
