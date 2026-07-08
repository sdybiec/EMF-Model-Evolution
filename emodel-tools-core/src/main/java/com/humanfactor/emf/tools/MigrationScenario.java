package com.humanfactor.emf.tools;

/**
 * The kind of schema change a migration step performs, used to pre-stub the copier hook
 * that scenario actually needs instead of a generic skeleton. Each value maps to one
 * {@code NameMatchingVersionCopier} override and points at the Library-corpus exemplar
 * that demonstrates it (see docs/Library-Evolution-Test-Cases.md §1).
 *
 * <p>For a type-safe step (a generated source and/or target), the stub casts the copier's
 * {@code EObject} parameters to the concrete generated classes so the developer fills in
 * typed accessors — the idiom the corpus copiers use.
 */
public enum MigrationScenario {

	/**
	 * No specific hook pre-stubbed: a {@code finalize} skeleton plus a menu of TODOs. The
	 * default, and byte-for-byte the historical scaffold output.
	 */
	UNSPECIFIED("finalize", null),

	/**
	 * Transform an attribute's value — split one attribute into several, parse a string
	 * into fields, or retype it. Stubs {@code copyAttribute}. Corpus: V0_5_0 (split),
	 * V1_0_0 (parse/split).
	 */
	ATTRIBUTE_TRANSFORM("copyAttribute", "V0_5_0 / V1_0_0"),

	/**
	 * Restructure a containment — split one containment into several, merge several into
	 * one, or route children by a rule. Stubs {@code copyContainment}. Corpus: V1_1_0
	 * ({@code books} → {@code borrowedBooks}/{@code returnedBooks}).
	 */
	CONTAINMENT_RESTRUCTURE("copyContainment", "V1_1_0"),

	/**
	 * Relocate a type — redirect classes from a moved or nested package to their new
	 * target package. Stubs {@code getTargetEPackage}. Corpus: V2_1_5 ({@code Person}
	 * nested → external top-level package).
	 */
	TYPE_RELOCATION("getTargetEPackage", "V2_1_5"),

	/**
	 * Whole-object post-copy fixups — populate a brand-new reference, assign ids, or
	 * de-duplicate objects after a field refactor. Stubs {@code finalize}. Corpus:
	 * V2_0_0 (build {@code patrons}), V2_1_0 (assign {@code memberId}).
	 */
	POST_COPY_FIXUP("finalize", "V2_0_0 / V2_1_0");

	private final String hook;
	private final String corpusExemplar;

	MigrationScenario(String hook, String corpusExemplar) {
		this.hook = hook;
		this.corpusExemplar = corpusExemplar;
	}

	/** The copier method this scenario pre-stubs. */
	public String hook() {
		return hook;
	}

	/** The corpus copier(s) that exemplify this scenario, or null for {@link #UNSPECIFIED}. */
	public String corpusExemplar() {
		return corpusExemplar;
	}

	/**
	 * Parses a scenario name, tolerant of case and {@code -}/{@code _} separators
	 * (e.g. {@code containment-restructure}). Null/blank yields {@link #UNSPECIFIED}.
	 *
	 * @throws ScaffoldException if the value names no known scenario.
	 */
	public static MigrationScenario parse(String value) throws ScaffoldException {
		if (value == null || value.trim().isEmpty()) {
			return UNSPECIFIED;
		}
		String normalized = value.trim().replace('-', '_').toUpperCase();
		for (MigrationScenario s : values()) {
			if (s.name().equals(normalized)) {
				return s;
			}
		}
		StringBuilder known = new StringBuilder();
		for (MigrationScenario s : values()) {
			if (known.length() > 0) {
				known.append(", ");
			}
			known.append(s.name().toLowerCase().replace('_', '-'));
		}
		throw new ScaffoldException("unknown scenario '" + value + "'; expected one of: " + known);
	}
}
