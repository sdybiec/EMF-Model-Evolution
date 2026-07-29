package com.humanfactor.emf.util.projectmap.standalone;

import java.util.jar.JarFile;

import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Shared base for the SAX handlers that walk a {@code plugin.xml} looking for a single extension point and read
 * one leaf element per declaration. Every handler hand-rolled the same depth-tracking machinery — count into
 * {@code <plugin>}, then {@code <extension point="…">}, note whether the point matched, then react to the
 * leaf element — differing only in <em>which</em> extension point, <em>which</em> leaf tag, and what to do with
 * the matched element's attributes. Those three are the abstract hooks; the traversal lives here once.
 */
abstract class PluginExtensionHandler extends DefaultHandler {

	public static final String pluginTag = "plugin";
	public static final String extensionTag = "extension";
	public static final String pointTag = "point";

	protected final JarFile jarFile;
	protected final IProjectDescriptor.Internal projectDescriptor;

	private int pluginCount = 0;
	private int extensionCount = 0;
	private int entryCount = 0;
	private boolean inPoint = false;

	protected PluginExtensionHandler(JarFile jarFile, IProjectDescriptor.Internal projectDescriptor) {
		this.jarFile = jarFile;
		this.projectDescriptor = projectDescriptor;
	}

	/** The extension point id (the {@code <extension point="…">} value) this handler reacts to. */
	protected abstract String extensionPointId();

	/** The leaf element name, inside a matched extension, whose attributes carry one declaration. */
	protected abstract String entryTag();

	/** Reads one matched leaf element — called once per {@link #entryTag()} inside the target extension point. */
	protected abstract void handleEntry(Attributes attributes);

	@Override
	public void endElement(String uri, String localName, String qName) throws SAXException {
		if (pluginCount == 1) {
			if (pluginTag.equals(qName)) {
				pluginCount--;
			}
			if (extensionCount == 1) {
				if (extensionTag.equals(qName)) {
					extensionCount--;
				}
				if (entryCount == 1) {
					if (entryTag().equals(qName)) {
						entryCount--;
					}
				}
			}
		}
	}

	@Override
	public void startElement(String uri, String localName, String qName, Attributes attributes) {
		if (pluginCount == 0) {
			if (pluginTag.equals(qName)) {
				pluginCount++;
			}
		} else if (pluginCount == 1) {
			if ((extensionCount == 0) && extensionTag.equals(qName)) {
				extensionCount++;
				inPoint = extensionPointId().equals(attributes.getValue(pointTag));
			} else if ((extensionCount == 1) && inPoint) {
				if ((entryCount == 0) && entryTag().equals(qName)) {
					entryCount++;
					handleEntry(attributes);
				}
			}
		}
	}
}
