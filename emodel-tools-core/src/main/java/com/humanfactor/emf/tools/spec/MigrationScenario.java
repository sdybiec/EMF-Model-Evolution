package com.humanfactor.emf.tools.spec;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * The kind of schema change a migration step performs, used to pre-stub the copier hook
 * that scenario actually needs instead of a generic skeleton. Each value maps to one
 * {@code NameMatchingVersionCopier} override and, where one exists, points at the Library-corpus
 * exemplar that demonstrates it (see docs/Library-Evolution-Test-Cases.md §1).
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
	UNSPECIFIED("finalize", null, true),

	/**
	 * Transform an attribute's value — split one attribute into several, parse a string
	 * into fields, or retype it. Stubs {@code copyAttribute}. Corpus: V0_5_0 (split),
	 * V1_0_0 (parse/split).
	 */
	ATTRIBUTE_TRANSFORM("copyAttribute", "V0_5_0 / V1_0_0", true),

	/**
	 * Restructure a containment — split one containment into several, merge several into
	 * one, or route children by a rule. Stubs {@code copyContainment}. Corpus: V1_1_0
	 * ({@code books} → {@code borrowedBooks}/{@code returnedBooks}).
	 */
	CONTAINMENT_RESTRUCTURE("copyContainment", "V1_1_0", false),

	/**
	 * Relocate a type — redirect classes from a moved or nested package to their new
	 * target package. Stubs {@code getTargetEPackage}. Corpus: V2_1_5 ({@code Person}
	 * nested → external top-level package).
	 */
	TYPE_RELOCATION("getTargetEPackage", "V2_1_5", true),

	/**
	 * Whole-object post-copy fixups — populate a brand-new reference, assign ids, or
	 * de-duplicate objects after a field refactor. Stubs {@code finalize}. Corpus:
	 * V2_0_0 (build {@code patrons}), V2_1_0 (assign {@code memberId}).
	 */
	POST_COPY_FIXUP("finalize", "V2_0_0 / V2_1_0", false),

	/**
	 * Remap an enumeration's literals — a literal was renamed, removed, or split, so its old
	 * serialized value no longer resolves in the target enum. The base copier translates a literal
	 * via {@code convertToString}/{@code createFromString}, which fails on a renamed literal, so
	 * this stubs {@code copyAttribute} to translate the value. No corpus exemplar.
	 */
	ENUM_LITERAL_REMAP("copyAttribute", null, true),

	/**
	 * Change a feature's multiplicity — single-valued to many-valued or back. Stubs
	 * {@code copyAttribute} to wrap the scalar into the target's list (single → many) or pick a
	 * representative value (many → single). No corpus exemplar.
	 */
	MULTIPLICITY_CHANGE("copyAttribute", null, true),

	/**
	 * Extract a superclass — pull common features up into a new (usually abstract) supertype the
	 * existing classes now extend. Name-matching copies the pulled-up features transparently (they
	 * resolve as inherited members), so this stubs {@code finalize} for any post-extraction fixup
	 * (e.g. set a discriminator the new supertype introduced). No corpus exemplar.
	 */
	SUPERCLASS_EXTRACTION("finalize", null, true),

	/**
	 * Move a feature along the hierarchy — pull it up to a superclass or push it down to
	 * subclasses. When the name is preserved, name-matching resolves the relocated feature
	 * automatically (declare a rename if it was also renamed); this stubs {@code finalize} for the
	 * case where the value must be redistributed across the new owners. No corpus exemplar.
	 */
	FEATURE_MOVE("finalize", null, false),

	/**
	 * Delete a feature (or class) that instances still carry. A name-matching copier already
	 * <em>drops</em> a feature with no target match silently, so the risk is <b>data loss you did not
	 * intend</b>. This stubs {@code finalize} as the place to acknowledge the deletion — salvage the
	 * about-to-be-dropped value onto another feature, or assert it is empty before it is discarded —
	 * for the deletions the delta lists. No corpus exemplar.
	 */
	FEATURE_DELETION("finalize", null, true),

	/**
	 * Split one source object into several target objects — one {@code Order} with three line-items
	 * becomes an {@code Order} plus three {@code LineItem} objects, say. Name-matching copies a source
	 * object to a single target; fanning one into many is done in {@code copyContainment}, where the
	 * source children are routed into the new target objects the split creates. No corpus exemplar.
	 */
	SPLIT_ONE_TO_MANY("copyContainment", null, false),

	/**
	 * Rewrite a non-containment reference across models — a cross-document reference whose target
	 * moved to a different package/resource, so the copied reference must be re-pointed at the new
	 * owner rather than left dangling. Stubs {@code copyReference} (the base copier re-links a
	 * reference by identity within the copy; this hook redirects it across the model boundary). No
	 * corpus exemplar.
	 */
	CROSS_MODEL_REFERENCE_REWRITE("copyReference", null, false);

	private final String hook;
	private final String corpusExemplar;
	private final boolean local;

	MigrationScenario(String hook, String corpusExemplar, boolean local) {
		this.hook = hook;
		this.corpusExemplar = corpusExemplar;
		this.local = local;
	}

	/**
	 * Whether a copier pre-stubbed for this scenario, as generated, reads and writes only the object it is copying
	 * and its own contents, so the step is {@code L0} for out-of-core migration ({@code @MigrationLocality}). False
	 * for the scenarios that can reach further: restructuring or splitting a containment (which may be a
	 * partition boundary), post-copy fix-ups over the model, values redistributed across owners, and references
	 * re-pointed across models.
	 */
	public boolean isLocal() {
		return local;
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
