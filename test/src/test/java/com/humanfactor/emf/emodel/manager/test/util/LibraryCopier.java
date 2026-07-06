package com.humanfactor.emf.emodel.manager.test.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.log4j.Logger;
import org.apache.log4j.PropertyConfigurator;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil.Copier;
import org.eclipse.emf.ecore.util.InternalEList;

import com.humanfactor.emf.emodel.epackage.util.ModelUtils;
import com.humanfactor.emf.emodel.manager.test.model.library100.Book;
import com.humanfactor.emf.emodel.manager.test.model.library100.Library;
import com.humanfactor.emf.emodel.manager.test.model.library100.LibraryPackage;
import com.humanfactor.emf.emodel.manager.test.model.library100.Writer;
import com.humanfactor.emf.emodel.manager.test.model.library100.util.LibrarySwitch;
import com.humanfactor.emf.emodel.manager.test.upgrade.ModelVersionUpgradeTest;

public class LibraryCopier extends HashMap<EObject, EObject> {

	private static final long serialVersionUID = 5365228588308743385L;
	private static Logger logger = Logger.getLogger(LibraryCopier.class);
	public static LibraryCopier INSTANCE = new LibraryCopier();

	private com.humanfactor.emf.emodel.manager.test.model.library110.LibraryFactory targetLibraryFactory = com.humanfactor.emf.emodel.manager.test.model.library110.LibraryFactory.eINSTANCE;
	private com.humanfactor.emf.emodel.manager.test.model.library110.LibraryPackage targetLibraryPackage = com.humanfactor.emf.emodel.manager.test.model.library110.LibraryPackage.eINSTANCE;

	Pattern birthAndDeathDatePattern = Pattern.compile("\\d+-\\d+");
	Pattern birthDateOnlyPattern = Pattern.compile("\\d+-");

	List<ReferenceResolver> referenceResolvers = new ArrayList<ReferenceResolver>();

	/**
	 * Whether proxies should be resolved during copying.
	 */
	protected boolean resolveProxies = true;

	/**
	 * Whether non-copied references should be used during copying.
	 */
	protected boolean useOriginalReferences = true;

	public abstract class DynamicReferenceResolver<S extends EObject, T extends EObject> implements ReferenceResolver {
		private S sourceEObject;
		private T targetEObject;
		private EReference sourceEReference;
		private EReference targetEReference;

		public DynamicReferenceResolver(S sourceEObject, T targetEObject, EReference sourceEReference,
				EReference targetEReference) {
			super();
			this.sourceEObject = sourceEObject;
			this.targetEObject = targetEObject;
			this.sourceEReference = sourceEReference;
			this.targetEReference = targetEReference;
		}

		public void resolveReference() {
			if (!sourceEReference.isContainment() && !sourceEReference.isContainer()) {
				if (sourceEObject.eIsSet(sourceEReference)) {
					if (sourceEReference.isMany()) {
						@SuppressWarnings("unchecked")
						InternalEList<EObject> source = (InternalEList<EObject>) sourceEObject.eGet(sourceEReference);
						@SuppressWarnings("unchecked")
						InternalEList<EObject> target = (InternalEList<EObject>) targetEObject.eGet(targetEReference);
						if (source.isEmpty()) {
							target.clear();
						} else {
							boolean isBidirectional = sourceEReference.getEOpposite() != null;
							int index = 0;
							for (Iterator<EObject> k = resolveProxies ? source.iterator() : source.basicIterator(); k
									.hasNext();) {
								EObject referencedEObject = k.next();
								EObject copyReferencedEObject = get(referencedEObject);
								if (copyReferencedEObject == null) {
									if (useOriginalReferences && !isBidirectional) {
										target.addUnique(index, referencedEObject);
										++index;
									}
								} else {
									if (isBidirectional) {
										int position = target.indexOf(copyReferencedEObject);
										if (position == -1) {
											target.addUnique(index, copyReferencedEObject);
										} else if (index != position) {
											target.move(index, copyReferencedEObject);
										}
									} else {
										target.addUnique(index, copyReferencedEObject);
									}
									++index;
								}
							}
						}
					} else {
						Object referencedEObject = sourceEObject.eGet(sourceEReference, resolveProxies);
						if (referencedEObject == null) {
							targetEObject.eSet(targetEReference, null);
						} else {
							Object copyReferencedEObject = get(referencedEObject);
							if (copyReferencedEObject == null) {
								if (useOriginalReferences && sourceEReference.getEOpposite() == null) {
									targetEObject.eSet(targetEReference, referencedEObject);
								}
							} else {
								targetEObject.eSet(targetEReference, copyReferencedEObject);
							}
						}

					}
				}

			}

		}

	}

	public abstract class BaseReferenceResolver<S, T> implements ReferenceResolver {
		private S source;
		private T target;

		public BaseReferenceResolver(S source, T target) {
			super();
			this.source = source;
			this.target = target;
		}

	}

	LibrarySwitch<EObject> librarySwitch = new LibrarySwitch<EObject>() {

		@Override
		public EObject caseLibrary(Library sourceLibrary) {
			com.humanfactor.emf.emodel.manager.test.model.library110.Library targetLibrary = targetLibraryFactory
					.createLibrary();
			targetLibrary.setName(sourceLibrary.getName());

			List<Book> sourceBooks = sourceLibrary.getBooks();

			for (Book sourceBook : sourceBooks) {
				com.humanfactor.emf.emodel.manager.test.model.library110.Book targetBook = (com.humanfactor.emf.emodel.manager.test.model.library110.Book) copy(sourceBook);
				targetLibrary.getBooks().add(targetBook);
			}

			List<Writer> sourceWriters = sourceLibrary.getWriters();
			for (Writer sourceWriter : sourceWriters) {
				com.humanfactor.emf.emodel.manager.test.model.library110.Writer targetWriter = copyWriter(sourceWriter);
				targetLibrary.getWriters().add(targetWriter);
			}

			return targetLibrary;
		}

		@Override
		public EObject caseBook(final Book sourceBook) {
			final com.humanfactor.emf.emodel.manager.test.model.library110.Book targetBook = targetLibraryFactory
					.createBook();
			EClass eClass = sourceBook.eClass();
			for (int i = 0, size = eClass.getFeatureCount(); i < size; ++i) {
				EStructuralFeature eStructuralFeature = eClass.getEStructuralFeature(i);
				switch (eStructuralFeature.getFeatureID()) {
				case LibraryPackage.BOOK__TITLE:
					targetBook.setTitle(sourceBook.getTitle());
					break;
				case LibraryPackage.BOOK__PAGES:
					targetBook.setPages(sourceBook.getPages());
					break;
				case LibraryPackage.BOOK__CATEGORY:
					targetBook.setCategory(com.humanfactor.emf.emodel.manager.test.model.library110.BookCategory
							.get(sourceBook.getCategory().getLiteral()));
					break;
				case LibraryPackage.BOOK__AUTHOR:
					ReferenceResolver resolver = new BaseReferenceResolver<Book, com.humanfactor.emf.emodel.manager.test.model.library110.Book>(
							sourceBook, targetBook) {
						public void resolveReference() {
							com.humanfactor.emf.emodel.manager.test.model.library110.Writer referencedWriter = (com.humanfactor.emf.emodel.manager.test.model.library110.Writer) get(sourceBook
									.getAuthor());
							targetBook.setAuthor(referencedWriter);
						}
					};
					referenceResolvers.add(resolver);
					break;
				default:
				}
			}

			return targetBook;
		}

		@Override
		public EObject caseWriter(Writer sourceWriter) {
			com.humanfactor.emf.emodel.manager.test.model.library110.Writer targetWriter = targetLibraryFactory
					.createWriter();

			EClass eClass = sourceWriter.eClass();
			for (int i = 0, size = eClass.getFeatureCount(); i < size; ++i) {
				EStructuralFeature eStructuralFeature = eClass.getEStructuralFeature(i);
				switch (eStructuralFeature.getFeatureID()) {
				case LibraryPackage.WRITER__NAME:

					String writerName = sourceWriter.getName();

					int birthYear = -1;
					int deathYear = -1;
					// String newWriterName = "";
					String writerLastName = "";
					String writerFirstName = "";

					String[] writerNameParts = writerName.split(",");
					for (int j = 0; j < writerNameParts.length; j++) {
						Matcher birthAndDeathMatcher = birthAndDeathDatePattern.matcher(writerNameParts[j]);
						Matcher birthMatcher = birthAndDeathDatePattern.matcher(writerNameParts[j]);
						if (birthAndDeathMatcher.find()) {
							MatchResult matchResult = birthAndDeathMatcher.toMatchResult();
							String lifeSpanDateString = matchResult.group();
							String[] lifeSpanDateParts = lifeSpanDateString.split("-");
							if (lifeSpanDateParts.length == 2) {
								birthYear = Integer.parseInt(lifeSpanDateParts[0]);
								deathYear = Integer.parseInt(lifeSpanDateParts[1]);
							}
						} else if (birthMatcher.find()) {
							MatchResult matchResult = birthMatcher.toMatchResult();
							String lifeSpanDateString = matchResult.group();
							String[] lifeSpanDateParts = lifeSpanDateString.split("-");
							if (lifeSpanDateParts.length == 1) {
								birthYear = Integer.parseInt(lifeSpanDateParts[0]);
							}
						} else if (j == 0) {
							writerLastName = writerNameParts[0].trim();
						} else if (j == 1) {
							writerFirstName = writerNameParts[1].trim();
						}

					}

					targetWriter.setFirstName(writerFirstName);
					targetWriter.setLastName(writerLastName);
					targetWriter.setBirthYear(birthYear);
					targetWriter.setDeathYear(deathYear);

				}
			}

			return targetWriter;
		}
	};

	/**
	 * Returns a collection containing a copy of each EObject in the given
	 * collection.
	 * 
	 * @param eObjects
	 *            the collection of objects to copy.
	 * @return the collection of copies.
	 */
	public <T> Collection<T> copyAll(Collection<? extends T> eObjects) {
		Collection<T> result = new ArrayList<T>(eObjects.size());
		for (Object object : eObjects) {
			@SuppressWarnings("unchecked")
			T t = (T) copy((EObject) object);
			result.add(t);
		}
		return result;
	}

	/**
	 * Returns a copy of the given eObject.
	 * 
	 * @param eObject
	 *            the object to copy.
	 * @return the copy.
	 */
	public EObject copy(EObject eObject) {
		EObject copyEObject = INSTANCE.getLibrarySwitch().doSwitch(eObject);
		put(eObject, copyEObject);
		return copyEObject;
	}

	public com.humanfactor.emf.emodel.manager.test.model.library110.Library copyLibrary(Library sourceLibrary) {
		return (com.humanfactor.emf.emodel.manager.test.model.library110.Library) INSTANCE.getLibrarySwitch().doSwitch(
				sourceLibrary);
	}

	public com.humanfactor.emf.emodel.manager.test.model.library110.Book copyBook(Book sourceBook) {
		return (com.humanfactor.emf.emodel.manager.test.model.library110.Book) INSTANCE.getLibrarySwitch().doSwitch(
				sourceBook);
	}

	public com.humanfactor.emf.emodel.manager.test.model.library110.Writer copyWriter(Writer sourceWriter) {
		return (com.humanfactor.emf.emodel.manager.test.model.library110.Writer) INSTANCE.getLibrarySwitch().doSwitch(
				sourceWriter);
	}
	
	public void resolveReferences() {
		for (ReferenceResolver resolver : referenceResolvers) {
			resolver.resolveReference();
		}
	}

	public static void main(String[] args) throws Exception {
		Properties props = new Properties();
		props.setProperty("log4j.rootLogger", "DEBUG, stdout");
		props.setProperty("log4j.appender.stdout", "org.apache.log4j.ConsoleAppender");
		props.setProperty("log4j.appender.stdout.layout", "org.apache.log4j.PatternLayout");
		props.setProperty("log4j.appender.stdout.layout.ConversionPattern", "%-4r [%t] %-5p %c %x - %m%n");
		props.setProperty("log4j.logger.com.humanfactor", "DEBUG");
		props.setProperty("log4j.logger.org.apache", "ERROR");

		PropertyConfigurator.configure(props);
		URI sourceModelInstanceURI = TestModelUtil.getTestLibraryInstanceURI(ModelVersionUpgradeTest.VERSION_1_0_0);
		logger.debug("Loading library instance file " + sourceModelInstanceURI.toFileString());

		ResourceSet resourceSet = new ResourceSetImpl();
		resourceSet.getPackageRegistry().put("http:///com.humanfactor.emf.emodel.manager.test/1.0.0/Library",
				LibraryPackage.eINSTANCE);
		Library library = (Library) ModelUtils.load(sourceModelInstanceURI, resourceSet);
		LibraryCopier copier = new LibraryCopier();

		long start = System.currentTimeMillis();
		for (int i = 0; i < 100; i++) {
			com.humanfactor.emf.emodel.manager.test.model.library110.Library upgradedLibrary = copier
					.copyLibrary(library);
			copier.resolveReferences();
		}
		
		logger.debug("Generated copy time : " + (System.currentTimeMillis() - start));

		Copier dynamicCopier = new Copier();
		start = System.currentTimeMillis();
		for (int i = 0; i < 100; i++) {
			EObject upgradedLibrary = dynamicCopier.copy(library);
			dynamicCopier.copyReferences();
		}
		
		logger.debug("Dynamic copy time : " + (System.currentTimeMillis() - start));
		
		
	}

	public LibrarySwitch<EObject> getLibrarySwitch() {
		return librarySwitch;
	}
}
