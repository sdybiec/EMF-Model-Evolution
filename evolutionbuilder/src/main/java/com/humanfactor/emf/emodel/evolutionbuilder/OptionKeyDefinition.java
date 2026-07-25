package com.humanfactor.emf.emodel.evolutionbuilder;

import com.humanfactor.emf.emodel.LoadOptionKeyType;
import com.humanfactor.emf.emodel.OptionDataType;
import com.humanfactor.emf.emodel.SaveOptionKeyType;

/**
 * An immutable, framework-model-free declaration of one {@code ResourceFactory} option: its
 * {@code name} (the {@code OptionKey} identity), its {@code literal} (the EMF option constant used at
 * load/save), and its {@code dataType}. It is the unit an {@link EvolutionOptionOverlay} supplies and
 * {@link AbstractEvolutionBuilder} turns into an {@code OptionKey} — the "authored" half of the
 * layered authority model (see {@code docs/EModel-Evolution-Authority-Design.md}): the load/save
 * options an EMF project's metadata cannot express, lifted out of hardcoded builder code into data.
 *
 * <p>Whether a definition is a <em>load</em> or a <em>save</em> option is carried by which list of the
 * overlay it appears in ({@link EvolutionOptionOverlay#loadOptionKeys()} vs
 * {@link EvolutionOptionOverlay#saveOptionKeys()}), matching the two-phase shape of
 * {@code buildOptionKeys()} — one option may legitimately appear in both.
 */
public final class OptionKeyDefinition {

	private final String name;
	private final String literal;
	private final OptionDataType dataType;

	public OptionKeyDefinition(String name, String literal, OptionDataType dataType) {
		this.name = name;
		this.literal = literal;
		this.dataType = dataType;
	}

	/** A definition taking its name and literal from a {@link LoadOptionKeyType} constant. */
	public static OptionKeyDefinition of(LoadOptionKeyType type, OptionDataType dataType) {
		return new OptionKeyDefinition(type.getName(), type.getLiteral(), dataType);
	}

	/** A definition taking its name and literal from a {@link SaveOptionKeyType} constant. */
	public static OptionKeyDefinition of(SaveOptionKeyType type, OptionDataType dataType) {
		return new OptionKeyDefinition(type.getName(), type.getLiteral(), dataType);
	}

	public String getName() {
		return name;
	}

	public String getLiteral() {
		return literal;
	}

	public OptionDataType getDataType() {
		return dataType;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof OptionKeyDefinition)) {
			return false;
		}
		OptionKeyDefinition other = (OptionKeyDefinition) o;
		return eq(name, other.name) && eq(literal, other.literal) && dataType == other.dataType;
	}

	private static boolean eq(Object a, Object b) {
		return a == null ? b == null : a.equals(b);
	}

	@Override
	public int hashCode() {
		int h = name == null ? 0 : name.hashCode();
		h = 31 * h + (literal == null ? 0 : literal.hashCode());
		h = 31 * h + (dataType == null ? 0 : dataType.hashCode());
		return h;
	}

	@Override
	public String toString() {
		return "OptionKeyDefinition[" + name + " (" + literal + "), " + dataType + "]";
	}
}
