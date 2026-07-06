package com.humanfactor.emf.upgrade;

import java.util.StringTokenizer;
import java.util.Vector;

/**
 * <p>
 * Version identifier for a plug-in. In its string representation, it consists of up to 3 tokens
 * separated by a decimal point. The 3 tokens are positive integer numbers. For example, the
 * following are valid version identifiers (as strings):
 * <ul>
 * <li><code>0.0.0</code></li>
 * <li><code>1.0.127564</code></li>
 * <li><code>1.9</code> (interpreted as <code>1.9.0</code>)</li>
 * <li><code>3</code> (interpreted as <code>3.0.0</code>)</li>
 * </ul>
 * </p>
 * <p>
 * The version identifier can be decomposed into a versionNumber, releaseNumber, and service level
 * component. A difference in the versionNumber component is interpreted as an incompatible version
 * change. A difference in the releaseNumber (and not the versionNumber) component is interpreted as
 * a compatible version change. The modificationNumber level component is interpreted as a
 * cumulative and compatible modificationNumber update of the releaseNumber version component.
 * </p>
 * <p>
 * Version identifiers can be matched as perfectly equal, equivalent, compatible or greaterOrEqual.
 * </p>
 * <p>
 * Clients may instantiate; not intended to be subclassed by clients.
 * </p>
 * 
 * @see java.lang.String#compareTo(java.lang.String)
 */
public final class VersionIdentifier implements Comparable<VersionIdentifier> {

	// private static Logger logger = Logger.getLogger(VersionIdentifier.class);

	private int versionNumber = 0;
	private int releaseNumber = 0;
	private int modificationNumber = 0;

	private static final String SEPARATOR = ".";

	public static VersionIdentifier VERSION_ZERO;

	static {
		try {
			VERSION_ZERO = new VersionIdentifier(0, 0, 0);
		} catch (VersionException e) {
			e.printStackTrace();
		}
	}

	/**
	 * Creates a plug-in version identifier from its components.
	 * 
	 * @param versionNumber
	 *            versionNumber component of the version identifier
	 * @param releaseNumber
	 *            releaseNumber component of the version identifier
	 * @param modificationNumber
	 *            modificationNumber update component of the version identifier
	 */
	public VersionIdentifier(int versionNumber, int releaseNumber, int modificationNumber) throws VersionException {

		// Do the test outside of the assert so that they 'Policy.bind'
		// will not be evaluated each time (including cases when we would
		// have passed by the assert).

		if (versionNumber < 0)
			throw new VersionException(getString("parse_postiveMajor",
					versionNumber + SEPARATOR + releaseNumber + SEPARATOR + modificationNumber));
		if (releaseNumber < 0)
			throw new VersionException(getString("parse_postiveMinor",
					versionNumber + SEPARATOR + releaseNumber + SEPARATOR + modificationNumber));
		if (modificationNumber < 0)
			throw new VersionException(getString("parse_postiveService",
					versionNumber + SEPARATOR + releaseNumber + SEPARATOR + modificationNumber));

		this.versionNumber = versionNumber;
		this.releaseNumber = releaseNumber;
		this.modificationNumber = modificationNumber;
	}

	/**
	 * Creates a plug-in version identifier from the given string. The string representation
	 * consists of up to 4 tokens separated by decimal point. For example, the following are valid
	 * version identifiers (as strings):
	 * <ul>
	 * <li><code>0.0.0</code></li>
	 * <li><code>1.0.127564</code></li>
	 * <li><code>3.7.2.build-127J</code></li>
	 * <li><code>1.9</code> (interpreted as <code>1.9.0</code>)</li>
	 * <li><code>3</code> (interpreted as <code>3.0.0</code>)</li>
	 * </ul>
	 * </p>
	 * 
	 * @param versionId
	 *            string representation of the version identifier. Qualifier characters that are not
	 *            a letter or a digit are replaced.
	 */

	public VersionIdentifier(String versionId) throws VersionException {
		Integer[] parts = parseVersion(versionId);
		this.versionNumber = ((Integer) parts[0]).intValue();
		this.releaseNumber = ((Integer) parts[1]).intValue();
		this.modificationNumber = ((Integer) parts[2]).intValue();
	}

	/**
	 * Validates the given string as a plug-in version identifier.
	 * 
	 * @param version
	 *            the string to validate
	 * @return a status object with code <code>IStatus.OK</code> if the given string is valid as a
	 *         plug-in version identifier, otherwise a status object indicating what is wrong with
	 *         the string
	 * @since 2.0
	 */
	/*
	 * public static IStatus validateVersion(String version) throws VersionException{ try {
	 * parseVersion(version); } catch (RuntimeException e) { return new Status(IStatus.ERROR,
	 * Platform.PI_RUNTIME, IStatus.ERROR, e.getMessage(), e); } return Status.OK; //$NON-NLS-1$ }
	 */

	private static Integer[] parseVersion(String versionId) throws VersionException {

		// Do the test outside of the assert so that they 'Policy.bind'
		// will not be evaluated each time (including cases when we would
		// have passed by the assert).
		if (versionId == null)
			throw new VersionException(getString("parse_emptyPluginVersion"));
		String s = versionId.trim();
		if (s.equals("")) //$NON-NLS-1$
			throw new VersionException(getString("parse_emptyPluginVersion"));
		if (s.startsWith(SEPARATOR))
			throw new VersionException(getString("parse_separatorStartVersion", s));
		if (s.endsWith(SEPARATOR))
			throw new VersionException(getString("parse_separatorEndVersion", s));
		if (s.indexOf(SEPARATOR + SEPARATOR) != -1)
			throw new VersionException(getString("parse_doubleSeparatorVersion", s));

		StringTokenizer st = new StringTokenizer(s, SEPARATOR);
		Vector<Object> elements = new Vector<Object>(3);

		while (st.hasMoreTokens())
			elements.addElement(st.nextToken());

		int elementSize = elements.size();

		if (elementSize <= 0)
			throw new VersionException(getString("parse_oneElementPluginVersion", s));
		if (elementSize > 4)
			throw new VersionException(getString("parse_fourElementPluginVersion", s));

		int[] numbers = new int[3];
		try {
			numbers[0] = Integer.parseInt((String) elements.elementAt(0));
			if (numbers[0] < 0)
				throw new VersionException(getString("parse_postiveMajor", s));
		} catch (NumberFormatException nfe) {
			throw new VersionException(getString("parse_numericMajorComponent", s));
		}

		try {
			if (elementSize >= 2) {
				numbers[1] = Integer.parseInt((String) elements.elementAt(1));
				if (numbers[1] < 0)
					throw new VersionException(getString("parse_postiveMinor", s));
			} else
				numbers[1] = 0;
		} catch (NumberFormatException nfe) {
			throw new VersionException(getString("parse_numericMinorComponent", s));
		}

		try {
			if (elementSize >= 3) {
				numbers[2] = Integer.parseInt((String) elements.elementAt(2));
				if (numbers[2] < 0)
					throw new VersionException(getString("parse_postiveService", s));
			} else
				numbers[2] = 0;
		} catch (NumberFormatException nfe) {
			throw new VersionException(getString("parse_numericServiceComponent", s));
		}

		// "result" is a 4-element array with the versionNumber, releaseNumber,
		// modificationNumber, and
		// qualifier
		Integer[] result = new Integer[3];
		result[0] = new Integer(numbers[0]);
		result[1] = new Integer(numbers[1]);
		result[2] = new Integer(numbers[2]);
		return result;
	}

	/**
	 * Compare version identifiers for equality. Identifiers are equal if all of their components
	 * are equal.
	 * 
	 * @param object
	 *            an object to compare
	 * @return whether or not the two objects are equal
	 */
	@Override
	public boolean equals(Object obj) {
		boolean equals;
		if (obj == this) {
			equals = true;
		} else if (obj == null) {
			equals = false;
		} else if (!(obj instanceof VersionIdentifier)) {
			return false;
		} else {
			VersionIdentifier v = (VersionIdentifier) obj;
			equals = v.getVersionNumber() == versionNumber && v.getReleaseNumber() == releaseNumber
					&& v.getModificationNumber() == modificationNumber;
		}
		// logger.debug("Equals returning " + equals);
		return equals;
	}

	/**
	 * Returns a hash code value for the object.
	 * 
	 * @return An integer which is a hash code value for this object.
	 */
	public int hashCode() {
		int hashValue = (versionNumber << 24) + (releaseNumber << 16) + (modificationNumber << 8);
		// logger.debug("Version " + toString() + " hash value is " + hashValue);
		return hashValue;
	}

	/**
	 * Returns the versionNumber (incompatible) component of this version identifier.
	 * 
	 * @return the versionNumber version
	 */
	public int getVersionNumber() {
		return versionNumber;
	}

	/**
	 * Returns the releaseNumber (compatible) component of this version identifier.
	 * 
	 * @return the releaseNumber version
	 */
	public int getReleaseNumber() {
		return releaseNumber;
	}

	/**
	 * Returns the modificationNumber level component of this version identifier.
	 * 
	 * @return the modificationNumber level
	 */
	public int getModificationNumber() {
		return modificationNumber;
	}

	/**
	 * Compares two version identifiers to see if this one is greater than or equal to the argument.
	 * <p>
	 * A version identifier is considered to be greater than or equal if its versionNumber component
	 * is greater than the argument versionNumber component, or the versionNumber components are
	 * equal and its releaseNumber component is greater than the argument releaseNumber component,
	 * or the versionNumber and releaseNumber components are equal and its modificationNumber
	 * component is greater than the argument modificationNumber component, or the versionNumber,
	 * releaseNumber and modificationNumber components are equal and the qualifier component is
	 * greater than the argument qualifier component (using lexicographic string comparison), or all
	 * components are equal.
	 * </p>
	 * 
	 * @param id
	 *            the other version identifier
	 * @return <code>true</code> is this version identifier is compatible with the given version
	 *         identifier, and <code>false</code> otherwise
	 * @since 2.0
	 */
	public boolean isGreaterOrEqualTo(VersionIdentifier id) {
		if (id == null)
			return false;
		if (versionNumber > id.getVersionNumber())
			return true;
		if ((versionNumber == id.getVersionNumber()) && (releaseNumber > id.getReleaseNumber()))
			return true;
		if ((versionNumber == id.getVersionNumber()) && (releaseNumber == id.getReleaseNumber())
				&& (modificationNumber > id.getModificationNumber()))
			return true;
		if ((versionNumber == id.getVersionNumber()) && (releaseNumber == id.getReleaseNumber())
				&& (modificationNumber == id.getModificationNumber()))
			return true;
		else
			return false;
	}

	/**
	 * Compares two version identifiers for compatibility.
	 * <p>
	 * A version identifier is considered to be compatible if its versionNumber component equals to
	 * the argument versionNumber component, and its releaseNumber component is greater than or
	 * equal to the argument releaseNumber component. If the releaseNumber components are equal,
	 * than the modificationNumber level of the version identifier must be greater than or equal to
	 * the modificationNumber level of the argument identifier. If the modificationNumber levels are
	 * equal, the two version identifiers are considered to be equivalent if this qualifier is
	 * greater or equal to the qualifier of the argument (using lexicographic string comparison).
	 * </p>
	 * 
	 * @param id
	 *            the other version identifier
	 * @return <code>true</code> is this version identifier is compatible with the given version
	 *         identifier, and <code>false</code> otherwise
	 */
	public boolean isCompatibleWith(VersionIdentifier id) {
		if (id == null)
			return false;
		if (versionNumber != id.getVersionNumber())
			return false;
		if (releaseNumber > id.getReleaseNumber())
			return true;
		if (releaseNumber < id.getReleaseNumber())
			return false;
		if (modificationNumber > id.getModificationNumber())
			return true;
		if (modificationNumber < id.getModificationNumber())
			return false;
		else
			return false;
	}

	/**
	 * Compares two version identifiers for equivalency.
	 * <p>
	 * Two version identifiers are considered to be equivalent if their versionNumber and
	 * releaseNumber component equal and are at least at the same modificationNumber level as the
	 * argument. If the modificationNumber levels are equal, the two version identifiers are
	 * considered to be equivalent if this qualifier is greater or equal to the qualifier of the
	 * argument (using lexicographic string comparison).
	 * 
	 * </p>
	 * 
	 * @param id
	 *            the other version identifier
	 * @return <code>true</code> is this version identifier is equivalent to the given version
	 *         identifier, and <code>false</code> otherwise
	 */
	public boolean isEquivalentTo(VersionIdentifier id) {
		if (id == null)
			return false;
		if (versionNumber != id.getVersionNumber())
			return false;
		if (releaseNumber != id.getReleaseNumber())
			return false;
		if (modificationNumber > id.getModificationNumber())
			return true;
		if (modificationNumber < id.getModificationNumber())
			return false;
		else
			return false;
	}

	/**
	 * Compares two version identifiers for perfect equality.
	 * <p>
	 * Two version identifiers are considered to be perfectly equal if their versionNumber,
	 * releaseNumber, modificationNumber and qualifier components are equal
	 * </p>
	 * 
	 * @param id
	 *            the other version identifier
	 * @return <code>true</code> is this version identifier is perfectly equal to the given version
	 *         identifier, and <code>false</code> otherwise
	 * @since 2.0
	 */
	public boolean isPerfect(VersionIdentifier id) {
		if (id == null)
			return false;
		if ((versionNumber != id.getVersionNumber()) || (releaseNumber != id.getReleaseNumber())
				|| (modificationNumber != id.getModificationNumber()))
			return false;
		else
			return true;
	}

	/**
	 * Compares two version identifiers for order using multi-decimal comparison.
	 * 
	 * @param id
	 *            the other version identifier
	 * @return <code>true</code> is this version identifier is greater than the given version
	 *         identifier, and <code>false</code> otherwise
	 */
	public boolean isGreaterThan(VersionIdentifier id) {

		if (id == null) {
			if (versionNumber == 0 && releaseNumber == 0 && modificationNumber == 0) // $NON-NLS-1$
				return false; // $NON-NLS-1$
			else
				return true;
		}

		if (versionNumber > id.getVersionNumber())
			return true;
		if (versionNumber < id.getVersionNumber())
			return false;
		if (releaseNumber > id.getReleaseNumber())
			return true;
		if (releaseNumber < id.getReleaseNumber())
			return false;
		if (modificationNumber > id.getModificationNumber())
			return true;
		if (modificationNumber < id.getModificationNumber())
			return false;
		else
			return false;

	}

	/**
	 * Returns the string representation of this version identifier. The result satisfies
	 * <code>vi.equals(new PluginVersionIdentifier(vi.toString()))</code>.
	 * 
	 * @return the string representation of this plug-in version identifier
	 */
	public String toString() {
		return versionNumber + SEPARATOR + releaseNumber + SEPARATOR + modificationNumber; // R1.0
	}

	/**
	 * Compares this <code>Version</code> object to another object.
	 * 
	 * <p>
	 * A version is considered to be <b>less than </b> another version if its major component is
	 * less than the other version's major component, or the major components are equal and its
	 * minor component is less than the other version's minor component, or the major and minor
	 * components are equal and its micro component is less than the other version's micro
	 * component, or the major, minor and micro components are equal and it's qualifier component is
	 * less than the other version's qualifier component (using <code>String.compareTo</code>).
	 * 
	 * <p>
	 * A version is considered to be <b>equal to</b> another version if the major, minor and micro
	 * components are equal and the qualifier component is equal (using
	 * <code>String.compareTo</code>).
	 * 
	 * @param object
	 *            The <code>Version</code> object to be compared.
	 * @return A negative integer, zero, or a positive integer if this object is less than, equal
	 *         to, or greater than the specified <code>Version</code> object.
	 * @throws ClassCastException
	 *             If the specified object is not a <code>Version</code>.
	 */
	public int compareTo(VersionIdentifier otherVersionId) {
		if (otherVersionId == this) {
			return 0;
		}

		int result = versionNumber - otherVersionId.getVersionNumber();
		if (result != 0) {
			return result;
		}

		result = releaseNumber - otherVersionId.getReleaseNumber();
		if (result != 0) {
			return result;
		}

		result = modificationNumber - otherVersionId.getModificationNumber();
		if (result != 0) {
			return result;
		}

		return result;
	}

	/**
	 * This looks up a string in the plugin's plugin.properties file. <!-- begin-user-doc --> <!--
	 * end-user-doc -->
	 * 
	 * @generated
	 */

	private static String getString(String key) {
		return com.humanfactor.emf.emodel.EModelPlugin.INSTANCE.getString(key);
	}

	/**
	 * This looks up a string in the plugin's plugin.properties file. <!-- begin-user-doc --> <!--
	 * end-user-doc -->
	 * 
	 * @generated
	 */

	private static String getString(String key, String substitution) {
		return com.humanfactor.emf.emodel.EModelPlugin.INSTANCE.getString(key, new Object[] { substitution });
	}

}
