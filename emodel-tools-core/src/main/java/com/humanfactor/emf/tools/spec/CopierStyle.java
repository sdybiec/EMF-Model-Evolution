package com.humanfactor.emf.tools.spec;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * How a scaffolded copier accesses model objects.
 *
 * <ul>
 * <li>{@link #TYPESAFE} — cast source/target to the concrete generated classes and use typed
 * getters/setters. Compiler-checked, but <em>pinned to a package name</em>: a copier type-safe
 * against the version-free living package must be re-pointed to a frozen snapshot once that package
 * moves on the next bump (freeze-and-bump does this automatically; see its {@code repointPrevious}).
 * <li>{@link #REFLECTIVE} — read/write via {@code ReflectiveEMFUtils.eGet}/{@code eSet}, no generated
 * imports. Not pinned to any package name, so it never needs reconciling on a bump and works even if
 * that version was never codegen'd — at the cost of compile-time checking. The EModel corpus keeps
 * its intermediate steps this way.
 * </ul>
 */
public enum CopierStyle {

	TYPESAFE,
	REFLECTIVE;

	/** {@code true} for {@link #REFLECTIVE}. */
	public boolean isReflective() {
		return this == REFLECTIVE;
	}

	/**
	 * Parses {@code "typesafe"} / {@code "reflective"} (case-insensitive); {@code null}/blank yields
	 * {@code defaultStyle}.
	 */
	public static CopierStyle parse(String value, CopierStyle defaultStyle) throws ScaffoldException {
		if (value == null || value.trim().isEmpty()) {
			return defaultStyle;
		}
		for (CopierStyle style : values()) {
			if (style.name().equalsIgnoreCase(value.trim())) {
				return style;
			}
		}
		throw new ScaffoldException("unknown copierStyle '" + value + "'; expected 'typesafe' or 'reflective'");
	}
}
