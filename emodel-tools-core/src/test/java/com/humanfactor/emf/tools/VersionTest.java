package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import com.humanfactor.emf.tools.identity.Version;

class VersionTest {

	@Test
	void nextMajorIncrementsMajorAndResetsMinorAndPatch() throws Exception {
		assertEquals("3.0.0", Version.parse("2.1.5").nextMajor().toString());
		assertEquals("2.0.0", Version.parse("1.0.0").nextMajor().toString());
		assertEquals("1.0.0", Version.parse("0.9.3").nextMajor().toString());
	}

	@Test
	void nextMinorIncrementsMinorAndResetsPatch() throws Exception {
		assertEquals("2.2.0", Version.parse("2.1.5").nextMinor().toString());
		assertEquals("1.1.0", Version.parse("1.0.0").nextMinor().toString());
		assertEquals("2.1.0", Version.parse("2.0.9").nextMinor().toString());
	}
}
