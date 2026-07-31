package com.humanfactor.emf.tools.scaffold;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;

/**
 * The fixed skeleton every generated {@code pom.xml} opens with — the {@code <?xml>}/{@code <project>} preamble
 * and the {@code <parent>} back-reference to the reactor root — which the scaffold renderers each hand-rolled with
 * the same {@code sb.append(...)} snippets. Emits byte-for-byte what those methods emitted; callers append the
 * body (artifactId, packaging, dependencies, build) after these primitives.
 */
final class PomBuilder {

	private PomBuilder() {
	}

	/** The {@code <?xml>}/{@code <project>} header through {@code <modelVersion>4.0.0</modelVersion>} (trailing blank line). */
	static void preamble(StringBuilder sb) {
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<project xmlns=\"http://maven.apache.org/POM/4.0.0\"\n");
		sb.append("         xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n");
		sb.append("         xsi:schemaLocation=\"http://maven.apache.org/POM/4.0.0 "
				+ "http://maven.apache.org/xsd/maven-4.0.0.xsd\">\n");
		sb.append("  <modelVersion>4.0.0</modelVersion>\n\n");
	}

	/** The {@code <parent>} block pointing a child pom at the reactor root ({@code 1.0.0-SNAPSHOT}). */
	static void parent(StringBuilder sb, EModelProjectSpec spec) {
		sb.append("  <parent>\n");
		sb.append("    <groupId>").append(spec.getGroupId()).append("</groupId>\n");
		sb.append("    <artifactId>").append(spec.getArtifactId()).append("</artifactId>\n");
		sb.append("    <version>1.0.0-SNAPSHOT</version>\n");
		sb.append("  </parent>\n\n");
	}
}
