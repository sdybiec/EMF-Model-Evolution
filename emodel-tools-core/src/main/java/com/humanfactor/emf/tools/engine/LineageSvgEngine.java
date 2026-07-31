package com.humanfactor.emf.tools.engine;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.humanfactor.emf.tools.engine.LineageOverviewEngine.Badge;
import com.humanfactor.emf.tools.engine.LineageOverviewEngine.Overview;
import com.humanfactor.emf.tools.engine.LineageOverviewEngine.Step;

/**
 * Renders a project's {@link Overview} as a standalone <b>SVG</b> lineage diagram: a horizontal chain
 * of version nodes joined by arrows labelled with each step's status badge and a test tick, in the
 * Cambium badge palette. A scalable alternative to the Mermaid export (which needs a Mermaid renderer):
 * the SVG opens directly in a browser or an SVG viewer. JDK-only, so it is unit-tested and the SWT view
 * stays a thin caller.
 */
public final class LineageSvgEngine {

	private static final int PAD = 24;
	private static final int NODE_W = 120;
	private static final int NODE_H = 40;
	private static final int GAP = 72;
	private static final int ROW_Y = 70;

	private LineageSvgEngine() {
	}

	/** Badge -> fill colour (the four badge colours the Lineage view uses). */
	private static String colour(Badge badge) {
		switch (badge) {
		case OK:
			return "#2E9E7B";
		case STUB:
			return "#3E7FB5";
		case GAP:
			return "#E0A32E";
		default:
			return "#D64545";
		}
	}

	public static String generate(Overview overview) {
		List<String> versions = overview.getVersions();
		Map<String, Step> stepByTo = new HashMap<String, Step>();
		for (Step step : overview.getSteps()) {
			stepByTo.put(step.getTo(), step);
		}

		int count = Math.max(versions.size(), 1);
		int width = PAD * 2 + count * NODE_W + (count - 1) * GAP;
		int height = ROW_Y + NODE_H + 60;

		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(width).append("\" height=\"")
				.append(height).append("\" font-family=\"sans-serif\">\n");
		sb.append("  <text x=\"").append(PAD).append("\" y=\"32\" font-size=\"18\" font-weight=\"bold\">")
				.append(escape(overview.getModelName())).append(" lineage</text>\n");
		sb.append("  <text x=\"").append(PAD).append("\" y=\"52\" font-size=\"12\" fill=\"#8F8474\">")
				.append(versions.size()).append(" version(s), ")
				.append(overview.isIntegrityClean() ? "integrity OK"
						: overview.getIntegrityViolations() + " integrity violation(s)")
				.append("</text>\n");

		for (int i = 0; i < versions.size(); i++) {
			String version = versions.get(i);
			int x = PAD + i * (NODE_W + GAP);
			Step step = stepByTo.get(version);
			String stroke = step != null ? colour(step.getBadge()) : "#9C907E";

			if (i > 0) {
				int arrowFrom = x - GAP;
				int y = ROW_Y + NODE_H / 2;
				sb.append("  <line x1=\"").append(arrowFrom).append("\" y1=\"").append(y).append("\" x2=\"")
						.append(x - 6).append("\" y2=\"").append(y).append("\" stroke=\"").append(stroke)
						.append("\" stroke-width=\"2\"/>\n");
				sb.append("  <polygon points=\"").append(x - 6).append(',').append(y - 4).append(' ').append(x)
						.append(',').append(y).append(' ').append(x - 6).append(',').append(y + 4).append("\" fill=\"")
						.append(stroke).append("\"/>\n");
				if (step != null) {
					int mid = arrowFrom + GAP / 2;
					sb.append("  <text x=\"").append(mid).append("\" y=\"").append(y - 8)
							.append("\" font-size=\"10\" text-anchor=\"middle\" fill=\"").append(stroke).append("\">")
							.append(step.getBadge().name()).append("</text>\n");
					sb.append("  <text x=\"").append(mid).append("\" y=\"").append(y + 16)
							.append("\" font-size=\"10\" text-anchor=\"middle\" fill=\"#8F8474\">")
							.append(step.isTestExists() ? "test ✓" : "no test").append("</text>\n");
				}
			}

			sb.append("  <rect x=\"").append(x).append("\" y=\"").append(ROW_Y).append("\" width=\"").append(NODE_W)
					.append("\" height=\"").append(NODE_H).append("\" rx=\"6\" fill=\"#F2EEE8\" stroke=\"")
					.append(stroke).append("\" stroke-width=\"2\"/>\n");
			sb.append("  <text x=\"").append(x + NODE_W / 2).append("\" y=\"").append(ROW_Y + NODE_H / 2 + 4)
					.append("\" font-size=\"13\" text-anchor=\"middle\">").append(escape(version)).append("</text>\n");
		}

		sb.append("</svg>\n");
		return sb.toString();
	}

	private static String escape(String s) {
		if (s == null) {
			return "";
		}
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
