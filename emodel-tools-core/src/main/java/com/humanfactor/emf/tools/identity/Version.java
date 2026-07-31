package com.humanfactor.emf.tools.identity;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * A {@code major.minor.patch} version, as used in EModel namespace URIs and in the
 * {@code V<major>_<minor>_<patch>} class-name suffix of migrators and copiers.
 *
 * <p>Plain, dependency-free value type so it is usable from the scaffolding core,
 * a Maven mojo, or an Eclipse wizard alike.
 */
public final class Version implements Comparable<Version> {

	private static final Pattern PATTERN = Pattern.compile("(\\d+)\\.(\\d+)\\.(\\d+)");

	private final int major;
	private final int minor;
	private final int patch;

	public Version(int major, int minor, int patch) {
		this.major = major;
		this.minor = minor;
		this.patch = patch;
	}

	/** Parses {@code "2.1.5"}; throws {@link ScaffoldException} on a malformed value. */
	public static Version parse(String value) throws ScaffoldException {
		if (value == null) {
			throw new ScaffoldException("version is required (expected major.minor.patch)");
		}
		Matcher m = PATTERN.matcher(value.trim());
		if (!m.matches()) {
			throw new ScaffoldException("malformed version '" + value + "' (expected major.minor.patch)");
		}
		return new Version(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
	}

	/** The {@code V2_1_5} class-name suffix for this version. */
	public String classSuffix() {
		return "V" + major + "_" + minor + "_" + patch;
	}

	/** The next <b>major</b> version — major incremented, minor and patch reset ({@code 2.1.5} → {@code 3.0.0}). */
	public Version nextMajor() {
		return new Version(major + 1, 0, 0);
	}

	/** The next <b>minor</b> version — minor incremented, patch reset ({@code 2.1.5} → {@code 2.2.0}). */
	public Version nextMinor() {
		return new Version(major, minor + 1, 0);
	}

	/**
	 * The digits-only form {@code "215"} for {@code 2.1.5}, as used in the corpus
	 * Ecore package name ({@code library215}). Concatenation matches the corpus
	 * convention; it is intentionally not zero-padded.
	 */
	public String compact() {
		return "" + major + minor + patch;
	}

	@Override
	public String toString() {
		return major + "." + minor + "." + patch;
	}

	@Override
	public int compareTo(Version other) {
		int c = Integer.compare(major, other.major);
		if (c != 0) {
			return c;
		}
		c = Integer.compare(minor, other.minor);
		if (c != 0) {
			return c;
		}
		return Integer.compare(patch, other.patch);
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof Version)) {
			return false;
		}
		Version v = (Version) o;
		return major == v.major && minor == v.minor && patch == v.patch;
	}

	@Override
	public int hashCode() {
		return (major * 31 + minor) * 31 + patch;
	}
}
