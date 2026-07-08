package com.humanfactor.emf.emodel.manager.test;

import org.eclipse.emf.common.util.Diagnostic;

import com.humanfactor.emf.emodel.manager.test.model.library240.Book;
import com.humanfactor.emf.emodel.manager.test.model.library240.LibraryFactory;
import com.humanfactor.emf.emodel.manager.test.model.library240.Writer;
import com.humanfactor.emf.upgrade.MigrationValidator;
import com.humanfactor.emf.upgrade.ModelValidationException;
import com.humanfactor.emf.upgrade.ValidationPolicy;

import junit.framework.TestCase;

/**
 * The post-migration validation stage over the generated {@code library240} model. A Book with
 * no author is invalid ({@code author} is required, {@code lowerBound=1}); a Book with one is
 * valid. This exercises {@link MigrationValidator} + {@link ValidationPolicy} directly.
 */
public class MigrationValidatorTest extends TestCase {

	private Book bookWithoutAuthor() {
		return LibraryFactory.eINSTANCE.createBook(); // author unset -> invalid
	}

	private Book bookWithAuthor() {
		Book book = LibraryFactory.eINSTANCE.createBook();
		Writer writer = LibraryFactory.eINSTANCE.createWriter();
		writer.setFirstName("Ada");
		book.setAuthor(writer);
		return book;
	}

	public void testStrictThrowsOnInvalidModel() {
		MigrationValidator validator = new MigrationValidator().setPolicy(ValidationPolicy.STRICT);
		try {
			validator.validate(bookWithoutAuthor());
			fail("STRICT validation should throw on a model with a required feature unset");
		} catch (ModelValidationException expected) {
			assertNotNull("carries the diagnostic", expected.getDiagnostic());
			assertEquals(Diagnostic.ERROR, expected.getDiagnostic().getSeverity());
		}
	}

	public void testWarnRecordsButDoesNotThrow() throws Exception {
		MigrationValidator validator = new MigrationValidator().setPolicy(ValidationPolicy.WARN);
		Diagnostic diagnostic = validator.validate(bookWithoutAuthor());
		assertEquals("WARN still detects the error", Diagnostic.ERROR, diagnostic.getSeverity());
		assertSame(diagnostic, validator.getLastDiagnostic());
	}

	public void testValidModelPassesUnderStrict() throws Exception {
		MigrationValidator validator = new MigrationValidator().setPolicy(ValidationPolicy.STRICT);
		Diagnostic diagnostic = validator.validate(bookWithAuthor());
		assertTrue("a book with an author is valid", diagnostic.getSeverity() != Diagnostic.ERROR);
	}

	public void testOffSkipsValidation() throws Exception {
		MigrationValidator validator = new MigrationValidator().setPolicy(ValidationPolicy.OFF);
		assertNull("OFF does not validate, even an invalid model", validator.validate(bookWithoutAuthor()));
	}
}
