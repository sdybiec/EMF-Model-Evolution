package com.humanfactor.emf.emodel.evolutionbuilder;

import com.humanfactor.emf.emodel.LoadOptionKeyType;
import com.humanfactor.emf.emodel.OptionDataType;
import com.humanfactor.emf.emodel.SaveOptionKeyType;

/**
 * An immutable, framework-model-free declaration of one <em>applied</em> {@code ResourceFactory} option: an
 * {@link OptionKeyDefinition}'s identity ({@code name} / {@code literal} / {@code dataType}) plus the
 * {@code value} to use at load/save. Where an {@link OptionKeyDefinition} declares that an option
 * <em>exists</em> (the vocabulary an {@link EvolutionOptionOverlay#loadOptionKeys() key list} registers), a
 * {@code SerializationOptionDefinition} declares that an option is <em>set to a value</em> — the data
 * {@link AbstractEvolutionBuilder#createOptions} turns into a {@code SerializationOption} on each version's
 * {@code ResourceDescriptor}, which is what EMF actually applies at load/save.
 *
 * <p>This lifts the load/save option <em>values</em> out of a hand-written {@code createOptions} override and
 * into the authored overlay, alongside the keys — the "authored" layer of the layered authority model (see
 * {@code docs/EModel-Evolution-Authority-Design.md} and §7 of the v2 design). Whether a definition is a
 * <em>load</em> or a <em>save</em> option is carried by which overlay list it appears in
 * ({@link EvolutionOptionOverlay#loadOptions()} vs {@link EvolutionOptionOverlay#saveOptions()}); one option
 * may legitimately be set in both. The builder auto-registers the {@link #keyDefinition() key} a value
 * references, so supplying a value is enough — the key need not also appear in the key list.
 *
 * <p>The {@code value} is the string form; the runtime coerces it to the typed option value per {@code
 * dataType} (a {@code BOOLEAN} {@code "true"} → {@link Boolean#TRUE}, a {@code STRING} verbatim) when it
 * builds the EMF option map — the same {@code getValue()} contract the model's {@code SerializationOption}
 * already carries.
 */
public final class SerializationOptionDefinition {

	private final String name;
	private final String literal;
	private final OptionDataType dataType;
	private final String value;

	public SerializationOptionDefinition(String name, String literal, OptionDataType dataType, String value) {
		this.name = name;
		this.literal = literal;
		this.dataType = dataType;
		this.value = value;
	}

	/** A load/save option set to {@code value}, taking its name and literal from a {@link LoadOptionKeyType} constant. */
	public static SerializationOptionDefinition of(LoadOptionKeyType type, OptionDataType dataType, String value) {
		return new SerializationOptionDefinition(type.getName(), type.getLiteral(), dataType, value);
	}

	/** A load/save option set to {@code value}, taking its name and literal from a {@link SaveOptionKeyType} constant. */
	public static SerializationOptionDefinition of(SaveOptionKeyType type, OptionDataType dataType, String value) {
		return new SerializationOptionDefinition(type.getName(), type.getLiteral(), dataType, value);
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

	public String getValue() {
		return value;
	}

	/** The key half of this option — its identity without the value, for registering the {@code OptionKey}. */
	public OptionKeyDefinition keyDefinition() {
		return new OptionKeyDefinition(name, literal, dataType);
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof SerializationOptionDefinition)) {
			return false;
		}
		SerializationOptionDefinition other = (SerializationOptionDefinition) o;
		return name.equals(other.name) && literal.equals(other.literal) && dataType == other.dataType
				&& (value == null ? other.value == null : value.equals(other.value));
	}

	@Override
	public int hashCode() {
		int result = name.hashCode();
		result = 31 * result + literal.hashCode();
		result = 31 * result + dataType.hashCode();
		result = 31 * result + (value == null ? 0 : value.hashCode());
		return result;
	}

	@Override
	public String toString() {
		return "SerializationOptionDefinition[" + name + "=" + value + "]";
	}
}
