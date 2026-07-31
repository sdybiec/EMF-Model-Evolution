/**
 * <b>Rename detection</b> — the pluggable SPI that spots which classifiers/features were renamed or moved
 * between two schema versions, so a generated migrator can copy across the rename instead of dropping data.
 * <p>
 * {@link com.humanfactor.emf.tools.detect.RenameDetector} is the SPI (discovered by name via
 * {@code ServiceLoader}); {@link com.humanfactor.emf.tools.detect.HeuristicRenameDetector} is the built-in
 * DOM/exact-signature matcher and {@link com.humanfactor.emf.tools.detect.MergingRenameDetector} composes
 * several detectors. A run yields {@link com.humanfactor.emf.tools.detect.DetectedRenames}, which the
 * {@code engine} layer's schema diff folds into a {@link com.humanfactor.emf.tools.detect.SchemaDelta} — the
 * structural difference (added/removed/changed classifiers and features) plus the migration scenarios it implies.
 * The heavier EMF Compare proximity detector lives in the separate {@code emodel-tools-compare} module to keep
 * this one dependency-free.
 */
package com.humanfactor.emf.tools.detect;
