package com.humanfactor.emf.tools.detect;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * A {@link RenameDetector} that runs several delegates and <b>unions</b> what they find — because
 * the {@code heuristic} and {@code compare} detectors are complementary (each catches renames the
 * other misses), running both and merging their results is the most thorough option.
 *
 * <p>Selected with {@code -Demf.matcher=all} (see {@link RenameDetector#forName}). Results are
 * de-duplicated by their <em>source</em> identity — an old class name, or an
 * {@code eClass#oldFeature} pair — so a rename found by both delegates is declared once; when two
 * delegates disagree on the new name for the same source, the first delegate wins (declaring both
 * would emit conflicting copier declarations).
 */
public final class MergingRenameDetector implements RenameDetector {

	private final List<RenameDetector> delegates;

	public MergingRenameDetector(List<RenameDetector> delegates) {
		this.delegates = new ArrayList<RenameDetector>(delegates);
	}

	public String name() {
		return "all";
	}

	public DetectedRenames detect(Path sourceEcore, Path targetEcore) throws ScaffoldException, IOException {
		DetectedRenames merged = new DetectedRenames();
		Set<String> seenClasses = new HashSet<String>();
		Set<String> seenFeatures = new HashSet<String>();
		for (RenameDetector delegate : delegates) {
			DetectedRenames found = delegate.detect(sourceEcore, targetEcore);
			for (DetectedRenames.ClassRename rename : found.getClassRenames()) {
				if (seenClasses.add(rename.getOldName())) {
					merged.addClassRename(rename.getOldName(), rename.getNewName());
				}
			}
			for (DetectedRenames.FeatureRename rename : found.getFeatureRenames()) {
				if (seenFeatures.add(rename.getEClassName() + "#" + rename.getOldName())) {
					merged.addFeatureRename(rename.getEClassName(), rename.getOldName(), rename.getNewName());
				}
			}
		}
		return merged;
	}

	/** The delegate names being merged, for reporting (e.g. {@code "heuristic + compare"}). */
	public String describeDelegates() {
		StringBuilder sb = new StringBuilder();
		for (RenameDetector delegate : delegates) {
			if (sb.length() > 0) {
				sb.append(" + ");
			}
			sb.append(delegate.name());
		}
		return sb.length() == 0 ? "(none)" : sb.toString();
	}
}
