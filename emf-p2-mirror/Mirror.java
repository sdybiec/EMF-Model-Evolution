import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;

/**
 * Mirror — download pinned EMF bundle jars from the Eclipse p2 release
 * repository and write them into a flat-file, Maven-Central-shaped repository
 * with curated POMs, checksums, and metadata.
 *
 * <p>Cross-platform, dependency-free replacement for the former {@code mirror.sh}.
 * Runs on any OS with a JDK 11+ (no Maven, curl, or unzip needed):
 * <pre>{@code   java Mirror.java   (from the emf-p2-mirror directory)}</pre>
 *
 * <p>This is the only step that touches the network (it fetches from
 * {@code download.eclipse.org}). {@code Verify.java} is then fully offline.
 *
 * <p>Configuration (all overridable via environment variables):
 * <ul>
 *   <li>{@code P2_RELEASE}   — EMF p2 release to mirror (default 2.46.0)</li>
 *   <li>{@code P2_BASE}      — default p2 {@code plugins/} base URL (EMF core). A bundle
 *       may override this with an optional 4th column in bundles.tsv, so satellite
 *       projects (e.g. EMF Compare) can be mirrored without a second global site.</li>
 *   <li>{@code REPO_DIR}     — output flat-file repo (default ./repository)</li>
 *   <li>{@code DOWNLOAD_DIR} — jar download cache (default ./downloads)</li>
 *   <li>{@code MIRROR_HOME}  — module dir holding bundles.tsv (auto-detected)</li>
 * </ul>
 *
 * <p>Command-line options:
 * <ul>
 *   <li>{@code --release <version>} — the EMF p2 release the default source URL points at
 *       ({@code .../builds/release/<version>/plugins}); default {@code 2.46.0}. Overrides the
 *       {@code P2_RELEASE} env var. {@code P2_BASE} (whole URL) and a bundles.tsv 4th column still win.</li>
 *   <li>{@code --manifest <file>} — the bundle TSV to read (default {@code bundles.tsv} in the module
 *       dir); an absolute path, or one relative to the current directory.</li>
 *   <li>{@code --sources} — also mirror each bundle's source bundle as a {@code -sources.jar}
 *       classifier artifact, where the p2 site publishes one (so IDEs can attach sources).</li>
 * </ul>
 */
public class Mirror {

    static final String GROUP_ID = "org.eclipse.emf";
    static final String GROUP_PATH = "org/eclipse/emf";

    // External Eclipse Platform / JDT dependency version ranges, copied from
    // EMF's own Maven Central POMs so the curated POMs resolve those (already
    // published) artifacts straight from Central / ~/.m2.
    static final String RUNTIME_RANGE = "[3.9.0,4.0.0)";
    static final String RESOURCES_RANGE = "[3.8.0,4.0.0)";
    static final String JDT_CORE_RANGE = "[3.9.0,4.0.0)";
    static final String JDT_LAUNCHING_RANGE = "[3.5.0,4.0.0)";
    static final String DEBUG_CORE_RANGE = "[3.6.0,4.0.0)";
    static final String TEXT_RANGE = "[3.5.0,4.0.0)";
    static final String EXPRESSIONS_RANGE = "[3.6.0,4.0.0)";
    static final String COMMANDS_RANGE = "[3.6.0,4.0.0)";
    static final String FILESYSTEM_RANGE = "[1.7.0,2.0.0)";

    static final String PLATFORM = "org.eclipse.platform";
    static final String JDT = "org.eclipse.jdt";

    // Google Guava — EMF Compare Import-Packages com.google.common.* at [27.0.0,34.0);
    // it is on Maven Central, so the curated POM pins a concrete in-range release.
    static final String GUAVA = "com.google.guava";
    static final String GUAVA_VERSION = "33.4.0-jre";

    /** A single Maven dependency in a curated POM. */
    static final class Dep {
        final String groupId, artifactId, version;
        final boolean optional;
        Dep(String g, String a, String v, boolean o) { groupId = g; artifactId = a; version = v; optional = o; }
    }

    /**
     * A pinned bundle from bundles.tsv. {@code sourceBase} is the optional p2
     * {@code plugins/} URL to fetch this bundle from (for satellite projects such as
     * EMF Compare that live on a different update site); null means use the default
     * EMF-core release site.
     */
    static final class Bundle {
        final String id, osgiVersion, mavenVersion, sourceBase;
        Bundle(String id, String osgi, String maven, String sourceBase) {
            this.id = id; osgiVersion = osgi; mavenVersion = maven; this.sourceBase = sourceBase;
        }
    }

    public static void main(String[] args) throws Exception {
        boolean includeSources = false;
        String manifestArg = null;
        String releaseArg = null;
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--sources":
                case "--include-sources":
                    includeSources = true;
                    break;
                case "--manifest":
                case "--bundles":
                    manifestArg = requireValue(args, ++i, arg);
                    break;
                case "--release":
                case "--emf-release":
                    releaseArg = requireValue(args, ++i, arg);
                    break;
                case "--help":
                case "-h":
                    printUsage();
                    return;
                default:
                    fail("unknown argument: " + arg + "  (try --help)");
            }
        }

        // The manifest (bundle TSV) defaults to bundles.tsv in the module dir; --manifest overrides it with any
        // path (absolute, or relative to the current directory). When one is given, outputs anchor at MIRROR_HOME
        // if set, otherwise at the manifest's own directory — so a custom manifest doesn't require a bundles.tsv.
        Path home;
        Path manifest;
        if (manifestArg != null && !manifestArg.isEmpty()) {
            Path m = Paths.get(manifestArg);
            manifest = m.isAbsolute() ? m : Paths.get("").toAbsolutePath().resolve(manifestArg);
            String envHome = System.getenv("MIRROR_HOME");
            home = (envHome != null && !envHome.isEmpty()) ? Paths.get(envHome).toAbsolutePath()
                    : (manifest.getParent() != null ? manifest.getParent() : Paths.get("").toAbsolutePath());
        } else {
            home = resolveHome();
            manifest = home.resolve("bundles.tsv");
        }
        // The EMF release feeds the default p2 base URL (.../builds/release/<release>/plugins).
        // Precedence: --release  >  P2_RELEASE env  >  built-in default. P2_BASE still overrides the whole URL,
        // and a bundles.tsv 4th column overrides it per-bundle (for satellites on their own sites).
        String release = (releaseArg != null && !releaseArg.isEmpty()) ? releaseArg : env("P2_RELEASE", "2.46.0");
        String defaultBase = env("P2_BASE",
                "https://download.eclipse.org/modeling/emf/emf/builds/release/" + release + "/plugins");
        Path downloadDir = pathEnv("DOWNLOAD_DIR", home.resolve("downloads"));
        Path repoDir = pathEnv("REPO_DIR", home.resolve("repository"));

        if (!Files.isRegularFile(manifest)) {
            fail("manifest not found: " + manifest);
        }
        Files.createDirectories(downloadDir);
        Files.createDirectories(repoDir);

        List<Bundle> bundles = readManifest(manifest);
        HttpClient client = buildClient();

        System.out.println("Mirroring " + bundles.size() + " bundle(s)");
        System.out.println("  default source: " + defaultBase + "  (EMF core " + release + ")");
        System.out.println("  into: " + repoDir);
        if (includeSources) {
            System.out.println("  including source bundles (-sources.jar) where available");
        }
        System.out.println();

        int count = 0;
        int sources = 0;
        for (Bundle b : bundles) {
            String base = b.sourceBase != null ? b.sourceBase : defaultBase;
            System.out.println("  - " + b.id + " " + b.mavenVersion + "  (osgi " + b.osgiVersion + ")"
                    + (b.sourceBase != null ? "   from " + b.sourceBase : ""));
            String jarName = b.id + "_" + b.osgiVersion + ".jar";
            Path jar = downloadDir.resolve(jarName);
            if (Files.isRegularFile(jar) && isValidJar(jar)) {
                System.out.println("      cached  " + jarName);
            } else {
                String url = base + "/" + jarName;
                System.out.println("      download " + jarName);
                download(client, url, jar);
            }
            install(repoDir, b, jar);
            count++;
            if (includeSources && installSourceIfAvailable(client, base, downloadDir, repoDir, b)) {
                sources++;
            }
        }

        System.out.println();
        System.out.println("Mirrored " + count + " bundle(s)"
                + (includeSources ? " (" + sources + " with sources)" : "") + " into " + repoDir);
        System.out.println("Next: java Verify.java   (offline resolution smoke test)");
    }

    // --- install into the flat-file repo ------------------------------------

    static void install(Path repoDir, Bundle b, Path jar) throws Exception {
        Path dir = repoDir.resolve(GROUP_PATH).resolve(b.id).resolve(b.mavenVersion);
        Files.createDirectories(dir);
        String stem = b.id + "-" + b.mavenVersion;

        Path jarOut = dir.resolve(stem + ".jar");
        Files.copy(jar, jarOut, StandardCopyOption.REPLACE_EXISTING);
        writeChecksums(jarOut);

        Path pomOut = dir.resolve(stem + ".pom");
        writeString(pomOut, pomXml(b));
        writeChecksums(pomOut);

        // Per-artifact metadata — required so Maven can resolve the version
        // ranges the curated POMs use for inter-EMF dependencies.
        Path metaDir = repoDir.resolve(GROUP_PATH).resolve(b.id);
        writeString(metaDir.resolve("maven-metadata-local.xml"), metadataXml(b));

        System.out.println("      install -> " + GROUP_ID + ":" + b.id + ":" + b.mavenVersion);
    }

    /**
     * Downloads a bundle's p2 source bundle ({@code <id>.source_<osgiVersion>.jar}) from the same site and
     * installs it as the Maven sources-classifier artifact ({@code <id>-<mavenVersion>-sources.jar}) beside
     * the main jar, so an IDE can attach sources to the mirrored binary. Not every bundle publishes a source
     * bundle; returns {@code false} (with a note) when there is none, so the run continues.
     */
    static boolean installSourceIfAvailable(HttpClient client, String base, Path downloadDir, Path repoDir,
            Bundle b) throws Exception {
        String srcName = b.id + ".source_" + b.osgiVersion + ".jar";
        Path srcJar = downloadDir.resolve(srcName);
        if (Files.isRegularFile(srcJar) && isValidJar(srcJar)) {
            System.out.println("      cached  " + srcName);
        } else {
            if (!downloadOptional(client, base + "/" + srcName, srcJar)) {
                System.out.println("      (no source bundle published for " + b.id + ")");
                return false;
            }
            System.out.println("      download " + srcName);
        }
        installSource(repoDir, b, srcJar);
        return true;
    }

    static void installSource(Path repoDir, Bundle b, Path srcJar) throws Exception {
        Path dir = repoDir.resolve(GROUP_PATH).resolve(b.id).resolve(b.mavenVersion);
        Files.createDirectories(dir);
        Path out = dir.resolve(b.id + "-" + b.mavenVersion + "-sources.jar");
        Files.copy(srcJar, out, StandardCopyOption.REPLACE_EXISTING);
        writeChecksums(out);
        System.out.println("      install -> " + GROUP_ID + ":" + b.id + ":" + b.mavenVersion + ":sources");
    }

    static void writeChecksums(Path file) throws Exception {
        writeString(Paths.get(file + ".sha1"), hash(file, "SHA-1"));
        writeString(Paths.get(file + ".md5"), hash(file, "MD5"));
    }

    static String pomXml(Bundle b) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<!-- Generated by emf-p2-mirror/Mirror.java — do not edit by hand.\n");
        sb.append("     Mirrors ").append(b.id).append(' ').append(b.mavenVersion)
          .append(" from the Eclipse p2 release repository, shaped as the\n");
        sb.append("     Maven Central artifact ").append(GROUP_ID).append(':').append(b.id).append(':')
          .append(b.mavenVersion).append(". -->\n");
        sb.append("<project xmlns=\"http://maven.apache.org/POM/4.0.0\"\n");
        sb.append("         xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n");
        sb.append("         xsi:schemaLocation=\"http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd\">\n");
        sb.append("  <modelVersion>4.0.0</modelVersion>\n");
        sb.append("  <groupId>").append(GROUP_ID).append("</groupId>\n");
        sb.append("  <artifactId>").append(b.id).append("</artifactId>\n");
        sb.append("  <version>").append(b.mavenVersion).append("</version>\n");
        sb.append("  <packaging>jar</packaging>\n");
        sb.append("  <name>").append(b.id).append("</name>\n");
        sb.append("  <description>Eclipse EMF bundle ").append(b.id)
          .append(", mirrored from a p2 release into a Maven repository.</description>\n");
        List<Dep> deps = depsFor(b.id);
        if (!deps.isEmpty()) {
            sb.append("  <dependencies>\n");
            for (Dep d : deps) {
                sb.append("    <dependency>\n");
                sb.append("      <groupId>").append(d.groupId).append("</groupId>\n");
                sb.append("      <artifactId>").append(d.artifactId).append("</artifactId>\n");
                sb.append("      <version>").append(d.version).append("</version>\n");
                sb.append("      <optional>").append(d.optional).append("</optional>\n");
                sb.append("    </dependency>\n");
            }
            sb.append("  </dependencies>\n");
        }
        sb.append("</project>\n");
        return sb.toString();
    }

    static String metadataXml(Bundle b) {
        String stamp = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(ZoneOffset.UTC).format(Instant.now());
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<metadata>\n"
                + "  <groupId>" + GROUP_ID + "</groupId>\n"
                + "  <artifactId>" + b.id + "</artifactId>\n"
                + "  <versioning>\n"
                + "    <release>" + b.mavenVersion + "</release>\n"
                + "    <versions>\n"
                + "      <version>" + b.mavenVersion + "</version>\n"
                + "    </versions>\n"
                + "    <lastUpdated>" + stamp + "</lastUpdated>\n"
                + "  </versioning>\n"
                + "</metadata>\n";
    }

    /**
     * The dependency graph EMF declares in its own Maven Central POMs. Inter-EMF
     * deps point at the versions this mirror publishes (open upper bound, as
     * Central does); the Platform/JDT deps use the same ranges as Central.
     */
    static List<Dep> depsFor(String id) {
        List<Dep> d = new ArrayList<>();
        switch (id) {
            case "org.eclipse.emf.common":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, true));
                break;
            case "org.eclipse.emf.ecore":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, true));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.common", "[2.45.0,3.0.0)", false));
                d.add(new Dep(PLATFORM, "org.eclipse.core.resources", RESOURCES_RANGE, true));
                break;
            case "org.eclipse.emf.ecore.xmi":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, true));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore", "[2.42.0,3.0.0)", false));
                break;
            case "org.eclipse.emf.ecore.change":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, true));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore", "[2.42.0,3.0.0)", false));
                break;
            case "org.eclipse.emf.codegen":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.common", "[2.45.0,3.0.0)", false));
                d.add(new Dep(PLATFORM, "org.eclipse.core.resources", RESOURCES_RANGE, false));
                d.add(new Dep(JDT, "org.eclipse.jdt.core", JDT_CORE_RANGE, false));
                d.add(new Dep(JDT, "org.eclipse.jdt.launching", JDT_LAUNCHING_RANGE, false));
                d.add(new Dep(PLATFORM, "org.eclipse.debug.core", DEBUG_CORE_RANGE, false));
                d.add(new Dep(PLATFORM, "org.eclipse.text", TEXT_RANGE, false));
                break;
            case "org.eclipse.emf.codegen.ecore":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, false));
                d.add(new Dep(PLATFORM, "org.eclipse.core.resources", RESOURCES_RANGE, false));
                d.add(new Dep(JDT, "org.eclipse.jdt.core", JDT_CORE_RANGE, false));
                d.add(new Dep(JDT, "org.eclipse.jdt.launching", JDT_LAUNCHING_RANGE, false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore", "[2.42.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.codegen", "[2.28.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore.xmi", "[2.40.0,3.0.0)", false));
                d.add(new Dep(PLATFORM, "org.eclipse.text", TEXT_RANGE, false));
                break;

            // --- Group 1: EMF Edit (headless model-editing layer) --------------------
            case "org.eclipse.emf.edit":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, true));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.common", "[2.45.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore", "[2.42.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore.change", "[2.17.0,3.0.0)", false));
                break;
            case "org.eclipse.emf.ecore.edit":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, true));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore", "[2.42.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.edit", "[2.23.0,3.0.0)", false));
                break;
            case "org.eclipse.emf.ecore.change.edit":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, true));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore.change", "[2.17.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore.edit", "[2.15.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.edit", "[2.23.0,3.0.0)", false));
                break;

            // --- Group 2: model importers / converters -------------------------------
            case "org.eclipse.emf.converter":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, false));
                d.add(new Dep(PLATFORM, "org.eclipse.core.resources", RESOURCES_RANGE, false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.codegen.ecore", "[2.46.0,3.0.0)", false));
                break;
            case "org.eclipse.emf.importer":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, false));
                d.add(new Dep(PLATFORM, "org.eclipse.core.resources", RESOURCES_RANGE, false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.converter", "[2.15.0,3.0.0)", false));
                break;
            case "org.eclipse.emf.importer.ecore":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, false));
                d.add(new Dep(PLATFORM, "org.eclipse.core.resources", RESOURCES_RANGE, false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.importer", "[2.14.0,3.0.0)", false));
                break;
            case "org.eclipse.emf.importer.java":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, false));
                d.add(new Dep(PLATFORM, "org.eclipse.core.resources", RESOURCES_RANGE, false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.importer", "[2.14.0,3.0.0)", false));
                d.add(new Dep(JDT, "org.eclipse.jdt.core", JDT_CORE_RANGE, false));
                break;
            case "org.eclipse.emf.mapping.ecore2xml":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, true));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore", "[2.42.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore.xmi", "[2.40.0,3.0.0)", false));
                break;

            // --- Group 4: XSD / XML-Schema interop -----------------------------------
            case "org.eclipse.xsd":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, true));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore", "[2.42.0,3.0.0)", false));
                break;
            case "org.eclipse.xsd.edit":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, true));
                d.add(new Dep(GROUP_ID, "org.eclipse.xsd", "[2.22.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.edit", "[2.23.0,3.0.0)", false));
                break;

            // --- Group 4 (cont.): Ecore<->XSD mapping. mapping is the shared mapping
            // infrastructure; xsd2ecore builds on it plus xsd/xsd.edit (Group 4) and
            // edit/ecore.edit (Group 1) — so uncommenting these also needs Group 1.
            case "org.eclipse.emf.mapping":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, true));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore", "[2.42.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.edit", "[2.23.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore.edit", "[2.15.0,3.0.0)", false));
                break;
            case "org.eclipse.emf.mapping.xsd2ecore":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, true));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore.xmi", "[2.40.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore.edit", "[2.15.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.mapping", "[2.14.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.xsd", "[2.22.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.xsd.edit", "[2.15.0,3.0.0)", false));
                break;

            // --- Group 7: EMF Compare — headless model diff/merge engine -------------
            // Require-Bundle: ecore (reexport) + ecore.xmi; Import-Package: Guava (Central).
            // Genuinely headless — no core.runtime, no UI — so it drops onto the mirrored
            // runtime trio with only Guava added from Central.
            case "org.eclipse.emf.compare":
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore", "[2.42.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore.xmi", "[2.40.0,3.0.0)", false));
                d.add(new Dep(GUAVA, "guava", GUAVA_VERSION, false));
                break;

            // --- Group 5: Validation & transactional integrity -----------------------
            // These reexport EMF Edit (Group 1), so mirroring Group 5 requires Group 1
            // uncommented too. Their Platform deps (core.runtime/resources/... ) resolve
            // from Central. transaction needs validation; workspace needs transaction.
            case "org.eclipse.emf.validation":
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore", "[2.42.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.edit", "[2.23.0,3.0.0)", false));
                d.add(new Dep(PLATFORM, "org.eclipse.core.expressions", EXPRESSIONS_RANGE, false));
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, false));
                d.add(new Dep(PLATFORM, "org.eclipse.core.resources", RESOURCES_RANGE, false));
                break;
            case "org.eclipse.emf.transaction":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.edit", "[2.23.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore.change", "[2.17.0,3.0.0)", false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.validation", "[1.9.1,2.0.0)", false));
                break;
            case "org.eclipse.emf.workspace":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, false));
                d.add(new Dep(PLATFORM, "org.eclipse.core.resources", RESOURCES_RANGE, false));
                d.add(new Dep(PLATFORM, "org.eclipse.core.commands", COMMANDS_RANGE, false));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.transaction", "[1.10.0,2.0.0)", false));
                d.add(new Dep(PLATFORM, "org.eclipse.core.filesystem", FILESYSTEM_RANGE, false));
                break;

            // --- Group 6: EMF Query — declarative model queries ----------------------
            // The core engine only needs ecore; core.runtime is optional (headless-capable,
            // as with ecore). The .ocl companion is intentionally NOT mirrored — it
            // reexports org.eclipse.ocl (the separate MDT OCL runtime), which is outside
            // this mirror's EMF scope.
            case "org.eclipse.emf.query":
                d.add(new Dep(PLATFORM, "org.eclipse.core.runtime", RUNTIME_RANGE, true));
                d.add(new Dep(GROUP_ID, "org.eclipse.emf.ecore", "[2.42.0,3.0.0)", false));
                break;

            default:
                break;
        }
        return d;
    }

    // --- download -----------------------------------------------------------

    static void download(HttpClient client, String url, Path dest) throws Exception {
        Path tmp = Paths.get(dest + ".part");
        Exception last = null;
        long backoffMs = 2000;
        for (int attempt = 1; attempt <= 4; attempt++) {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofMinutes(5)).GET().build();
                HttpResponse<Path> resp = client.send(req, HttpResponse.BodyHandlers.ofFile(
                        tmp, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING));
                if (resp.statusCode() != 200) {
                    throw new IOException("HTTP " + resp.statusCode() + " for " + url);
                }
                if (!isValidJar(tmp)) {
                    throw new IOException("downloaded file is not a valid jar: " + url);
                }
                Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (IOException | InterruptedException e) {
                last = e;
                Files.deleteIfExists(tmp);
                if (attempt < 4) {
                    System.out.println("      retry " + attempt + " after error: " + e.getMessage());
                    Thread.sleep(backoffMs);
                    backoffMs *= 2;
                }
            }
        }
        throw new IOException("failed to download after retries: " + url, last);
    }

    /**
     * Like {@link #download} but for an <em>optional</em> artifact: returns {@code false} instead of failing
     * the run when the server has no such file (HTTP 404) — used for source bundles, which not every bundle
     * publishes. Genuine network errors still retry, then throw.
     */
    static boolean downloadOptional(HttpClient client, String url, Path dest) throws Exception {
        Path tmp = Paths.get(dest + ".part");
        Exception last = null;
        long backoffMs = 2000;
        for (int attempt = 1; attempt <= 4; attempt++) {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofMinutes(5)).GET().build();
                HttpResponse<Path> resp = client.send(req, HttpResponse.BodyHandlers.ofFile(
                        tmp, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING));
                if (resp.statusCode() == 404) {
                    Files.deleteIfExists(tmp);
                    return false; // no source bundle published — skip, don't fail the run
                }
                if (resp.statusCode() != 200) {
                    throw new IOException("HTTP " + resp.statusCode() + " for " + url);
                }
                if (!isValidJar(tmp)) {
                    throw new IOException("downloaded file is not a valid jar: " + url);
                }
                Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING);
                return true;
            } catch (IOException | InterruptedException e) {
                last = e;
                Files.deleteIfExists(tmp);
                if (attempt < 4) {
                    System.out.println("      retry " + attempt + " after error: " + e.getMessage());
                    Thread.sleep(backoffMs);
                    backoffMs *= 2;
                }
            }
        }
        throw new IOException("failed to download after retries: " + url, last);
    }

    static HttpClient buildClient() {
        ProxySelector selector = proxyFromEnv();
        if (selector == null) {
            selector = ProxySelector.getDefault(); // honours -Dhttps.proxyHost system properties
        }
        return HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .proxy(selector)
                .build();
    }

    /**
     * Builds a ProxySelector from {@code HTTPS_PROXY}/{@code HTTP_PROXY}/{@code NO_PROXY}
     * environment variables (curl-style), which {@code HttpClient} does not read on
     * its own. Returns {@code null} when none are set, so the caller can fall back
     * to the JVM's system-property proxy configuration.
     */
    static ProxySelector proxyFromEnv() {
        String https = firstNonEmpty(System.getenv("HTTPS_PROXY"), System.getenv("https_proxy"));
        String http = firstNonEmpty(System.getenv("HTTP_PROXY"), System.getenv("http_proxy"));
        if (https == null && http == null) {
            return null;
        }
        List<String> noProxy = new ArrayList<>();
        String np = firstNonEmpty(System.getenv("NO_PROXY"), System.getenv("no_proxy"));
        if (np != null) {
            for (String s : np.split(",")) {
                String t = s.trim();
                if (!t.isEmpty()) noProxy.add(t.startsWith(".") ? t.substring(1) : t);
            }
        }
        return new ProxySelector() {
            @Override public List<Proxy> select(URI uri) {
                String host = uri.getHost();
                if (host != null) {
                    for (String n : noProxy) {
                        if (host.equals(n) || host.endsWith("." + n)) return List.of(Proxy.NO_PROXY);
                    }
                }
                String spec = "https".equalsIgnoreCase(uri.getScheme())
                        ? (https != null ? https : http) : (http != null ? http : https);
                if (spec == null) return List.of(Proxy.NO_PROXY);
                URI p = URI.create(spec.contains("://") ? spec : "http://" + spec);
                int port = p.getPort() != -1 ? p.getPort() : ("https".equalsIgnoreCase(p.getScheme()) ? 443 : 80);
                return List.of(new Proxy(Proxy.Type.HTTP, new InetSocketAddress(p.getHost(), port)));
            }
            @Override public void connectFailed(URI uri, SocketAddress sa, IOException e) { /* ignore */ }
        };
    }

    // --- helpers ------------------------------------------------------------

    static boolean isValidJar(Path p) {
        try (ZipFile zf = new ZipFile(p.toFile())) {
            return zf.size() > 0;
        } catch (IOException e) {
            return false;
        }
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

    static void writeString(Path path, String content) throws IOException {
        Files.createDirectories(path.getParent());
        Files.write(path, content.getBytes(StandardCharsets.UTF_8));
    }

    static List<Bundle> readManifest(Path manifest) throws IOException {
        List<Bundle> out = new ArrayList<>();
        for (String line : Files.readAllLines(manifest, StandardCharsets.UTF_8)) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) continue;
            String[] f = t.split("\\s+");
            if (f.length < 3) fail("malformed manifest line: " + line);
            String sourceBase = f.length >= 4 ? f[3] : null; // optional per-bundle p2 plugins/ URL
            out.add(new Bundle(f[0], f[1], f[2], sourceBase));
        }
        if (out.isEmpty()) fail("no bundles found in manifest");
        return out;
    }

    /** Locate the module dir: MIRROR_HOME, else CWD or ./emf-p2-mirror if it holds bundles.tsv. */
    static Path resolveHome() {
        String env = System.getenv("MIRROR_HOME");
        if (env != null && !env.isEmpty()) return Paths.get(env).toAbsolutePath();
        Path cwd = Paths.get("").toAbsolutePath();
        if (Files.isRegularFile(cwd.resolve("bundles.tsv"))) return cwd;
        Path sub = cwd.resolve("emf-p2-mirror");
        if (Files.isRegularFile(sub.resolve("bundles.tsv"))) return sub;
        fail("cannot find bundles.tsv; run from the emf-p2-mirror directory or set MIRROR_HOME");
        return cwd; // unreachable
    }

    static String env(String name, String def) {
        String v = System.getenv(name);
        return (v == null || v.isEmpty()) ? def : v;
    }

    static Path pathEnv(String name, Path def) {
        String v = System.getenv(name);
        return (v == null || v.isEmpty()) ? def : Paths.get(v).toAbsolutePath();
    }

    static String firstNonEmpty(String a, String b) {
        if (a != null && !a.isEmpty()) return a;
        if (b != null && !b.isEmpty()) return b;
        return null;
    }

    static String requireValue(String[] args, int index, String option) {
        if (index >= args.length) {
            fail(option + " requires a value");
        }
        return args[index];
    }

    static void fail(String msg) {
        System.err.println("ERROR: " + msg);
        System.exit(1);
    }

    static void printUsage() {
        System.out.println("Usage: java Mirror.java [--release <version>] [--manifest <file>] [--sources]");
        System.out.println();
        System.out.println("  --release <version>  EMF p2 release for the default source URL (default: 2.46.0),");
        System.out.println("                       e.g. --release 2.43.0; overrides the P2_RELEASE env var");
        System.out.println("  --manifest <file>  bundle TSV to read (default: bundles.tsv in the module dir);");
        System.out.println("                     absolute, or relative to the current directory");
        System.out.println("  --sources          also mirror each bundle's source bundle as a -sources.jar");
        System.out.println("                     classifier artifact, where the p2 site publishes one");
        System.out.println("  --help, -h         show this help");
        System.out.println();
        System.out.println("Other configuration is via environment variables: P2_RELEASE, P2_BASE, REPO_DIR,");
        System.out.println("DOWNLOAD_DIR, MIRROR_HOME, HTTPS_PROXY/HTTP_PROXY/NO_PROXY.");
    }
}
