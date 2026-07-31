package com.humanfactor.emf.tools.detect;

import java.util.ArrayList;
import java.util.List;
import com.humanfactor.emf.tools.spec.MigratorSpec;

/**
 * The renames a {@link RenameDetector} found between two Ecore versions — the raw material for
 * {@link MigratorSpec}'s declared rename maps. A detection is a <em>suggestion</em>: it is meant to
 * be reviewed, then applied to a spec with {@link #applyTo(MigratorSpec)} so the generated copier
 * declares the renames instead of dropping the renamed members.
 *
 * <p>Deliberately holds only class and feature renames (what the copier's rename map consumes);
 * feature <em>moves</em> along the hierarchy are handled transparently by name-matching and need no
 * declaration, so they are not carried here.
 */
public final class DetectedRenames {

	/** A class rename: {@code oldName} → {@code newName}. */
	public static final class ClassRename {
		private final String oldName;
		private final String newName;

		public ClassRename(String oldName, String newName) {
			this.oldName = oldName;
			this.newName = newName;
		}

		public String getOldName() {
			return oldName;
		}

		public String getNewName() {
			return newName;
		}
	}

	/** A feature rename on a source class: {@code eClassName.oldName} → {@code newName}. */
	public static final class FeatureRename {
		private final String eClassName;
		private final String oldName;
		private final String newName;

		public FeatureRename(String eClassName, String oldName, String newName) {
			this.eClassName = eClassName;
			this.oldName = oldName;
			this.newName = newName;
		}

		public String getEClassName() {
			return eClassName;
		}

		public String getOldName() {
			return oldName;
		}

		public String getNewName() {
			return newName;
		}
	}

	private final List<ClassRename> classRenames = new ArrayList<ClassRename>();
	private final List<FeatureRename> featureRenames = new ArrayList<FeatureRename>();

	public DetectedRenames addClassRename(String oldName, String newName) {
		classRenames.add(new ClassRename(oldName, newName));
		return this;
	}

	public DetectedRenames addFeatureRename(String eClassName, String oldName, String newName) {
		featureRenames.add(new FeatureRename(eClassName, oldName, newName));
		return this;
	}

	public List<ClassRename> getClassRenames() {
		return classRenames;
	}

	public List<FeatureRename> getFeatureRenames() {
		return featureRenames;
	}

	public boolean isEmpty() {
		return classRenames.isEmpty() && featureRenames.isEmpty();
	}

	public int size() {
		return classRenames.size() + featureRenames.size();
	}

	/** Declares every detected rename on {@code spec} (bakes them into the generated copier). */
	public void applyTo(MigratorSpec spec) {
		for (ClassRename rename : classRenames) {
			spec.addClassRename(rename.getOldName(), rename.getNewName());
		}
		for (FeatureRename rename : featureRenames) {
			spec.addFeatureRename(rename.getEClassName(), rename.getOldName(), rename.getNewName());
		}
	}

	/** A human-readable summary of the detected renames, one per line. */
	public String render() {
		if (isEmpty()) {
			return "  (no renames detected)";
		}
		StringBuilder sb = new StringBuilder();
		for (ClassRename rename : classRenames) {
			sb.append("  class    ").append(rename.getOldName()).append(" -> ").append(rename.getNewName())
					.append("\n");
		}
		for (FeatureRename rename : featureRenames) {
			sb.append("  feature  ").append(rename.getEClassName()).append('.').append(rename.getOldName())
					.append(" -> ").append(rename.getNewName()).append("\n");
		}
		return sb.toString();
	}
}
