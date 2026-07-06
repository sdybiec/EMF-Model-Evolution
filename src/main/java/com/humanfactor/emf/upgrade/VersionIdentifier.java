package com.humanfactor.emf.upgrade;

import java.util.StringTokenizer;
import java.util.Vector;

/**
 * <p>
 * Version identifier for a model version. In its string representation it
 * consists of up to 3 tokens separated by a decimal point. The 3 tokens are
 * non-negative integers. For example, the following are valid version
 * identifiers (as strings):
 * <ul>
 * <li><code>0.0.0</code></li>
 * <li><code>1.0.127564</code></li>
 * <li><code>1.9</code> (interpreted as <code>1.9.0</code>)</li>
 * <li><code>3</code> (interpreted as <code>3.0.0</code>)</li>
 * </ul>
 * </p>
 * <p>
 * The identifier decomposes into a versionNumber, releaseNumber, and
 * modificationNumber. A difference in the versionNumber is interpreted as an
 * incompatible change; a difference in the releaseNumber (only) as a compatible
 * change; the modificationNumber as a cumulative, compatible update.
 * </p>
 * <p>
 * These are the version numbers the EModel upgrader uses to choreograph the
 * upgrade pipeline; they are independent of the versions of the dependent
 * EPackages.
 * </p>
 *
 * <p>
 * Phase&nbsp;1 note: the original implementation looked up message strings via
 * an Eclipse plug-in resource bundle; here the messages are inlined so the type
 * is self-contained.
 * </p>
 */
public final class VersionIdentifier implements Comparable<VersionIdentifier> {

	private int versionNumber = 0;
	private int releaseNumber = 0;
	private int modificationNumber = 0;

	private static final String SEPARATOR = ".";

	public static final VersionIdentifier VERSION_ZERO = new VersionIdentifier(0, 0, 0);

	/**
	 * Creates a version identifier from its components.
	 */
	public VersionIdentifier(int versionNumber, int releaseNumber, int modificationNumber) {
		if (versionNumber < 0)
			throw new IllegalArgumentException("versionNumber must be non-negative: " + versionNumber);
		if (releaseNumber < 0)
			throw new IllegalArgumentException("releaseNumber must be non-negative: " + releaseNumber);
		if (modificationNumber < 0)
			throw new IllegalArgumentException("modificationNumber must be non-negative: " + modificationNumber);

		this.versionNumber = versionNumber;
		this.releaseNumber = releaseNumber;
		this.modificationNumber = modificationNumber;
	}

	/**
	 * Creates a version identifier from its string representation.
	 *
	 * @param versionId string of up to 3 dot-separated non-negative integers.
	 * @throws VersionException if the string is not a valid version identifier.
	 */
	public VersionIdentifier(String versionId) throws VersionException {
		int[] parts = parseVersion(versionId);
		this.versionNumber = parts[0];
		this.releaseNumber = parts[1];
		this.modificationNumber = parts[2];
	}

	private static int[] parseVersion(String versionId) throws VersionException {
		if (versionId == null)
			throw new VersionException("Empty version identifier");
		String s = versionId.trim();
		if (s.equals(""))
			throw new VersionException("Empty version identifier");
		if (s.startsWith(SEPARATOR))
			throw new VersionException("Version identifier must not start with a separator: " + s);
		if (s.endsWith(SEPARATOR))
			throw new VersionException("Version identifier must not end with a separator: " + s);
		if (s.indexOf(SEPARATOR + SEPARATOR) != -1)
			throw new VersionException("Version identifier must not contain consecutive separators: " + s);

		StringTokenizer st = new StringTokenizer(s, SEPARATOR);
		Vector<String> elements = new Vector<String>(3);
		while (st.hasMoreTokens())
			elements.addElement(st.nextToken());

		int elementSize = elements.size();
		if (elementSize <= 0)
			throw new VersionException("Version identifier must have at least one element: " + s);
		if (elementSize > 3)
			throw new VersionException("Version identifier must have at most three elements: " + s);

		int[] numbers = new int[3];
		numbers[0] = parseComponent(elements.elementAt(0), "versionNumber", s);
		numbers[1] = elementSize >= 2 ? parseComponent(elements.elementAt(1), "releaseNumber", s) : 0;
		numbers[2] = elementSize >= 3 ? parseComponent(elements.elementAt(2), "modificationNumber", s) : 0;
		return numbers;
	}

	private static int parseComponent(String token, String componentName, String whole) throws VersionException {
		int value;
		try {
			value = Integer.parseInt(token);
		} catch (NumberFormatException nfe) {
			throw new VersionException("Non-numeric " + componentName + " component in version: " + whole);
		}
		if (value < 0)
			throw new VersionException("Negative " + componentName + " component in version: " + whole);
		return value;
	}

	@Override
	public boolean equals(Object obj) {
		if (obj == this)
			return true;
		if (!(obj instanceof VersionIdentifier))
			return false;
		VersionIdentifier v = (VersionIdentifier) obj;
		return v.versionNumber == versionNumber && v.releaseNumber == releaseNumber
				&& v.modificationNumber == modificationNumber;
	}

	@Override
	public int hashCode() {
		return (versionNumber << 24) + (releaseNumber << 16) + (modificationNumber << 8);
	}

	public int getVersionNumber() {
		return versionNumber;
	}

	public int getReleaseNumber() {
		return releaseNumber;
	}

	public int getModificationNumber() {
		return modificationNumber;
	}

	/**
	 * @return {@code true} if this identifier is greater than or equal to
	 *         {@code id} using multi-decimal comparison.
	 */
	public boolean isGreaterOrEqualTo(VersionIdentifier id) {
		if (id == null)
			return false;
		return !id.isGreaterThan(this);
	}

	/**
	 * @return {@code true} if this identifier is strictly greater than {@code id}
	 *         using multi-decimal comparison. This is the ordering the upgrader
	 *         uses to decide when the target version has been reached.
	 */
	public boolean isGreaterThan(VersionIdentifier id) {
		if (id == null) {
			return !(versionNumber == 0 && releaseNumber == 0 && modificationNumber == 0);
		}
		if (versionNumber != id.versionNumber)
			return versionNumber > id.versionNumber;
		if (releaseNumber != id.releaseNumber)
			return releaseNumber > id.releaseNumber;
		return modificationNumber > id.modificationNumber;
	}

	/**
	 * @return {@code true} if the versionNumber components are equal and this
	 *         release/modification is greater than or equal to {@code id}'s.
	 */
	public boolean isCompatibleWith(VersionIdentifier id) {
		if (id == null || versionNumber != id.versionNumber)
			return false;
		if (releaseNumber != id.releaseNumber)
			return releaseNumber > id.releaseNumber;
		return modificationNumber >= id.modificationNumber;
	}

	/**
	 * @return {@code true} if the versionNumber and releaseNumber are equal and
	 *         this modification is greater than or equal to {@code id}'s.
	 */
	public boolean isEquivalentTo(VersionIdentifier id) {
		if (id == null || versionNumber != id.versionNumber || releaseNumber != id.releaseNumber)
			return false;
		return modificationNumber >= id.modificationNumber;
	}

	/**
	 * @return {@code true} if all three components are equal.
	 */
	public boolean isPerfect(VersionIdentifier id) {
		return equals(id);
	}

	@Override
	public int compareTo(VersionIdentifier other) {
		if (other == this)
			return 0;
		int result = versionNumber - other.versionNumber;
		if (result != 0)
			return result;
		result = releaseNumber - other.releaseNumber;
		if (result != 0)
			return result;
		return modificationNumber - other.modificationNumber;
	}

	@Override
	public String toString() {
		return versionNumber + SEPARATOR + releaseNumber + SEPARATOR + modificationNumber;
	}
}
