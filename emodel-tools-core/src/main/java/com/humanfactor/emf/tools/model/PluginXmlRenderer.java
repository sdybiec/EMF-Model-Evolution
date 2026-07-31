package com.humanfactor.emf.tools.model;
import com.humanfactor.emf.tools.engine.EvolutionWiringEngine;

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
	private static final String CLEAN_SKELETON = HEADER + "<plugin>\n</plugin>\n";
	private static final String XMI_RESOURCE_FACTORY = "org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl";

	/** The extension points the framework owns — the ones a reconcile replaces, leaving all others untouched. */
	private static final String[] MANAGED_POINTS = {
			EvolutionWiringEngine.GENERATED_PACKAGE_POINT, EvolutionWiringEngine.DYNAMIC_PACKAGE_POINT,
			EvolutionWiringEngine.CONTENT_PARSER_POINT, EvolutionWiringEngine.MIGRATOR_POINT,
			EvolutionWiringEngine.EVOLUTION_POINT };

	private PluginXmlRenderer() {
	}

	/** A complete, canonical {@code plugin.xml} for {@code model} — for a framework-owned (green-field) file. */
	public static String render(PluginXmlModel model) {
		return HEADER + "<plugin>\n" + renderExtensions(model) + "</plugin>\n";
	}

	/**
	 * <b>Preservation-aware</b> projection: re-renders only the framework-managed extensions of {@code
	 * existingContent} from {@code model}, leaving every other extension, comment, and byte in place. This is
	 * how the projection replaces {@code EvolutionWiringEngine}'s in-place edits without breaking that class's
	 * standing guarantee that unrelated extensions and comments survive — the managed extensions are stripped
	 * and the canonical block spliced back before {@code </plugin>}; foreign content is untouched. A file with
	 * no {@code </plugin>} (or {@code null}) is treated as a fresh, clean skeleton. Idempotent: reconciling an
	 * already-reconciled file with the same model reproduces it.
	 */
	public static String reconcile(String existingContent, PluginXmlModel model) {
		String content = (existingContent == null || existingContent.indexOf("</plugin>") < 0)
				? CLEAN_SKELETON : existingContent;
		String foreignPreserved = stripManagedExtensions(content);
		return insertBeforePluginClose(foreignPreserved, renderExtensions(model));
	}

	/**
	 * Removes every {@code <extension>} declaring a framework-managed point, preserving all other content —
	 * including a self-closed foreign extension immediately before a managed one. The {@code point="…"} is
	 * required to sit inside the SAME opening tag: {@code [^>]*?} cannot cross the tag-closing {@code >}, so the
	 * match can never span from one extension into the next (the bug a {@code (?!</extension>)} guard has when a
	 * self-closed extension carries no {@code </extension>} boundary). Both the paired {@code >…</extension>} and
	 * self-closed {@code /&gt;} forms are matched.
	 */
	static String stripManagedExtensions(String content) {
		String result = content;
		for (String point : MANAGED_POINTS) {
			java.util.regex.Pattern p = java.util.regex.Pattern.compile("(?s)[ \\t]*<extension\\b[^>]*?\\bpoint=\""
					+ java.util.regex.Pattern.quote(point) + "\"[^>]*?(?:/>|>.*?</extension>)\\n?");
			result = p.matcher(result).replaceAll("");
		}
		return result;
	}

	private static String insertBeforePluginClose(String content, String block) {
		int close = content.lastIndexOf("</plugin>");
		int lineStart = content.lastIndexOf('\n', close) + 1;
		return content.substring(0, lineStart) + block + content.substring(lineStart);
	}

	/** The canonical managed-extension block (no header / {@code <plugin>} wrapper) — for a reconcile splice. */
	public static String renderExtensions(PluginXmlModel model) {
		StringBuilder sb = new StringBuilder();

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
