import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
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
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;

import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;

/**
 * BundlesTsvBuilder — read an Eclipse <b>p2</b> repository's metadata and produce the exact bundle
 * versions for a {@code bundles.tsv} targeting a given Eclipse / EMF release, so the pinned set can be
 * re-based onto a new train (e.g. 2025-09 / 4.37) without hand-reading {@code artifacts.jar}.
 *
 * <p>Companion to {@link Mirror}: same zero-dependency, source-launch style (JDK 11+), so
 * <pre>{@code   java BundlesTsvBuilder.java [options]   (from the emf-p2-mirror directory)}</pre>
 * The hard part of a {@code bundles.tsv} row is the exact OSGi version with its {@code .v<qualifier>}
 * timestamp; that lives in the repo's {@code content.jar}. This tool fetches it, follows a composite
 * repo's {@code compositeContent.jar} to its children, keeps every unit that provides an
 * {@code osgi.bundle} artifact, and reports each bundle's exact version.
 *
 * <h2>Modes</h2>
 * <ul>
 *   <li><b>repin</b> (default) — read an existing {@code bundles.tsv} and re-emit it with each row's
 *       versions updated to the target repo, <i>preserving all comments, grouping, and structure</i>.
 *       Only rows served from the target repo are touched; a row pinned to a different satellite site
 *       (its own 4th-column URL) is left as-is and reported, so you re-run once per site. Output goes to
 *       stdout (redirect it); a change report goes to stderr. Never overwrites the file in place.</li>
 *   <li><b>{@code --list}</b> — emit fresh rows for every discovered bundle matching {@code --allow}
 *       (minus source/test/doc by default), for building a new pinned set from scratch.</li>
 *   <li><b>{@code --self-test}</b> — offline assertions over an embedded fake repo (no network).</li>
 * </ul>
 *
 * <h2>Options</h2>
 * <ul>
 *   <li>{@code --repo <url>} — source p2 repo (default {@code https://download.eclipse.org/releases/2025-09/}).</li>
 *   <li>{@code --emf-release <x.y.z>} — shortcut for EMF's own simple release site
 *       {@code https://download.eclipse.org/modeling/emf/emf/builds/release/<x.y.z>/}.</li>
 *   <li>{@code --repin <path>} — the bundles.tsv to re-base (default: {@code bundles.tsv} beside this tool).</li>
 *   <li>{@code --allow <csv>} — id prefixes for {@code --list} (default {@code org.eclipse.emf.,org.eclipse.xsd}).</li>
 *   <li>{@code --include-extras} — in {@code --list}, also include {@code .source}/{@code .tests}/{@code .doc}/UI bundles.</li>
 *   <li>{@code -o}, {@code --output <file>} — write the output to a file instead of stdout (the report stays on stderr).</li>
 * </ul>
 */
public class BundlesTsvBuilder {

    static final String DEFAULT_REPO = "https://download.eclipse.org/releases/2025-09/";
    static final String[] DEFAULT_ALLOW = {"org.eclipse.emf.", "org.eclipse.xsd"};
    // Non-runtime bundle suffixes excluded from --list by default (still discoverable with --include-extras).
    static final String[] EXTRA_SUFFIXES = {".source", ".tests", ".test", ".doc", ".ui", ".editor", ".examples",
            ".example"};
    static final int MAX_DEPTH = 12;

    /** A discovered bundle: its exact OSGi version, the p2 repo base that provides it, and its requirements. */
    static final class Unit {
        final String id;
        final String version;
        final String base; // the (child) repo base URL this unit came from
        final List<Req> requires;

        Unit(String id, String version, String base, List<Req> requires) {
            this.id = id;
            this.version = version;
            this.base = base;
            this.requires = requires;
        }
    }

    /** One p2 {@code <required>} of a unit — a Require-Bundle ({@code osgi.bundle}) or Import-Package ({@code java.package}). */
    static final class Req {
        final String namespace;
        final String name;
        final boolean optional;

        Req(String namespace, String name, boolean optional) {
            this.namespace = namespace;
            this.name = name;
            this.optional = optional;
        }
    }

    // --- dependency policy (mirrors Mirror.java's constants, so the emitted code drops straight in) ---
    // Platform / JDT bundle -> the Mirror.java range-constant NAME used for it (emitted verbatim, unquoted).
    static final Map<String, String> PLATFORM_RANGE = platformRanges();
    static final Map<String, String> JDT_RANGE = jdtRanges();

    private static Map<String, String> platformRanges() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("org.eclipse.core.runtime", "RUNTIME_RANGE");
        m.put("org.eclipse.core.resources", "RESOURCES_RANGE");
        m.put("org.eclipse.core.expressions", "EXPRESSIONS_RANGE");
        m.put("org.eclipse.core.commands", "COMMANDS_RANGE");
        m.put("org.eclipse.core.filesystem", "FILESYSTEM_RANGE");
        m.put("org.eclipse.text", "TEXT_RANGE");
        m.put("org.eclipse.debug.core", "DEBUG_CORE_RANGE");
        return m;
    }

    private static Map<String, String> jdtRanges() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("org.eclipse.jdt.core", "JDT_CORE_RANGE");
        m.put("org.eclipse.jdt.launching", "JDT_LAUNCHING_RANGE");
        return m;
    }

    /** Fetches bytes for a URL. Implementations: real HTTP, or an in-memory map for the self-test. */
    interface Fetcher {
        byte[] get(String url) throws IOException;
    }

    /** A 404 / absent resource — distinct so the reader can fall back (jar → xml, composite → simple). */
    static final class NotFound extends IOException {
        NotFound(String message) {
            super(message);
        }
    }

    public static void main(String[] args) throws Exception {
        String repo = null;
        String repinPath = null;
        String outputPath = null;
        boolean list = false;
        boolean emitDeps = false;
        boolean includeExtras = false;
        List<String> allow = new ArrayList<>();

        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            switch (a) {
                case "--self-test":
                    selfTest();
                    return;
                case "--repo":
                    repo = requireValue(args, ++i, a);
                    break;
                case "--emf-release":
                    repo = "https://download.eclipse.org/modeling/emf/emf/builds/release/"
                            + requireValue(args, ++i, a) + "/";
                    break;
                case "--repin":
                    repinPath = requireValue(args, ++i, a);
                    break;
                case "--list":
                    list = true;
                    break;
                case "--emit-deps":
                    emitDeps = true;
                    break;
                case "--allow":
                    for (String p : requireValue(args, ++i, a).split(",")) {
                        if (!p.trim().isEmpty()) allow.add(p.trim());
                    }
                    break;
                case "--include-extras":
                    includeExtras = true;
                    break;
                case "-o":
                case "--output":
                    outputPath = requireValue(args, ++i, a);
                    break;
                case "--help":
                case "-h":
                    printUsage();
                    return;
                default:
                    fail("unknown argument: " + a + "  (try --help)");
            }
        }
        if (allow.isEmpty()) {
            for (String p : DEFAULT_ALLOW) allow.add(p);
        }
        String base = ensureSlash(repo != null ? repo : DEFAULT_REPO);

        Fetcher fetcher = new HttpFetcher(buildClient());
        System.err.println("Reading p2 metadata from " + base);
        Map<String, Unit> units = readRepo(base, fetcher);
        System.err.println("Discovered " + units.size() + " bundle(s) in the repository.");

        // -o writes the mode's output to a file instead of stdout; the report always stays on stderr.
        boolean toFile = outputPath != null;
        java.io.PrintStream sink = toFile
                ? new java.io.PrintStream(Files.newOutputStream(Paths.get(outputPath)), true, "UTF-8")
                : System.out;
        try {
            if (emitDeps) {
                doEmitDeps(resolveTsv(repinPath), units, base, sink);
            } else if (list) {
                doList(units, allow, includeExtras, base, sink);
            } else {
                doRepin(resolveTsv(repinPath), units, base, sink);
            }
        } finally {
            if (toFile) {
                sink.close();
            }
        }
        if (toFile) {
            System.err.println("Wrote output to " + Paths.get(outputPath).toAbsolutePath());
        }
    }

    // --- repin mode: re-emit an existing bundles.tsv with updated versions ----------------------

    static void doRepin(Path tsv, Map<String, Unit> units, String repoBase, java.io.PrintStream sink)
            throws IOException {
        if (!Files.isRegularFile(tsv)) {
            fail("no bundles.tsv to repin at " + tsv + " (pass --repin <path>, or use --list to build a new set)");
        }
        int updated = 0, unchanged = 0, missing = 0, skipped = 0;
        StringBuilder out = new StringBuilder();
        for (String line : Files.readAllLines(tsv, StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                out.append(line).append('\n'); // preserve comments, headers, blank lines verbatim
                continue;
            }
            String[] f = trimmed.split("\\s+");
            if (f.length < 3) {
                out.append(line).append('\n');
                System.err.println("  ?? malformed row kept verbatim: " + trimmed);
                continue;
            }
            String id = f[0], osgi = f[1], maven = f[2];
            String sourceBase = f.length >= 4 ? f[3] : null;

            // A row pinned to its own satellite site is not served by this repo — leave it, re-run per site.
            if (sourceBase != null && !ensureSlash(stripPlugins(sourceBase)).startsWith(repoBase)) {
                out.append(line).append('\n');
                System.err.println("  -> skip (satellite on its own site) " + id + " " + maven);
                skipped++;
                continue;
            }
            Unit u = units.get(id);
            if (u == null) {
                out.append(line).append('\n');
                System.err.println("  !! NOT FOUND in repo, kept verbatim: " + id + " " + maven);
                missing++;
                continue;
            }
            String newMaven = mavenVersion(u.version);
            if (u.version.equals(osgi)) {
                out.append(line).append('\n'); // no version change: keep the original (and its alignment)
                unchanged++;
                continue;
            }
            StringBuilder row = new StringBuilder();
            row.append(id).append('\t').append(u.version).append('\t').append(newMaven);
            if (sourceBase != null) row.append('\t').append(sourceBase);
            out.append(row).append('\n');
            System.err.println("  ~~ " + id + ": " + osgi + " -> " + u.version + "  (maven " + maven + " -> "
                    + newMaven + ")");
            updated++;
        }
        sink.print(out);
        System.err.println();
        System.err.println("Repin summary: " + updated + " updated, " + unchanged + " unchanged, " + missing
                + " not-found, " + skipped + " satellite-skipped.");
        if (missing > 0) {
            System.err.println("Not-found rows were kept verbatim -- they may have a new id, been dropped, or live "
                    + "on a different site (repin those with --repo <that site>).");
        }
    }

    // --- list mode: dump every matching discovered bundle as fresh rows -------------------------

    static void doList(Map<String, Unit> units, List<String> allow, boolean includeExtras, String repoBase,
            java.io.PrintStream sink) {
        TreeMap<String, Unit> sorted = new TreeMap<>(units);
        int emitted = 0;
        sink.println("# Discovered from " + repoBase);
        sink.println("# bundleId\tosgiVersion\tmavenVersion\t[sourceBase]");
        for (Unit u : sorted.values()) {
            if (!matchesAllow(u.id, allow) || (!includeExtras && isExtra(u.id))) {
                continue;
            }
            StringBuilder row = new StringBuilder();
            row.append(u.id).append('\t').append(u.version).append('\t').append(mavenVersion(u.version));
            // Emit the providing child's plugins/ base when it differs from the queried repo (composite children),
            // so Mirror can fetch it via the 4th column.
            if (!ensureSlash(u.base).equals(repoBase)) {
                row.append('\t').append(ensureSlash(u.base)).append("plugins");
            }
            sink.println(row);
            emitted++;
        }
        System.err.println("Listed " + emitted + " bundle(s) matching " + allow
                + (includeExtras ? "" : " (source/test/doc/UI excluded; --include-extras to keep them)"));
    }

    // --- emit-deps mode: regenerate Mirror.depsFor(...) cases from the repo's <requires> ---------

    /** An emitted dependency line: {@code new Dep(<groupToken>, "<artifact>", <rangeExpr>, <optional>)}. */
    static final class EmittedDep {
        final int groupOrder;      // for a stable sort: EMF(0) < PLATFORM(1) < JDT(2) < GUAVA(3)
        final String groupToken;   // GROUP_ID / PLATFORM / JDT / GUAVA (a Mirror.java constant)
        final String artifact;
        final String rangeExpr;    // a quoted "[x,3.0.0)" for EMF, or a bare constant name for the rest
        final boolean optional;

        EmittedDep(int groupOrder, String groupToken, String artifact, String rangeExpr, boolean optional) {
            this.groupOrder = groupOrder;
            this.groupToken = groupToken;
            this.artifact = artifact;
            this.rangeExpr = rangeExpr;
            this.optional = optional;
        }
    }

    static void doEmitDeps(Path tsv, Map<String, Unit> units, String repoBase, java.io.PrintStream sink)
            throws IOException {
        if (!Files.isRegularFile(tsv)) {
            fail("no bundles.tsv at " + tsv + " to derive dependencies for (pass --repin <path>)");
        }
        Map<String, String> mirrored = readTsvMavenVersions(tsv); // id -> mavenVersion, in file order

        sink.println("// depsFor(...) cases generated by BundlesTsvBuilder --emit-deps from");
        sink.println("//   " + repoBase);
        sink.println("// EMF->EMF ranges use the mirrored maven version from bundles.tsv; Platform/JDT ranges and");
        sink.println("// optionality come from the p2 <requires>. Paste these cases into Mirror.depsFor, replacing");
        sink.println("// the corresponding ones. Rows on a different satellite site are reported and left for a");
        sink.println("// per-site run (they are not in this repo).");
        sink.println();

        int emitted = 0, missing = 0;
        for (Map.Entry<String, String> e : mirrored.entrySet()) {
            String id = e.getKey();
            Unit unit = units.get(id);
            if (unit == null) {
                System.err.println("  !! not in repo (satellite on its own site?), case left for a per-site run: " + id);
                missing++;
                continue;
            }
            List<EmittedDep> deps = derivedeps(unit, mirrored);
            sink.println("            case \"" + id + "\":");
            for (EmittedDep d : deps) {
                sink.println("                d.add(new Dep(" + d.groupToken + ", \"" + d.artifact + "\", "
                        + d.rangeExpr + ", " + d.optional + "));");
            }
            sink.println("                break;");
            emitted++;
        }
        System.err.println();
        System.err.println("emit-deps summary: " + emitted + " case(s) generated, " + missing + " not-in-repo.");
    }

    /** Maps a unit's p2 {@code <requires>} to the curated Maven dependency lines, applying the mirror's policy. */
    static List<EmittedDep> derivedeps(Unit unit, Map<String, String> mirrored) {
        Map<String, EmittedDep> byKey = new LinkedHashMap<>(); // dedup by group+artifact
        boolean needsGuava = false;
        for (Req r : unit.requires) {
            if ("osgi.bundle".equals(r.namespace)) {
                if (mirrored.containsKey(r.name)) {
                    put(byKey, new EmittedDep(0, "GROUP_ID", r.name,
                            "\"[" + mirrored.get(r.name) + ",3.0.0)\"", r.optional));
                } else if (PLATFORM_RANGE.containsKey(r.name)) {
                    put(byKey, new EmittedDep(1, "PLATFORM", r.name, PLATFORM_RANGE.get(r.name), r.optional));
                } else if (JDT_RANGE.containsKey(r.name)) {
                    put(byKey, new EmittedDep(2, "JDT", r.name, JDT_RANGE.get(r.name), r.optional));
                }
                // other osgi.bundle requires (osgi, equinox, ...) are intentionally not mirrored here
            } else if ("java.package".equals(r.namespace) && r.name.startsWith("com.google.common")) {
                needsGuava = true;
            }
        }
        List<EmittedDep> deps = new ArrayList<>(byKey.values());
        if (needsGuava) {
            deps.add(new EmittedDep(3, "GUAVA", "guava", "GUAVA_VERSION", false));
        }
        deps.sort((a, b) -> a.groupOrder != b.groupOrder ? Integer.compare(a.groupOrder, b.groupOrder)
                : a.artifact.compareTo(b.artifact));
        return deps;
    }

    private static void put(Map<String, EmittedDep> byKey, EmittedDep dep) {
        byKey.putIfAbsent(dep.groupToken + ":" + dep.artifact, dep);
    }

    /** Reads {@code bundleId -> mavenVersion} from a bundles.tsv, in file order, ignoring comments/blank lines. */
    static Map<String, String> readTsvMavenVersions(Path tsv) throws IOException {
        Map<String, String> out = new LinkedHashMap<>();
        for (String line : Files.readAllLines(tsv, StandardCharsets.UTF_8)) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) {
                continue;
            }
            String[] f = t.split("\\s+");
            if (f.length >= 3) {
                out.put(f[0], f[2]);
            }
        }
        return out;
    }

    // --- p2 repo reading (simple + composite) ---------------------------------------------------

    static Map<String, Unit> readRepo(String base, Fetcher fetcher) throws IOException {
        Map<String, Unit> out = new LinkedHashMap<>();
        readRepo(ensureSlash(base), fetcher, out, new HashSet<>(), 0);
        return out;
    }

    private static void readRepo(String base, Fetcher fetcher, Map<String, Unit> out, Set<String> visited, int depth)
            throws IOException {
        base = ensureSlash(base);
        if (!visited.add(base)) {
            return; // guard against composite cycles
        }
        if (depth > MAX_DEPTH) {
            throw new IOException("composite nesting too deep (>" + MAX_DEPTH + ") at " + base);
        }
        byte[] composite = fetchMeta(fetcher, base, "compositeContent");
        if (composite != null) {
            for (String child : parseComposite(composite, base)) {
                readRepo(child, fetcher, out, visited, depth + 1);
            }
            return;
        }
        byte[] content = fetchMeta(fetcher, base, "content");
        if (content == null) {
            throw new IOException("no content.jar/content.xml or compositeContent.* at " + base);
        }
        parseContent(content, base, out);
    }

    /** Fetches {@code <base><name>.jar} (unzipping the single xml entry) or {@code <base><name>.xml}; null if neither. */
    static byte[] fetchMeta(Fetcher fetcher, String base, String name) throws IOException {
        try {
            return unzipSingleXml(fetcher.get(base + name + ".jar"));
        } catch (NotFound ignored) {
            // fall through to the uncompressed form
        }
        try {
            return fetcher.get(base + name + ".xml");
        } catch (NotFound ignored) {
            return null;
        }
    }

    /** A p2 {@code content.xml} handler: a unit is a bundle iff it provides an {@code osgi.bundle} artifact. */
    static void parseContent(byte[] xml, String base, Map<String, Unit> out) throws IOException {
        DefaultHandler handler = new DefaultHandler() {
            String unitId;
            String unitVersion;
            boolean isBundle;
            List<Req> reqs = new ArrayList<>();

            @Override
            public void startElement(String uri, String local, String name, Attributes at) {
                if ("unit".equals(name)) {
                    unitId = at.getValue("id");
                    unitVersion = at.getValue("version");
                    isBundle = false;
                    reqs = new ArrayList<>();
                } else if ("artifact".equals(name) && "osgi.bundle".equals(at.getValue("classifier"))) {
                    isBundle = true;
                } else if ("required".equals(name) && unitId != null) {
                    String ns = at.getValue("namespace");
                    String reqName = at.getValue("name");
                    if (ns != null && reqName != null) {
                        reqs.add(new Req(ns, reqName, "true".equals(at.getValue("optional"))));
                    }
                }
            }

            @Override
            public void endElement(String uri, String local, String name) {
                if ("unit".equals(name) && isBundle && unitId != null && unitVersion != null) {
                    Unit existing = out.get(unitId);
                    if (existing == null || compareOsgi(unitVersion, existing.version) > 0) {
                        out.put(unitId, new Unit(unitId, unitVersion, base, reqs));
                    }
                    unitId = null;
                    unitVersion = null;
                    isBundle = false;
                    reqs = new ArrayList<>();
                }
            }
        };
        parseXml(xml, handler);
    }

    /** Resolves a composite repo's child locations (relative or absolute) against {@code base}. */
    static List<String> parseComposite(byte[] xml, String base) throws IOException {
        List<String> children = new ArrayList<>();
        DefaultHandler handler = new DefaultHandler() {
            @Override
            public void startElement(String uri, String local, String name, Attributes at) {
                if ("child".equals(name)) {
                    String loc = at.getValue("location");
                    if (loc != null && !loc.isEmpty()) {
                        children.add(URI.create(base).resolve(loc).toString());
                    }
                }
            }
        };
        parseXml(xml, handler);
        return children;
    }

    static void parseXml(byte[] xml, DefaultHandler handler) throws IOException {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(false);
            trySetFeature(factory, "http://javax.xml.XMLConstants/feature/secure-processing", true);
            trySetFeature(factory, "http://apache.org/xml/features/disallow-doctype-decl", true);
            trySetFeature(factory, "http://xml.org/sax/features/external-general-entities", false);
            trySetFeature(factory, "http://xml.org/sax/features/external-parameter-entities", false);
            SAXParser parser = factory.newSAXParser();
            parser.parse(new ByteArrayInputStream(xml), handler);
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("failed to parse p2 metadata: " + e.getMessage(), e);
        }
    }

    private static void trySetFeature(SAXParserFactory factory, String feature, boolean value) {
        try {
            factory.setFeature(feature, value);
        } catch (Exception ignored) {
            // best-effort hardening; not all parsers support every feature
        }
    }

    /** Extracts the first {@code .xml} entry from a p2 metadata jar (content.jar / compositeContent.jar). */
    static byte[] unzipSingleXml(byte[] jar) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(jar))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.getName().endsWith(".xml")) {
                    return readAll(zip);
                }
            }
        }
        throw new IOException("p2 metadata jar contained no .xml entry");
    }

    // --- version helpers ------------------------------------------------------------------------

    /** The 3-part Maven version for an OSGi version — {@code major.minor.micro}, qualifier stripped. */
    static String mavenVersion(String osgi) {
        String[] p = osgi.split("\\.");
        int major = p.length > 0 ? parseIntOrZero(p[0]) : 0;
        int minor = p.length > 1 ? parseIntOrZero(p[1]) : 0;
        int micro = p.length > 2 ? parseIntOrZero(p[2]) : 0;
        return major + "." + minor + "." + micro;
    }

    /** OSGi version ordering: numeric on major/minor/micro, then lexical on the qualifier. */
    static int compareOsgi(String a, String b) {
        String[] pa = a.split("\\.", 4);
        String[] pb = b.split("\\.", 4);
        for (int i = 0; i < 3; i++) {
            int va = i < pa.length ? parseIntOrZero(pa[i]) : 0;
            int vb = i < pb.length ? parseIntOrZero(pb[i]) : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        String qa = pa.length > 3 ? pa[3] : "";
        String qb = pb.length > 3 ? pb[3] : "";
        return qa.compareTo(qb);
    }

    private static int parseIntOrZero(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // --- small utilities ------------------------------------------------------------------------

    static boolean matchesAllow(String id, List<String> allow) {
        for (String prefix : allow) {
            if (id.startsWith(prefix)) return true;
        }
        return false;
    }

    static boolean isExtra(String id) {
        for (String suffix : EXTRA_SUFFIXES) {
            if (id.endsWith(suffix)) return true;
        }
        return false;
    }

    static String ensureSlash(String url) {
        return url.endsWith("/") ? url : url + "/";
    }

    /** Trims a trailing {@code plugins} / {@code plugins/} segment so a 4th-column URL compares as a repo base. */
    static String stripPlugins(String url) {
        String u = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
        if (u.endsWith("/plugins")) {
            return u.substring(0, u.length() - "plugins".length());
        }
        return url;
    }

    static Path resolveTsv(String repinPath) {
        if (repinPath != null) {
            return Paths.get(repinPath).toAbsolutePath();
        }
        String home = System.getenv("MIRROR_HOME");
        Path dir = (home != null && !home.isEmpty()) ? Paths.get(home) : Paths.get("");
        Path here = dir.toAbsolutePath().resolve("bundles.tsv");
        if (Files.isRegularFile(here)) return here;
        Path sub = dir.toAbsolutePath().resolve("emf-p2-mirror").resolve("bundles.tsv");
        return Files.isRegularFile(sub) ? sub : here;
    }

    static byte[] readAll(java.io.InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    static String requireValue(String[] args, int index, String option) {
        if (index >= args.length) {
            fail(option + " requires a value");
        }
        return args[index];
    }

    static void printUsage() {
        System.out.println("Usage: java BundlesTsvBuilder.java [--repo <url> | --emf-release <x.y.z>]");
        System.out.println("                                  [--repin <bundles.tsv> | --list [--allow <csv>]");
        System.out.println("                                  [--include-extras]] > bundles-new.tsv");
        System.out.println();
        System.out.println("  --repo           source p2 repo (default: " + DEFAULT_REPO + ")");
        System.out.println("  --emf-release    shortcut for EMF's own simple release site for version x.y.z");
        System.out.println("  --repin <path>   re-emit an existing bundles.tsv with updated versions (default mode)");
        System.out.println("  --emit-deps      generate Mirror.depsFor(...) cases from the repo's <requires> for the");
        System.out.println("                   mirrored set (reads bundles.tsv for versions; paste over the matching cases)");
        System.out.println("  --list           emit fresh rows for every discovered bundle matching --allow");
        System.out.println("  --allow <csv>    id prefixes for --list (default: org.eclipse.emf.,org.eclipse.xsd)");
        System.out.println("  --include-extras keep .source/.tests/.doc/UI bundles in --list output");
        System.out.println("  -o, --output <f> write the output to a file instead of stdout");
        System.out.println("  --self-test      run offline assertions (no network)");
        System.out.println();
        System.out.println("Output goes to stdout (redirect it) or -o <file>; the change report goes to stderr.");
    }

    static void fail(String message) {
        System.err.println("ERROR: " + message);
        System.exit(1);
    }

    // --- HTTP (proxy-aware, mirroring Mirror.java) ----------------------------------------------

    static final class HttpFetcher implements Fetcher {
        final HttpClient client;

        HttpFetcher(HttpClient client) {
            this.client = client;
        }

        @Override
        public byte[] get(String url) throws IOException {
            IOException last = null;
            long backoff = 2000;
            for (int attempt = 1; attempt <= 4; attempt++) {
                try {
                    HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                            .timeout(Duration.ofMinutes(5)).GET().build();
                    HttpResponse<byte[]> resp = client.send(req, HttpResponse.BodyHandlers.ofByteArray());
                    if (resp.statusCode() == 404) {
                        throw new NotFound(url);
                    }
                    if (resp.statusCode() != 200) {
                        throw new IOException("HTTP " + resp.statusCode() + " for " + url);
                    }
                    return resp.body();
                } catch (NotFound e) {
                    throw e;
                } catch (IOException | InterruptedException e) {
                    last = (e instanceof IOException) ? (IOException) e : new IOException(e);
                    if (attempt < 4) {
                        System.err.println("  retry " + attempt + " after error: " + e.getMessage());
                        try {
                            Thread.sleep(backoff);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                        }
                        backoff *= 2;
                    }
                }
            }
            throw new IOException("failed to fetch after retries: " + url, last);
        }
    }

    static HttpClient buildClient() {
        ProxySelector selector = proxyFromEnv();
        if (selector == null) {
            selector = ProxySelector.getDefault();
        }
        return HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .proxy(selector)
                .build();
    }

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
        final String fhttps = https, fhttp = http;
        return new ProxySelector() {
            @Override
            public List<Proxy> select(URI uri) {
                String host = uri.getHost();
                if (host != null) {
                    for (String n : noProxy) {
                        if (host.equals(n) || host.endsWith("." + n)) return List.of(Proxy.NO_PROXY);
                    }
                }
                String spec = "https".equalsIgnoreCase(uri.getScheme())
                        ? (fhttps != null ? fhttps : fhttp) : (fhttp != null ? fhttp : fhttps);
                if (spec == null) return List.of(Proxy.NO_PROXY);
                URI p = URI.create(spec.contains("://") ? spec : "http://" + spec);
                int port = p.getPort() != -1 ? p.getPort() : ("https".equalsIgnoreCase(p.getScheme()) ? 443 : 80);
                return List.of(new Proxy(Proxy.Type.HTTP, new InetSocketAddress(p.getHost(), port)));
            }

            @Override
            public void connectFailed(URI uri, SocketAddress sa, IOException e) {
                // ignore
            }
        };
    }

    static String firstNonEmpty(String a, String b) {
        if (a != null && !a.isEmpty()) return a;
        if (b != null && !b.isEmpty()) return b;
        return null;
    }

    // --- self-test (offline) --------------------------------------------------------------------

    static void selfTest() throws Exception {
        int failures = 0;

        // Version helpers.
        failures += check("mavenVersion strips qualifier",
                "2.42.0".equals(mavenVersion("2.42.0.v20251210-1145")));
        failures += check("mavenVersion of plain 3-part", "1.9.1".equals(mavenVersion("1.9.1")));
        failures += check("compareOsgi numeric micro", compareOsgi("2.42.0.a", "2.9.0.z") > 0);
        failures += check("compareOsgi qualifier lexical", compareOsgi("2.42.0.v2", "2.42.0.v1") > 0);
        failures += check("compareOsgi equal", compareOsgi("2.42.0.v1", "2.42.0.v1") == 0);

        // A composite repo (root) with two children: one served as content.jar (zipped), one as content.xml (raw).
        String root = "https://example.test/releases/x/";
        String childA = "https://example.test/releases/x/childA/";
        String childB = "https://example.test/releases/x/childB/";
        Map<String, byte[]> served = new LinkedHashMap<>();
        served.put(root + "compositeContent.jar", zip("compositeContent.xml",
                "<repository><children size='2'>"
                        + "<child location='childA/'/><child location='childB/'/>"
                        + "</children></repository>"));
        // childA: content.jar (zipped). ecore appears twice — keep the higher version.
        served.put(childA + "content.jar", zip("content.xml",
                "<units>"
                        + unit("org.eclipse.emf.ecore", "2.41.0.vOLD", true)
                        + unit("org.eclipse.emf.ecore", "2.42.0.v20251210-1145", true)
                        + unit("org.eclipse.emf.ecore.source", "2.42.0.v20251210-1145", true)
                        + unit("org.eclipse.emf.feature.group", "1.0.0", false) // a feature: no osgi.bundle artifact
                        + "</units>"));
        // childB: content.xml (raw). ecore.xmi + compare carry <requires> to exercise --emit-deps.
        served.put(childB + "content.xml",
                ("<units>"
                        + unit("org.eclipse.emf.common", "2.45.0.v20260311-1301", true)
                        + unit("org.eclipse.xsd", "2.22.0.v20260311-1301", true)
                        + unitReq("org.eclipse.emf.ecore.xmi", "2.39.0.v20250414-1351",
                                "<requires size='2'>"
                                        + "<required namespace='osgi.bundle' name='org.eclipse.emf.ecore' range='[2.40.0,3.0.0)'/>"
                                        + "<required namespace='osgi.bundle' name='org.eclipse.core.runtime' range='0.0.0' optional='true'/>"
                                        + "</requires>")
                        + unitReq("org.eclipse.emf.compare", "3.5.3.202508281322",
                                "<requires size='2'>"
                                        + "<required namespace='osgi.bundle' name='org.eclipse.emf.ecore' range='[2.40.0,3.0.0)'/>"
                                        + "<required namespace='java.package' name='com.google.common.base' range='[27.0.0,34.0.0)'/>"
                                        + "</requires>")
                        + "</units>").getBytes(StandardCharsets.UTF_8));

        Fetcher fetcher = url -> {
            byte[] b = served.get(url);
            if (b == null) throw new NotFound(url);
            return b;
        };

        Map<String, Unit> units = readRepo(root, fetcher);
        failures += check("composite discovered ecore", units.containsKey("org.eclipse.emf.ecore"));
        failures += check("kept the higher ecore version",
                "2.42.0.v20251210-1145".equals(units.get("org.eclipse.emf.ecore").version));
        failures += check("discovered common (raw child)", units.containsKey("org.eclipse.emf.common"));
        failures += check("discovered xsd", units.containsKey("org.eclipse.xsd"));
        failures += check("feature (no osgi.bundle artifact) excluded",
                !units.containsKey("org.eclipse.emf.feature.group"));
        failures += check("ecore.source is a bundle and IS discovered (list filters it, not the reader)",
                units.containsKey("org.eclipse.emf.ecore.source"));
        failures += check("provenance base is the child, not the root",
                childA.equals(units.get("org.eclipse.emf.ecore").base));

        // Repin: a small tsv keeps comments, updates a changed version, flags missing, skips a foreign satellite.
        Path tmp = Files.createTempFile("bundles-", ".tsv");
        String tsv = "# header comment\n"
                + "org.eclipse.emf.ecore\t2.30.0.vXX\t2.30.0\n"        // will update
                + "org.eclipse.emf.common\t2.45.0.v20260311-1301\t2.45.0\n" // unchanged
                + "org.eclipse.emf.missing\t9.9.9.vZZ\t9.9.9\n"        // not found -> kept
                + "org.eclipse.emf.compare\t3.5.3.202401051648\t3.5.3\thttps://other.site/compare/plugins\n"; // satellite -> skip
        Files.write(tmp, tsv.getBytes(StandardCharsets.UTF_8));

        java.io.ByteArrayOutputStream outBuf = new java.io.ByteArrayOutputStream();
        doRepin(tmp, units, root, new java.io.PrintStream(outBuf, true, "UTF-8"));
        String result = new String(outBuf.toByteArray(), StandardCharsets.UTF_8);
        failures += check("repin preserved the header comment", result.contains("# header comment"));
        failures += check("repin updated the changed ecore row",
                result.contains("org.eclipse.emf.ecore\t2.42.0.v20251210-1145\t2.42.0"));
        failures += check("repin kept the unchanged common row verbatim",
                result.contains("org.eclipse.emf.common\t2.45.0.v20260311-1301\t2.45.0"));
        failures += check("repin kept the not-found row verbatim",
                result.contains("org.eclipse.emf.missing\t9.9.9.vZZ\t9.9.9"));
        failures += check("repin left the foreign satellite row untouched",
                result.contains("org.eclipse.emf.compare\t3.5.3.202401051648\t3.5.3\thttps://other.site/compare/plugins"));

        // -o: the same output goes to a file when a file-backed sink is given (what --output opens in main).
        Path outFile = Files.createTempFile("bundles-o-", ".tsv");
        try (java.io.PrintStream fileSink = new java.io.PrintStream(Files.newOutputStream(outFile), true, "UTF-8")) {
            doRepin(tmp, units, root, fileSink);
        }
        String fileContent = new String(Files.readAllBytes(outFile), StandardCharsets.UTF_8);
        failures += check("-o writes the tsv to a file (not stdout)",
                fileContent.contains("org.eclipse.emf.ecore\t2.42.0.v20251210-1145\t2.42.0")
                        && fileContent.contains("# header comment"));
        Files.deleteIfExists(outFile);
        Files.deleteIfExists(tmp);

        // emit-deps: cross-refs use the mirrored maven version; platform range + optionality come from p2;
        // a com.google.common java.package import injects the pinned Guava dependency.
        Path depTsv = Files.createTempFile("bundles-dep-", ".tsv");
        Files.write(depTsv, ("org.eclipse.emf.ecore\t2.40.0.vX\t2.40.0\n"
                + "org.eclipse.emf.ecore.xmi\t2.39.0.vX\t2.39.0\n"
                + "org.eclipse.emf.compare\t3.5.3.202508281322\t3.5.3\n").getBytes(StandardCharsets.UTF_8));
        java.io.ByteArrayOutputStream depBuf = new java.io.ByteArrayOutputStream();
        doEmitDeps(depTsv, units, root, new java.io.PrintStream(depBuf, true, "UTF-8"));
        String dep = new String(depBuf.toByteArray(), StandardCharsets.UTF_8);
        failures += check("emit-deps EMF cross-ref uses the mirrored maven version",
                dep.contains("d.add(new Dep(GROUP_ID, \"org.eclipse.emf.ecore\", \"[2.40.0,3.0.0)\", false));"));
        failures += check("emit-deps platform range + optionality read from p2",
                dep.contains("d.add(new Dep(PLATFORM, \"org.eclipse.core.runtime\", RUNTIME_RANGE, true));"));
        failures += check("emit-deps injects Guava from a com.google.common java.package import",
                dep.contains("d.add(new Dep(GUAVA, \"guava\", GUAVA_VERSION, false));"));
        failures += check("emit-deps emits a case per mirrored bundle",
                dep.contains("case \"org.eclipse.emf.ecore.xmi\":") && dep.contains("case \"org.eclipse.emf.compare\":"));
        Files.deleteIfExists(depTsv);

        System.out.println();
        if (failures == 0) {
            System.out.println("SELF-TEST PASSED");
        } else {
            System.out.println("SELF-TEST FAILED: " + failures + " assertion(s)");
            System.exit(1);
        }
    }

    private static int check(String label, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + label);
        return ok ? 0 : 1;
    }

    private static String unit(String id, String version, boolean bundle) {
        String artifact = bundle
                ? "<artifacts size='1'><artifact classifier='osgi.bundle' id='" + id + "' version='" + version
                        + "'/></artifacts>"
                : "<artifacts size='1'><artifact classifier='org.eclipse.update.feature' id='" + id + "' version='"
                        + version + "'/></artifacts>";
        return "<unit id='" + id + "' version='" + version + "'>" + artifact + "</unit>";
    }

    private static String unitReq(String id, String version, String reqsXml) {
        return "<unit id='" + id + "' version='" + version + "'>"
                + "<artifacts size='1'><artifact classifier='osgi.bundle' id='" + id + "' version='" + version
                + "'/></artifacts>" + reqsXml + "</unit>";
    }

    private static byte[] zip(String entryName, String xml) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry(entryName));
            zip.write(xml.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return out.toByteArray();
    }
}
