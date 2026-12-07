package com.humanfactor.emf.emodel.example.library.partitioned.data;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceImpl;

import com.humanfactor.emf.emodel.example.library.partitioned.model.v1_0_0.extlib.Book;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v1_0_0.extlib.BookCategory;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v1_0_0.extlib.Borrower;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v1_0_0.extlib.Employee;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v1_0_0.extlib.ExtLibraryFactory;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v1_0_0.extlib.Library;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v1_0_0.extlib.Loan;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v1_0_0.extlib.Writer;

/**
 * Writes an ExtLibrary 1.0.0 model, through the generated 1.0.0 API, to one XMI file: a library system with
 * system-wide writers and a number of branch libraries, each with its own writers, books, staff, borrowers and
 * loans. One loan in five lends a book of another branch, and one book in five is by a system-wide writer, so once
 * partitioned per branch the model has links between partitions both ways. The same seed gives the same model.
 * The file has no IDs: it links objects by path, as a model that was never partitioned does.
 */
public final class LibraryGenerator {

	private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;
	private static final long EPOCH = 1_700_000_000_000L;

	private LibraryGenerator() {
	}

	/** Generates a model of {@code branches} branch libraries into {@code file}; returns its object count. */
	public static int generate(Path file, int branches, long seed) throws IOException {
		ExtLibraryFactory factory = ExtLibraryFactory.eINSTANCE;
		Random random = new Random(seed);
		int objects = 0;

		Library system = factory.createLibrary();
		system.setName("Central System");
		objects++;
		List<Writer> systemWriters = new ArrayList<Writer>();
		for (int w = 0; w < 10; w++) {
			Writer writer = factory.createWriter();
			writer.setName("System Writer " + w);
			system.getWriters().add(writer);
			systemWriters.add(writer);
			objects++;
		}

		List<Book> allBooks = new ArrayList<Book>();
		for (int b = 0; b < branches; b++) {
			Library branch = factory.createLibrary();
			branch.setName("Branch " + b);
			system.getBranches().add(branch);
			objects++;

			List<Writer> writers = new ArrayList<Writer>();
			for (int w = 0; w < 3; w++) {
				Writer writer = factory.createWriter();
				writer.setName("Writer " + b + "." + w);
				branch.getWriters().add(writer);
				writers.add(writer);
				objects++;
			}
			List<Book> books = new ArrayList<Book>();
			for (int i = 0; i < 12; i++) {
				Book book = factory.createBook();
				book.setTitle("Title " + b + "." + i);
				book.setPages(80 + random.nextInt(600));
				book.setCopies(1 + random.nextInt(5));
				book.setCategory(BookCategory.get(random.nextInt(5)));
				book.setAuthor(random.nextInt(5) == 0 ? pick(systemWriters, random) : pick(writers, random));
				branch.getBooks().add(book);
				books.add(book);
				objects++;
			}
			Employee manager = null;
			for (int e = 0; e < 3; e++) {
				Employee employee = factory.createEmployee();
				employee.setFirstName("Staff" + e);
				employee.setLastName("Branch" + b);
				employee.setManager(manager);
				manager = manager == null ? employee : manager;
				branch.getEmployees().add(employee);
				objects++;
			}
			List<Borrower> borrowers = new ArrayList<Borrower>();
			for (int r = 0; r < 6; r++) {
				Borrower borrower = factory.createBorrower();
				borrower.setFirstName("Reader" + r);
				borrower.setLastName("Branch" + b);
				branch.getBorrowers().add(borrower);
				borrowers.add(borrower);
				objects++;
			}
			for (int l = 0; l < 8; l++) {
				Loan loan = factory.createLoan();
				boolean elsewhere = !allBooks.isEmpty() && random.nextInt(5) == 0;
				loan.setItem(elsewhere ? pick(allBooks, random) : pick(books, random));
				loan.setBorrower(pick(borrowers, random));
				long checkout = EPOCH + random.nextInt(365) * DAY_MILLIS;
				loan.setCheckoutDate(checkout);
				loan.setDueDate(checkout + (7 + random.nextInt(21)) * DAY_MILLIS);
				loan.setReturned(random.nextBoolean());
				branch.getLoans().add(loan);
				objects++;
			}
			allBooks.addAll(books);
		}

		Resource resource = new XMIResourceImpl(URI.createFileURI(file.toAbsolutePath().toString()));
		new ResourceSetImpl().getResources().add(resource);
		resource.getContents().add(system);
		resource.save(Collections.singletonMap(XMLResource.OPTION_ENCODING, "UTF-8"));
		return objects;
	}

	private static <T> T pick(List<T> list, Random random) {
		return list.get(random.nextInt(list.size()));
	}
}
