package com.humanfactor.emf.tools.identity;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * The identity of one versioned EPackage — its namespace URI decomposed into the four facts the
 * framework reasons about: {@code base}, {@code host}, {@code segment}, and {@code version}. This is the
 * single home for nsURI parsing, reconstruction, and version arithmetic, replacing the copies of that
 * logic scattered across the generation layer:
 *
 * <ul>
 * <li>{@code FreezeAndBumpEngine.NsUri.parse} — the {@code <base>/<segment>/<version>} decomposition;</li>
 * <li>{@link ProjectLayout#corpusHost} — the {@code base} &rarr; corpus grouping {@code host} rule;</li>
 * <li>{@link AdoptionScaffold#nsUriVersionPrefixOf} / {@code isVersionFree} — stripping the trailing
 *     version segment.</li>
 * </ul>
 *
 * <p>An nsURI is read by convention as {@code <base>/<segment>/<version>}: the last path part is the
 * version, the second-to-last is the <b>packageId segment</b>, and everything before is the base. The
 * segment is <em>not</em> assumed to equal the model name — for a brown-field adoption the segment keeps
 * the original nsURI's packageId (e.g. {@code extlibrary.ecore}) while the model is named {@code
 * EXTLibrary}. The {@code host} is the corpus grouping directory: the URI authority when present, else —
 * for an authority-less nsURI like {@code http:///org/eclipse/emf/examples/library/...} — the last path
 * segment of the base ({@code library}).
 *
 * <p>Immutable and value-typed ({@link #equals}/{@link #hashCode} over all four facts). JDK-only, no EMF
 * dependency, so it is shared by every {@code emodel-tools-core} engine. See
 * {@code docs/EModel-V2-Model-Driven-Generation-Design.md} §4.2.
 *
 * <p><b>Prototype scope.</b> Parsing follows the single {@code <base>/<segment>/<version>} convention
 * above. A model whose layout deviates would introduce a pluggable {@code PackageCoordinateScheme}; that
 * generalization is deliberately out of scope here.
 */
public final class PackageCoordinate {

	private final String base;
	private final String host;
	private final String segment;
	private final Version version;

	private PackageCoordinate(String base, String host, String segment, Version version) {
		this.base = base;
		this.host = host;
		this.segment = segment;
		this.version = version;
	}

	/**
	 * Parses a versioned nsURI ({@code <base>/<segment>/<version>}) into its four facts, deriving the host
	 * from the base. A trailing slash is ignored. Throws when the URI has fewer than the two trailing path
	 * parts it needs, or when the last part is not a {@code major.minor.patch} version — a coordinate is,
	 * by definition, the identity of a <em>versioned</em> package (use {@link #versionPrefixOf} to strip a
	 * version without requiring one, mirroring the old {@code nsUriVersionPrefixOf}).
	 */
	public static PackageCoordinate parse(String nsUri) throws ScaffoldException {
		if (nsUri == null) {
			throw new ScaffoldException("nsURI is null");
		}
		String trimmed = stripTrailingSlash(nsUri);
		int lastSlash = trimmed.lastIndexOf('/');
		int prevSlash = lastSlash <= 0 ? -1 : trimmed.lastIndexOf('/', lastSlash - 1);
		if (prevSlash < 0) {
			throw new ScaffoldException("nsURI '" + nsUri + "' does not match the expected "
					+ "'<base>/<segment>/<version>' shape");
		}
		String versionPart = trimmed.substring(lastSlash + 1);
		String segment = trimmed.substring(prevSlash + 1, lastSlash);
		String base = trimmed.substring(0, prevSlash);
		if (versionPart.isEmpty() || segment.isEmpty()) {
			throw new ScaffoldException("could not extract a segment/version from nsURI '" + nsUri + "'");
		}
		Version version = Version.parse(versionPart); // rejects a non-version trailing segment
		return new PackageCoordinate(base, hostOf(base), segment, version);
	}

	/**
	 * Builds a coordinate from its parts, deriving the host from {@code base}. The inverse of {@link
	 * #parse} for a well-formed base/segment: {@code of(base, segment, v).nsUri()} round-trips to {@code
	 * base + "/" + segment + "/" + v}.
	 */
	public static PackageCoordinate of(String base, String segment, Version version) throws ScaffoldException {
		if (base == null || base.isEmpty()) {
			throw new ScaffoldException("base is required");
		}
		if (segment == null || segment.isEmpty()) {
			throw new ScaffoldException("segment is required");
		}
		if (version == null) {
			throw new ScaffoldException("version is required");
		}
		return new PackageCoordinate(stripTrailingSlash(base), hostOf(base), segment, version);
	}

	/** The base — scheme through the parent path, with the segment and version removed (no trailing slash). */
	public String base() {
		return base;
	}

	/** The corpus grouping directory: the URI authority, or the base's last path segment when authority-less. */
	public String host() {
		return host;
	}

	/** The packageId segment (second-to-last path part) — e.g. {@code Widget} or {@code extlibrary.ecore}. */
	public String segment() {
		return segment;
	}

	/** The version (last path part). */
	public Version version() {
		return version;
	}

	/** The full nsURI, {@code base + "/" + segment + "/" + version}. */
	public String nsUri() {
		return base + "/" + segment + "/" + version;
	}

	/** The version-free prefix, {@code base + "/" + segment} — this coordinate with its version dropped. */
	public String versionPrefix() {
		return base + "/" + segment;
	}

	/** The same package at another version (segment/base/host preserved) — the freeze-and-bump target. */
	public PackageCoordinate withVersion(Version newVersion) throws ScaffoldException {
		if (newVersion == null) {
			throw new ScaffoldException("version is required");
		}
		return new PackageCoordinate(base, host, segment, newVersion);
	}

	// --- static utilities (the single home for the derivation rules) ------------------------------------

	/**
	 * The corpus grouping {@code host} for an nsURI {@code base}: its authority when present, else the last
	 * path segment (so an authority-less base's frozen {@code <segment>/<version>/} dirs do not collapse onto
	 * the model dir). Behaviourally identical to {@link ProjectLayout#corpusHost}, which this consolidates.
	 */
	public static String hostOf(String base) {
		if (base == null) {
			return "";
		}
		String noScheme = base.replaceFirst("^[a-zA-Z][a-zA-Z0-9+.-]*://", "");
		int slash = noScheme.indexOf('/');
		String authority = slash < 0 ? noScheme : noScheme.substring(0, slash);
		if (!authority.isEmpty()) {
			return authority;
		}
		String path = slash < 0 ? "" : noScheme.substring(slash + 1);
		while (path.endsWith("/")) {
			path = path.substring(0, path.length() - 1);
		}
		int last = path.lastIndexOf('/');
		return last < 0 ? path : path.substring(last + 1);
	}

	/**
	 * The version-free prefix of {@code nsUri}: strips a trailing {@code /<version>} segment, or returns the
	 * URI unchanged when its last segment is not a version. Behaviourally identical to {@link
	 * AdoptionScaffold#nsUriVersionPrefixOf}, which this consolidates — the string-in/string-out form for
	 * callers that may hold an already-version-free URI (a coordinate, once parsed, exposes {@link
	 * #versionPrefix()} directly).
	 */
	public static String versionPrefixOf(String nsUri) {
		String trimmed = stripTrailingSlash(nsUri);
		if (trimmed == null || trimmed.isEmpty() || isVersionFree(trimmed)) {
			return trimmed;
		}
		int slash = trimmed.lastIndexOf('/');
		return slash < 0 ? trimmed : trimmed.substring(0, slash);
	}

	/** Whether {@code nsUri}'s last path segment is <em>not</em> a version — i.e. it carries no version suffix. */
	public static boolean isVersionFree(String nsUri) {
		String trimmed = stripTrailingSlash(nsUri);
		if (trimmed == null) {
			return true;
		}
		int slash = trimmed.lastIndexOf('/');
		String last = slash < 0 ? trimmed : trimmed.substring(slash + 1);
		try {
			Version.parse(last);
			return false;
		} catch (ScaffoldException notAVersion) {
			return true;
		}
	}

	private static String stripTrailingSlash(String nsUri) {
		return nsUri != null && nsUri.endsWith("/") ? nsUri.substring(0, nsUri.length() - 1) : nsUri;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof PackageCoordinate)) {
			return false;
		}
		PackageCoordinate other = (PackageCoordinate) o;
		return base.equals(other.base) && host.equals(other.host) && segment.equals(other.segment)
				&& version.equals(other.version);
	}

	@Override
	public int hashCode() {
		int result = base.hashCode();
		result = 31 * result + host.hashCode();
		result = 31 * result + segment.hashCode();
		result = 31 * result + version.hashCode();
		return result;
	}

	@Override
	public String toString() {
		return nsUri();
	}
}
