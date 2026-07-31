package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import com.humanfactor.emf.tools.detect.DetectedRenames;
import com.humanfactor.emf.tools.detect.MergingRenameDetector;
import com.humanfactor.emf.tools.detect.RenameDetector;

/**
 * The merge detector unions its delegates' renames and de-duplicates by source identity, with the
 * first delegate winning a conflict. Uses in-memory fakes so the union/dedup logic is tested without
 * a real diff (the heuristic + compare integration is covered in emodel-tools-compare).
 */
class MergingRenameDetectorTest {

	/** A fake detector returning a fixed result, ignoring its inputs. */
	private static RenameDetector fake(String name, DetectedRenames result) {
		return new RenameDetector() {
			public String name() {
				return name;
			}

			public DetectedRenames detect(Path sourceEcore, Path targetEcore) {
				return result;
			}
		};
	}

	@Test
	void unionsDistinctRenamesFromEachDelegate() throws Exception {
		DetectedRenames a = new DetectedRenames().addClassRename("Patron", "Member")
				.addFeatureRename("Book", "isbn", "isbnNumber");
		DetectedRenames b = new DetectedRenames().addFeatureRename("Book", "pages", "pageCount");

		DetectedRenames merged = new MergingRenameDetector(Arrays.asList(fake("a", a), fake("b", b)))
				.detect(null, null);

		assertEquals(1, merged.getClassRenames().size());
		assertEquals(2, merged.getFeatureRenames().size(), "Book.isbn and Book.pages from the two delegates");
	}

	@Test
	void dedupesRenamesFoundByBothWithFirstWinningAConflict() throws Exception {
		DetectedRenames first = new DetectedRenames().addClassRename("Patron", "Member")
				.addFeatureRename("Book", "isbn", "isbnNumber");
		DetectedRenames second = new DetectedRenames()
				.addClassRename("Patron", "Subscriber") // conflict on source Patron
				.addFeatureRename("Book", "isbn", "isbnNumber"); // exact duplicate

		DetectedRenames merged = new MergingRenameDetector(Arrays.asList(fake("first", first), fake("second", second)))
				.detect(null, null);

		assertEquals(1, merged.getClassRenames().size(), "one class rename after dedup");
		assertEquals("Member", merged.getClassRenames().get(0).getNewName(), "first delegate wins the conflict");
		assertEquals(1, merged.getFeatureRenames().size(), "the duplicate feature rename collapses");
	}

	@Test
	void allSelectsTheMergingDetector() throws Exception {
		RenameDetector detector = RenameDetector.forName("all");
		assertEquals("all", detector.name());
		// With only tools-core on the classpath, "all" merges the single heuristic detector.
		assertEquals(MergingRenameDetector.class, detector.getClass());
	}
}
