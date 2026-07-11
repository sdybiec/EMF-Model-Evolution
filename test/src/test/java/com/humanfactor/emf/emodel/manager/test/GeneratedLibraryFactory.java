package com.humanfactor.emf.emodel.manager.test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.eclipse.emf.common.util.Diagnostic;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.util.Diagnostician;
import org.eclipse.emf.ecore.util.EcoreUtil;

import com.humanfactor.emf.emodel.test.model.library.Book;
import com.humanfactor.emf.emodel.test.model.library.BookCategory;
import com.humanfactor.emf.emodel.test.model.library.Library;
import com.humanfactor.emf.emodel.test.model.library.LibraryFactory;
import com.humanfactor.emf.emodel.test.model.library.LibraryPackage;
import com.humanfactor.emf.emodel.test.model.library.Writer;
import com.humanfactor.emf.emodel.test.model.person.Gender;
import com.humanfactor.emf.emodel.test.model.person.Person;
import com.humanfactor.emf.emodel.test.model.person.PersonFactory;

/**
 * Builds random-but-valid instances of the current (2.3.0) generated Library model for
 * property-based round-trip testing, and asserts the invariants a 2.3.0 → 2.4.0 migration must
 * preserve on the {@code library240} result. Isolated in its own class so the model-specific
 * imports (which clash with {@code ModelVersionUpgradeTest}'s versioned packages) stay here.
 */
public final class GeneratedLibraryFactory {

	private GeneratedLibraryFactory() {
	}

	/** The nsURI the generated instance serializes with, so the pipeline detects it as 2.3.0. */
	public static String currentNsUri() {
		return LibraryPackage.eINSTANCE.getNsURI();
	}

	/**
	 * A random Library: 0–4 writers, 0–15 books (each with a required author, split randomly
	 * across the FeatureMap borrowed/returned groups), 0–4 patrons, with attribute values that
	 * include empty strings and XML-special characters to exercise serialization.
	 */
	public static EObject generate(Random random) {
		LibraryFactory factory = LibraryFactory.eINSTANCE;
		Library library = factory.createLibrary();
		library.setName(randomString(random, "Library"));

		List<Writer> writers = new ArrayList<Writer>();
		int writerCount = random.nextInt(5);
		for (int i = 0; i < writerCount; i++) {
			Writer writer = factory.createWriter();
			writer.setFirstName(randomString(random, "First"));
			writer.setLastName(randomString(random, "Last"));
			writer.setBirthYear(1700 + random.nextInt(300));
			writer.setDeathYear(writer.getBirthYear() + random.nextInt(100));
			library.getWriters().add(writer);
			writers.add(writer);
		}

		if (!writers.isEmpty()) {
			int bookCount = random.nextInt(16);
			for (int i = 0; i < bookCount; i++) {
				Book book = factory.createBook();
				book.setTitle(randomString(random, "Title"));
				book.setPages(random.nextInt(1200));
				book.setCategory(BookCategory.VALUES.get(random.nextInt(BookCategory.VALUES.size())));
				book.setAuthor(writers.get(random.nextInt(writers.size()))); // sets the Writer.books opposite
				if (random.nextBoolean()) {
					library.getBorrowedBooks().add(book);
				} else {
					library.getReturnedBooks().add(book);
				}
			}
		}

		PersonFactory personFactory = PersonFactory.eINSTANCE;
		int patronCount = random.nextInt(5);
		for (int i = 0; i < patronCount; i++) {
			Person patron = personFactory.createPerson();
			patron.setFirstName(randomString(random, "Pat"));
			patron.setLastName(randomString(random, "Ron"));
			patron.setGender(Gender.VALUES.get(random.nextInt(Gender.VALUES.size())));
			patron.setProfession(randomString(random, "Job"));
			patron.setMemberId(random.nextInt(1_000_000));
			library.getPatrons().add(patron);
		}
		return library;
	}

	/**
	 * A deterministic, <b>size-controlled</b> 2.3.0 instance for performance benchmarking: exactly
	 * {@code writers} writers, {@code booksPerWriter} books per writer (each authored, split
	 * borrowed/returned), and {@code patrons} patrons — object count ≈
	 * {@code 1 + writers * (1 + booksPerWriter) + patrons}. Unlike {@link #generate(Random)} it is
	 * repeatable and scales linearly, so a benchmark can upgrade instances of growing size. Valid for
	 * the 2.3.0 → 2.4.0 migration (every book keeps a required author).
	 */
	public static EObject generateSized(int writers, int booksPerWriter, int patrons) {
		LibraryFactory factory = LibraryFactory.eINSTANCE;
		Library library = factory.createLibrary();
		library.setName("BenchmarkLibrary");

		List<Writer> writerList = new ArrayList<Writer>();
		for (int w = 0; w < writers; w++) {
			Writer writer = factory.createWriter();
			writer.setFirstName("First" + w);
			writer.setLastName("Last" + w);
			writer.setBirthYear(1700 + (w % 300));
			writer.setDeathYear(writer.getBirthYear() + 50);
			library.getWriters().add(writer);
			writerList.add(writer);
		}

		int bookIndex = 0;
		for (Writer writer : writerList) {
			for (int b = 0; b < booksPerWriter; b++) {
				Book book = factory.createBook();
				book.setTitle("Title" + bookIndex);
				book.setPages(100 + (bookIndex % 900));
				book.setCategory(BookCategory.VALUES.get(bookIndex % BookCategory.VALUES.size()));
				book.setAuthor(writer);
				if (bookIndex % 2 == 0) {
					library.getBorrowedBooks().add(book);
				} else {
					library.getReturnedBooks().add(book);
				}
				bookIndex++;
			}
		}

		PersonFactory personFactory = PersonFactory.eINSTANCE;
		for (int p = 0; p < patrons; p++) {
			Person patron = personFactory.createPerson();
			patron.setFirstName("Pat" + p);
			patron.setLastName("Ron" + p);
			patron.setGender(Gender.VALUES.get(p % Gender.VALUES.size()));
			patron.setProfession("Job" + p);
			patron.setMemberId(p);
			library.getPatrons().add(patron);
		}
		return library;
	}

	/**
	 * Asserts the properties a 2.3.0 → 2.4.0 migration must hold for any instance: the two book
	 * containments merge without loss, writers/patrons are preserved, {@code pages} is carried
	 * across as its string form, every book keeps a (required) author, the result validates, and
	 * no reference dangles.
	 */
	public static void assertMigrated(int seed, EObject sourceObject, EObject upgradedObject) {
		Library source = (Library) sourceObject;
		com.humanfactor.emf.emodel.manager.test.model.library240.Library upgraded =
				(com.humanfactor.emf.emodel.manager.test.model.library240.Library) upgradedObject;

		String at = " [seed=" + seed + "]";
		int sourceBooks = source.getBorrowedBooks().size() + source.getReturnedBooks().size();
		check(upgraded.getBooks().size() == sourceBooks,
				"book count preserved by the merge: " + sourceBooks + " -> " + upgraded.getBooks().size() + at);
		check(upgraded.getWriters().size() == source.getWriters().size(), "writer count preserved" + at);
		check(upgraded.getPatrons().size() == source.getPatrons().size(), "patron count preserved" + at);

		// pages retyped EInt -> EString: the multiset of values must survive unchanged.
		List<String> sourcePages = new ArrayList<String>();
		List<String> sourceTitles = new ArrayList<String>();
		for (Book book : allBooks(source)) {
			sourcePages.add(String.valueOf(book.getPages()));
			sourceTitles.add(String.valueOf(book.getTitle()));
		}
		List<String> upgradedPages = new ArrayList<String>();
		List<String> upgradedTitles = new ArrayList<String>();
		for (com.humanfactor.emf.emodel.manager.test.model.library240.Book book : upgraded.getBooks()) {
			check(book.getAuthor() != null, "every migrated book keeps its (required) author" + at);
			upgradedPages.add(book.getPages());
			upgradedTitles.add(String.valueOf(book.getTitle()));
		}
		check(sameMultiset(sourcePages, upgradedPages), "pages carried across as strings without loss" + at);
		check(sameMultiset(sourceTitles, upgradedTitles), "titles preserved (serialization round-trips)" + at);

		// Structural validity and referential integrity of the result.
		Diagnostic diagnostic = Diagnostician.INSTANCE.validate(upgraded);
		check(diagnostic.getSeverity() != Diagnostic.ERROR, "migrated model validates" + at + ": " + diagnostic);
		check(EcoreUtil.UnresolvedProxyCrossReferencer.find(upgraded).isEmpty(),
				"no unresolved (dangling) cross-references in the migrated model" + at);
	}

	private static List<Book> allBooks(Library library) {
		List<Book> books = new ArrayList<Book>(library.getBorrowedBooks());
		books.addAll(library.getReturnedBooks());
		return books;
	}

	private static boolean sameMultiset(List<String> a, List<String> b) {
		if (a.size() != b.size()) {
			return false;
		}
		List<String> sortedA = new ArrayList<String>(a);
		List<String> sortedB = new ArrayList<String>(b);
		Collections.sort(sortedA);
		Collections.sort(sortedB);
		return sortedA.equals(sortedB);
	}

	private static String randomString(Random random, String prefix) {
		switch (random.nextInt(4)) {
			case 0:
				return "";
			case 1:
				return prefix + " & <" + random.nextInt(1000) + "> \"quote\"";
			case 2:
				return prefix + "\n" + prefix.toLowerCase();
			default:
				return prefix + "-" + random.nextInt(100_000);
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
