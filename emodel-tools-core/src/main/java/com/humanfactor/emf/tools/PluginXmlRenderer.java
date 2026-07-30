package com.humanfactor.emf.tools;

/**
 * Projects a canonical {@code plugin.xml} from a {@link PluginXmlModel} — a <b>pure function</b>: the same
 * model always renders byte-for-byte identically, with no DOM round-trip to reflow whitespace and no
 * per-edit "have I already added this?" bookkeeping. Idempotency and stability are properties of the render
 * itself, which is what retires the whitespace / attribute-ordering / duplicate-registration class of bugs
 * that the imperative {@code EvolutionWiringEngine} edits produced. See
 * {@code docs/EModel-V2-Model-Driven-Generation-Design.md} §5.
 *
 * <p>The layout is fixed and canonical: header, then generated_packages, then each dynamic_package with its
 * paired XMI content_parser, then the single emodel_migrator extension holding every migrator, then the
 * emodel_evolution terminal. Attributes are emitted in a fixed, readable order. JDK-only.
 */
public final class PluginXmlRenderer {

	private static final String HEADER = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?eclipse version=\"3.0\"?>\n";
	private static final String XMI_RESOURCE_FACTORY = "org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl";

	private PluginXmlRenderer() {
	}

	public static String render(PluginXmlModel model) {
		StringBuilder sb = new StringBuilder(HEADER);
		sb.append("<plugin>\n");

		for (PluginXmlModel.GeneratedPackage gp : model.generatedPackages()) {
			sb.append("   <extension point=\"").append(EvolutionWiringEngine.GENERATED_PACKAGE_POINT).append("\">\n");
			sb.append("      <package uri=\"").append(esc(gp.nsUri())).append("\" class=\"").append(esc(gp.className()))
					.append("\"");
			if (present(gp.genModel())) {
				sb.append(" genModel=\"").append(esc(gp.genModel())).append("\"");
			}
			sb.append("/>\n");
			sb.append("   </extension>\n");
		}

		for (PluginXmlModel.DynamicPackage dp : model.dynamicPackages()) {
			sb.append("   <extension");
			if (present(dp.extensionId())) {
				sb.append(" id=\"").append(esc(dp.extensionId())).append("\"");
			}
			sb.append(" point=\"").append(EvolutionWiringEngine.DYNAMIC_PACKAGE_POINT).append("\">\n");
			sb.append("      <resource location=\"").append(esc(dp.location())).append("\" uri=\"").append(esc(dp.nsUri()))
					.append("\"/>\n");
			sb.append("   </extension>\n");
			// The paired content_parser is implied by the dynamic_package — always emitted, never modelled separately.
			sb.append("   <extension point=\"").append(EvolutionWiringEngine.CONTENT_PARSER_POINT).append("\">\n");
			sb.append("      <parser class=\"").append(XMI_RESOURCE_FACTORY).append("\" contentTypeIdentifier=\"")
					.append(esc(dp.nsUri())).append("\"/>\n");
			sb.append("   </extension>\n");
		}

		if (!model.migrators().isEmpty()) {
			sb.append("   <extension point=\"").append(EvolutionWiringEngine.MIGRATOR_POINT).append("\">\n");
			for (PluginXmlModel.Migrator m : model.migrators()) {
				sb.append("      <migrator migrator=\"").append(esc(m.migratorClass())).append("\" source-package-uri=\"")
						.append(esc(m.sourcePackageUri())).append("\" target-package-uri=\"")
						.append(esc(m.targetPackageUri())).append("\"/>\n");
			}
			sb.append("   </extension>\n");
		}

		if (model.terminal() != null) {
			sb.append("   <extension point=\"").append(EvolutionWiringEngine.EVOLUTION_POINT).append("\">\n");
			sb.append("      <resource location=\"").append(esc(model.terminal().location())).append("\" uri=\"")
					.append(esc(model.terminal().nsUri())).append("\"/>\n");
			sb.append("   </extension>\n");
		}

		sb.append("</plugin>\n");
		return sb.toString();
	}

	private static boolean present(String value) {
		return value != null && !value.isEmpty();
	}

	/** Escapes the five XML entities in an attribute value (nsURIs rarely need it, but {@code &} can appear). */
	private static String esc(String value) {
		if (value == null) {
			return "";
		}
		StringBuilder sb = new StringBuilder(value.length());
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			switch (c) {
			case '&':
				sb.append("&amp;");
				break;
			case '<':
				sb.append("&lt;");
				break;
			case '>':
				sb.append("&gt;");
				break;
			case '"':
				sb.append("&quot;");
				break;
			case '\'':
				sb.append("&apos;");
				break;
			default:
				sb.append(c);
			}
		}
		return sb.toString();
	}
}
