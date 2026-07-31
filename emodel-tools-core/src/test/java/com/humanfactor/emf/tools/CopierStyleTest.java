package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import com.humanfactor.emf.tools.spec.CopierStyle;

class CopierStyleTest {

	@Test
	void parsesBothStylesCaseInsensitively() throws Exception {
		assertEquals(CopierStyle.TYPESAFE, CopierStyle.parse("typesafe", CopierStyle.REFLECTIVE));
		assertEquals(CopierStyle.TYPESAFE, CopierStyle.parse("TypeSafe", CopierStyle.REFLECTIVE));
		assertEquals(CopierStyle.REFLECTIVE, CopierStyle.parse("reflective", CopierStyle.TYPESAFE));
		assertEquals(CopierStyle.REFLECTIVE, CopierStyle.parse(" REFLECTIVE ", CopierStyle.TYPESAFE));
	}

	@Test
	void nullOrBlankYieldsTheDefault() throws Exception {
		assertEquals(CopierStyle.TYPESAFE, CopierStyle.parse(null, CopierStyle.TYPESAFE));
		assertEquals(CopierStyle.REFLECTIVE, CopierStyle.parse("  ", CopierStyle.REFLECTIVE));
	}

	@Test
	void rejectsAnUnknownStyle() {
		assertThrows(ScaffoldException.class, () -> CopierStyle.parse("hybrid", CopierStyle.TYPESAFE));
	}

	@Test
	void isReflectiveMatchesTheEnum() {
		assertTrue(CopierStyle.REFLECTIVE.isReflective());
		assertFalse(CopierStyle.TYPESAFE.isReflective());
	}
}
