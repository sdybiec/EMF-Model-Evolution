package com.humanfactor.emf.tools.detect;

import java.io.IOException;
import java.nio.file.Path;

import com.humanfactor.emf.tools.detect.SchemaDelta.Change;
import com.humanfactor.emf.tools.detect.SchemaDelta.ChangeKind;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.engine.SchemaDiffEngine;

/**
 * The default {@link RenameDetector}: the {@link SchemaDiffEngine}'s built-in rename pass — a
 * conservative, exact-signature 1:1 pairing of removed/added members (a class renamed when its
 * feature set is identical, a feature renamed when exactly one removed and one added share a
 * type/multiplicity/containment signature). No EMF dependency; always on the classpath.
 *
 * <p>Registered for {@link java.util.ServiceLoader} via
 * {@code META-INF/services/com.humanfactor.emf.tools.detect.RenameDetector}.
 */
public final class HeuristicRenameDetector implements RenameDetector {

	private static final String RENAMED_FROM = "renamed from ";

	public String name() {
		return "heuristic";
	}

	public DetectedRenames detect(Path sourceEcore, Path targetEcore) throws ScaffoldException, IOException {
		SchemaDelta delta = SchemaDiffEngine.diff(sourceEcore, targetEcore, true);
		DetectedRenames renames = new DetectedRenames();
		for (Change change : delta.getChanges()) {
			if (change.getKind() == ChangeKind.CLASS_RENAMED) {
				String oldName = oldNameFrom(change);
				if (oldName != null) {
					renames.addClassRename(oldName, change.getClassifier());
				}
			} else if (change.getKind() == ChangeKind.FEATURE_RENAMED) {
				String oldName = oldNameFrom(change);
				if (oldName != null) {
					renames.addFeatureRename(change.getClassifier(), oldName, change.getMember());
				}
			}
		}
		return renames;
	}

	/** The old name a rename change carries in its {@code "renamed from X"} detail. */
	private static String oldNameFrom(Change change) {
		String detail = change.getDetail();
		return (detail != null && detail.startsWith(RENAMED_FROM)) ? detail.substring(RENAMED_FROM.length()) : null;
	}
}
