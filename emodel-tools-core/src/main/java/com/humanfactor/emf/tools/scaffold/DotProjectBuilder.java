package com.humanfactor.emf.tools.scaffold;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds an Eclipse {@code .project} ({@code projectDescription}) from a name plus ordered build commands and
 * natures — the fixed skeleton the five scaffold variants (Maven m2e, PDE, Tycho-PDE, plain, feature) each
 * hand-rolled with the same {@code <buildCommand>}/{@code <nature>} string snippets. Renders byte-for-byte what
 * those methods emitted; callers just declare which builders/natures in which order.
 */
final class DotProjectBuilder {

	private final String name;
	private final List<String> builders = new ArrayList<String>();
	private final List<String> natures = new ArrayList<String>();

	DotProjectBuilder(String name) {
		this.name = name;
	}

	DotProjectBuilder builder(String builderId) {
		builders.add(builderId);
		return this;
	}

	DotProjectBuilder nature(String natureId) {
		natures.add(natureId);
		return this;
	}

	String render() {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<projectDescription>\n");
		sb.append("\t<name>").append(name).append("</name>\n");
		sb.append("\t<comment></comment>\n");
		sb.append("\t<projects></projects>\n");
		sb.append("\t<buildSpec>\n");
		for (String builderId : builders) {
			sb.append("\t\t<buildCommand>\n\t\t\t<name>").append(builderId)
					.append("</name>\n\t\t\t<arguments></arguments>\n\t\t</buildCommand>\n");
		}
		sb.append("\t</buildSpec>\n");
		sb.append("\t<natures>\n");
		for (String natureId : natures) {
			sb.append("\t\t<nature>").append(natureId).append("</nature>\n");
		}
		sb.append("\t</natures>\n");
		sb.append("</projectDescription>\n");
		return sb.toString();
	}
}
