package com.humanfactor.emf.upgrade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VersionIdentifierTest {

	@Test
	void parsesFullVersion() throws Exception {
		VersionIdentifier v = new VersionIdentifier("1.4.2");
		assertEquals(1, v.getVersionNumber());
		assertEquals(4, v.getReleaseNumber());
		assertEquals(2, v.getModificationNumber());
		assertEquals("1.4.2", v.toString());
	}

	@Test
	void padsMissingComponents() throws Exception {
		assertEquals(new VersionIdentifier(1, 9, 0), new VersionIdentifier("1.9"));
		assertEquals(new VersionIdentifier(3, 0, 0), new VersionIdentifier("3"));
	}

	@Test
	void rejectsMalformedVersions() {
		assertThrows(VersionException.class, () -> new VersionIdentifier(""));
		assertThrows(VersionException.class, () -> new VersionIdentifier(".1.0"));
		assertThrows(VersionException.class, () -> new VersionIdentifier("1.0."));
		assertThrows(VersionException.class, () -> new VersionIdentifier("1..0"));
		assertThrows(VersionException.class, () -> new VersionIdentifier("1.0.0.0"));
		assertThrows(VersionException.class, () -> new VersionIdentifier("1.x.0"));
	}

	@Test
	void isGreaterThanUsesMultiDecimalOrdering() throws Exception {
		assertTrue(new VersionIdentifier("2.0.0").isGreaterThan(new VersionIdentifier("1.9.9")));
		assertTrue(new VersionIdentifier("1.5.0").isGreaterThan(new VersionIdentifier("1.4.9")));
		assertTrue(new VersionIdentifier("1.4.2").isGreaterThan(new VersionIdentifier("1.4.1")));
		assertFalse(new VersionIdentifier("1.4.0").isGreaterThan(new VersionIdentifier("1.4.0")));
		assertFalse(new VersionIdentifier("1.4.0").isGreaterThan(new VersionIdentifier("1.5.0")));
	}

	@Test
	void isGreaterThanNullMeansNonZero() throws Exception {
		assertTrue(new VersionIdentifier("0.0.1").isGreaterThan(null));
		assertFalse(VersionIdentifier.VERSION_ZERO.isGreaterThan(null));
	}

	@Test
	void equalityAndHashCode() throws Exception {
		VersionIdentifier a = new VersionIdentifier("1.4.0");
		VersionIdentifier b = new VersionIdentifier(1, 4, 0);
		assertEquals(a, b);
		assertEquals(a.hashCode(), b.hashCode());
		assertNotEquals(a, new VersionIdentifier("1.4.1"));
	}

	@Test
	void compareToIsConsistentWithOrdering() throws Exception {
		assertTrue(new VersionIdentifier("1.4.0").compareTo(new VersionIdentifier("1.5.0")) < 0);
		assertTrue(new VersionIdentifier("2.0.0").compareTo(new VersionIdentifier("1.9.9")) > 0);
		assertEquals(0, new VersionIdentifier("1.4.0").compareTo(new VersionIdentifier("1.4.0")));
	}
}
