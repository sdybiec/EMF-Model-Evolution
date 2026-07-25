package com.humanfactor.emf.emodel.evolutionbuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.humanfactor.emf.emodel.LoadOptionKeyType;
import com.humanfactor.emf.emodel.OptionDataType;
import com.humanfactor.emf.emodel.SaveOptionKeyType;

/**
 * The framework's baseline {@link EvolutionOptionOverlay}: the load/save options that every generated
 * evolution has always carried, lifted verbatim out of {@code AbstractEvolutionBuilder}'s hardcoded
 * {@code createLoadOptionKeys()}/{@code createSaveOptionKeys()} into data. The lists — contents and
 * order — mirror the former code exactly, so the merged {@code OptionKey} set is unchanged (locked by
 * {@code EvolutionOptionOverlayTest}). A model that needs different options overrides
 * {@link AbstractEvolutionBuilder#getOptionOverlay()} rather than editing this default.
 */
public final class DefaultEvolutionOptionOverlay implements EvolutionOptionOverlay {

	public static final DefaultEvolutionOptionOverlay INSTANCE = new DefaultEvolutionOptionOverlay();

	private final List<OptionKeyDefinition> loadKeys;
	private final List<OptionKeyDefinition> saveKeys;

	private DefaultEvolutionOptionOverlay() {
		List<OptionKeyDefinition> load = new ArrayList<OptionKeyDefinition>();
		load.add(OptionKeyDefinition.of(LoadOptionKeyType.OPTION_DOM_USE_NAMESPACES_IN_SCOPE, OptionDataType.BOOLEAN));
		load.add(OptionKeyDefinition.of(LoadOptionKeyType.OPTION_LAX_FEATURE_PROCESSING, OptionDataType.BOOLEAN));
		load.add(OptionKeyDefinition.of(LoadOptionKeyType.OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS,
				OptionDataType.BOOLEAN));
		load.add(OptionKeyDefinition.of(LoadOptionKeyType.OPTION_RECORD_UNKNOWN_FEATURE, OptionDataType.BOOLEAN));
		load.add(OptionKeyDefinition.of(LoadOptionKeyType.OPTION_USE_ENCODED_ATTRIBUTE_STYLE, OptionDataType.BOOLEAN));
		load.add(OptionKeyDefinition.of(LoadOptionKeyType.OPTION_USE_LEXICAL_HANDLER, OptionDataType.BOOLEAN));
		load.add(OptionKeyDefinition.of(LoadOptionKeyType.OPTION_DEFER_ATTACHMENT, OptionDataType.BOOLEAN));
		load.add(OptionKeyDefinition.of(LoadOptionKeyType.OPTION_DEFER_IDREF_RESOLUTION, OptionDataType.BOOLEAN));
		load.add(OptionKeyDefinition.of(LoadOptionKeyType.OPTION_USE_DEPRECATED_METHODS, OptionDataType.BOOLEAN));
		load.add(OptionKeyDefinition.of(LoadOptionKeyType.OPTION_DISABLE_NOTIFY, OptionDataType.BOOLEAN));
		this.loadKeys = Collections.unmodifiableList(load);

		List<OptionKeyDefinition> save = new ArrayList<OptionKeyDefinition>();
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_ENCODING, OptionDataType.STRING));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_XML_VERSION, OptionDataType.STRING));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_PROCESS_DANGLING_HREF, OptionDataType.STRING));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_KEEP_DEFAULT_CONTENT, OptionDataType.BOOLEAN));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_SAVE_TYPE_INFORMATION, OptionDataType.BOOLEAN));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_USE_ENCODED_ATTRIBUTE_STYLE, OptionDataType.BOOLEAN));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_DECLARE_XML, OptionDataType.BOOLEAN));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_FORMATTED, OptionDataType.BOOLEAN));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_SAVE_DOCTYPE, OptionDataType.BOOLEAN));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_SCHEMA_LOCATION, OptionDataType.BOOLEAN));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_SCHEMA_LOCATION_IMPLEMENTATION,
				OptionDataType.BOOLEAN));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_SKIP_ESCAPE, OptionDataType.BOOLEAN));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_SKIP_ESCAPE_URI, OptionDataType.BOOLEAN));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_CONFIGURATION_CACHE, OptionDataType.BOOLEAN));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_USE_FILE_BUFFER, OptionDataType.BOOLEAN));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_LINE_WIDTH, OptionDataType.INTEGER));
		save.add(OptionKeyDefinition.of(SaveOptionKeyType.OPTION_FLUSH_THRESHOLD, OptionDataType.INTEGER));
		this.saveKeys = Collections.unmodifiableList(save);
	}

	@Override
	public List<OptionKeyDefinition> loadOptionKeys() {
		return loadKeys;
	}

	@Override
	public List<OptionKeyDefinition> saveOptionKeys() {
		return saveKeys;
	}
}
