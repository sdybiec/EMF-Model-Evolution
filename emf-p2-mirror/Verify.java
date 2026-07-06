import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Verify — offline smoke test of the mirror produced by {@link Mirror}.
 *
 * <p>Cross-platform, dependency-free replacement for the former {@code verify.sh}.
 * Runs on any OS with a JDK 11+, with no Maven required for the default checks:
 * <pre>{@code   java Verify.java            (from the emf-p2-mirror directory)
 *   java Verify.java --maven    (also run the Maven-resolution smoke, if mvn is found)}</pre>
 *
 * <p>Default (always portable):
 * <ol>
 *   <li><b>Structural</b> — every pinned GAV has a jar + pom + checksums; the
 *       recorded SHA-1 matches the jar; and every inter-EMF dependency the POM
 *       declares resolves to a version present in the mirror.</li>
 *   <li><b>Runtime</b> — a class loader over the mirrored {@code common} /
 *       {@code ecore} / {@code ecore.xmi} jars initialises {@code EcorePackage},
 *       creates and mutates a model element, and links the XMI resource factory.</li>
 * </ol>
 *
 * <p>With {@code --maven}: installs the mirror into the local cache and runs the
 * {@code smoke/} Maven project with {@code mvn -o} (proves the curated POMs
 * resolve). Skipped with a note if no {@code mvn}/{@code mvn.cmd} is on the PATH.
 */
public class Verify {

    static final String GROUP_PATH = "org/eclipse/emf";

    static final class Bundle {
        final String id, mavenVersion;
        Bundle(String id, String v) { this.id = id; mavenVersion = v; }
    }

    public static void main(String[] args) throws Exception {
        boolean runMaven = false;
        for (String a : args) {
            if ("--maven".equals(a)) runMaven = true;
        }

        Path home = resolveHome();
        Path repoDir = pathEnv("REPO_DIR", home.resolve("repository"));
        Path manifest = home.resolve("bundles.tsv");

        if (!Files.isDirectory(repoDir.resolve(GROUP_PATH).resolve("org.eclipse.emf.ecore"))) {
            fail("mirror not populated at " + repoDir + ". Run: java Mirror.java");
        }
        List<Bundle> bundles = readManifest(manifest);

        System.out.println("Verifying mirror at " + repoDir);
        System.out.println();

        System.out.println("[1/2] Structural + POM-consistency check");
        structuralCheck(repoDir, bundles);
        System.out.println("      OK - all artifacts present, checksums match, inter-EMF deps resolve.");
        System.out.println();

        System.out.println("[2/2] Runtime smoke (class loader over mirrored jars)");
        runtimeSmoke(repoDir, bundles);
        System.out.println("      OK - EcorePackage initialised, model element round-tripped, XMI linked.");
        System.out.println();

        if (runMaven) {
            System.out.println("[+] Maven-resolution smoke (--maven)");
            mavenSmoke(home, repoDir, bundles);
        } else {
            System.out.println("(Pass --maven to also run the Maven-resolution smoke against smoke/.)");
        }

        System.out.println();
        System.out.println("OK - mirror verified.");
    }

    // --- (1) structural + POM consistency -----------------------------------

    static void structuralCheck(Path repoDir, List<Bundle> bundles) throws Exception {
        for (Bundle b : bundles) {
            Path dir = repoDir.resolve(GROUP_PATH).resolve(b.id).resolve(b.mavenVersion);
            String stem = b.id + "-" + b.mavenVersion;
            Path jar = dir.resolve(stem + ".jar");
            Path pom = dir.resolve(stem + ".pom");
            requireFile(jar);
            requireFile(pom);
            requireFile(Paths.get(jar + ".sha1"));
            requireFile(Paths.get(pom + ".sha1"));

            String recorded = readString(Paths.get(jar + ".sha1")).trim();
            String actual = hash(jar, "SHA-1");
            if (!recorded.equalsIgnoreCase(actual)) {
                fail("SHA-1 mismatch for " + jar + " (recorded " + recorded + ", actual " + actual + ")");
            }

            for (String[] dep : emfDepsOf(pom)) {
                String depId = dep[0];
                String lower = lowerBound(dep[1]);
                Path depDir = repoDir.resolve(GROUP_PATH).resolve(depId).resolve(lower);
                if (!Files.isDirectory(depDir)) {
                    fail(b.id + " depends on " + depId + " " + dep[1]
                            + " but the mirror has no " + depId + ":" + lower);
                }
            }
            System.out.println("      - " + b.id + ":" + b.mavenVersion + "  (jar+pom+checksums, deps resolve)");
        }
    }

    /** Returns {artifactId, versionSpec} for each org.eclipse.emf dependency in a POM. */
    static List<String[]> emfDepsOf(Path pom) throws IOException {
        String xml = readString(pom);
        List<String[]> out = new ArrayList<>();
        Matcher m = Pattern.compile("<dependency>(.*?)</dependency>", Pattern.DOTALL).matcher(xml);
        while (m.find()) {
            String d = m.group(1);
            String g = tag(d, "groupId");
            if (!"org.eclipse.emf".equals(g)) continue;
            out.add(new String[] { tag(d, "artifactId"), tag(d, "version") });
        }
        return out;
    }

    static String tag(String xml, String name) {
        Matcher m = Pattern.compile("<" + name + ">(.*?)</" + name + ">", Pattern.DOTALL).matcher(xml);
        return m.find() ? m.group(1).trim() : null;
    }

    /** Lower bound of a Maven range like {@code [2.45.0,3.0.0)}; a plain version passes through. */
    static String lowerBound(String spec) {
        if (spec == null) return null;
        String s = spec.trim();
        if (s.startsWith("[") || s.startsWith("(")) {
            s = s.substring(1);
            int comma = s.indexOf(',');
            if (comma >= 0) s = s.substring(0, comma);
        }
        return s.trim();
    }

    // --- (2) runtime smoke via an isolated class loader ---------------------

    static void runtimeSmoke(Path repoDir, List<Bundle> bundles) throws Exception {
        URL[] cp = {
            jarUrl(repoDir, bundles, "org.eclipse.emf.common"),
            jarUrl(repoDir, bundles, "org.eclipse.emf.ecore"),
            jarUrl(repoDir, bundles, "org.eclipse.emf.ecore.xmi"),
        };
        // JDK-only parent so the mirrored EMF is the only EMF on this loader.
        try (URLClassLoader cl = new URLClassLoader(cp, ClassLoader.getPlatformClassLoader())) {
            // common resolved
            cl.loadClass("org.eclipse.emf.common.util.BasicEList").getDeclaredConstructor().newInstance();

            // ecore initialises
            Class<?> ecorePackage = cl.loadClass("org.eclipse.emf.ecore.EcorePackage");
            Object eInstance = ecorePackage.getField("eINSTANCE").get(null);
            Object name = ecorePackage.getMethod("getName").invoke(eInstance);
            if (!"ecore".equals(name)) {
                fail("EcorePackage.getName() returned " + name + " (expected 'ecore')");
            }

            // exercise the generated model: create + mutate an EClass
            Object factory = cl.loadClass("org.eclipse.emf.ecore.EcoreFactory").getField("eINSTANCE").get(null);
            Object eClass = factory.getClass().getMethod("createEClass").invoke(factory);
            eClass.getClass().getMethod("setName", String.class).invoke(eClass, "Book");
            Object got = eClass.getClass().getMethod("getName").invoke(eClass);
            if (!"Book".equals(got)) {
                fail("EClass.getName() returned " + got + " (expected 'Book')");
            }

            // xmi jar links against ecore
            cl.loadClass("org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl")
                    .getDeclaredConstructor().newInstance();
        }
    }

    static URL jarUrl(Path repoDir, List<Bundle> bundles, String id) throws Exception {
        String v = versionOf(bundles, id);
        Path jar = repoDir.resolve(GROUP_PATH).resolve(id).resolve(v).resolve(id + "-" + v + ".jar");
        requireFile(jar);
        return jar.toUri().toURL();
    }

    static String versionOf(List<Bundle> bundles, String id) {
        for (Bundle b : bundles) if (b.id.equals(id)) return b.mavenVersion;
        fail("bundles.tsv has no entry for " + id);
        return null;
    }

    // --- (+) optional Maven-resolution smoke --------------------------------

    static void mavenSmoke(Path home, Path repoDir, List<Bundle> bundles) throws Exception {
        String mvn = findMaven();
        if (mvn == null) {
            System.out.println("      SKIPPED - no mvn/mvn.cmd on PATH; the portable checks above already");
            System.out.println("               prove the artifacts. Install Maven to run this deeper check.");
            return;
        }
        Path cache = pathEnv("LOCAL_CACHE", Paths.get(System.getProperty("user.home"), ".m2", "repository"));
        System.out.println("      installing mirror into local cache: " + cache.resolve(GROUP_PATH));
        copyTree(repoDir.resolve(GROUP_PATH), cache.resolve(GROUP_PATH));

        Path smokePom = home.resolve("smoke").resolve("pom.xml");
        System.out.println("      running: " + mvn + " -o -f " + smokePom + " test");
        Process p = new ProcessBuilder(mvn, "-o", "-f", smokePom.toString(), "test")
                .inheritIO().start();
        int code = p.waitFor();
        if (code != 0) {
            fail("Maven-resolution smoke failed (exit " + code + ")");
        }
        System.out.println("      OK - mirrored artifacts resolved and tested offline via Maven.");
    }

    static String findMaven() {
        boolean win = System.getProperty("os.name", "").toLowerCase().contains("win");
        List<String> names = win ? List.of("mvn.cmd", "mvn.bat", "mvn") : List.of("mvn");
        String path = System.getenv("PATH");
        if (path == null) return null;
        for (String dir : path.split(Pattern.quote(java.io.File.pathSeparator))) {
            if (dir.isEmpty()) continue;
            for (String n : names) {
                Path cand = Paths.get(dir, n);
                if (Files.isRegularFile(cand) && Files.isExecutable(cand)) {
                    return cand.toString();
                }
            }
        }
        return null;
    }

    static void copyTree(Path src, Path dst) throws IOException {
        try (Stream<Path> walk = Files.walk(src)) {
            for (Path s : (Iterable<Path>) walk::iterator) {
                Path rel = src.relativize(s);
                Path d = dst.resolve(rel.toString());
                if (Files.isDirectory(s)) {
                    Files.createDirectories(d);
                } else {
                    Files.createDirectories(d.getParent());
                    Files.copy(s, d, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    // --- helpers ------------------------------------------------------------

    static void requireFile(Path p) {
        if (!Files.isRegularFile(p)) fail("missing expected file: " + p);
    }

    static String hash(Path file, String algo) throws Exception {
        MessageDigest md = MessageDigest.getInstance(algo);
        byte[] buf = new byte[8192];
        try (InputStream in = Files.newInputStream(file)) {
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    static String readString(Path p) throws IOException {
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }

    static List<Bundle> readManifest(Path manifest) throws IOException {
        List<Bundle> out = new ArrayList<>();
        for (String line : Files.readAllLines(manifest, StandardCharsets.UTF_8)) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) continue;
            String[] f = t.split("\\s+");
            if (f.length < 3) fail("malformed manifest line: " + line);
            out.add(new Bundle(f[0], f[2]));
        }
        if (out.isEmpty()) fail("no bundles found in manifest");
        return out;
    }

    static Path resolveHome() {
        String env = System.getenv("MIRROR_HOME");
        if (env != null && !env.isEmpty()) return Paths.get(env).toAbsolutePath();
        Path cwd = Paths.get("").toAbsolutePath();
        if (Files.isRegularFile(cwd.resolve("bundles.tsv"))) return cwd;
        Path sub = cwd.resolve("emf-p2-mirror");
        if (Files.isRegularFile(sub.resolve("bundles.tsv"))) return sub;
        fail("cannot find bundles.tsv; run from the emf-p2-mirror directory or set MIRROR_HOME");
        return cwd;
    }

    static Path pathEnv(String name, Path def) {
        String v = System.getenv(name);
        return (v == null || v.isEmpty()) ? def : Paths.get(v).toAbsolutePath();
    }

    static void fail(String msg) {
        System.err.println("FAILED: " + msg);
        System.exit(1);
    }
}
