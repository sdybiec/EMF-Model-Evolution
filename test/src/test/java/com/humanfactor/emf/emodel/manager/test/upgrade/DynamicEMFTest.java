package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EFactory;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.eclipse.emf.ecore.xmi.impl.EcoreResourceFactoryImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;

import com.humanfactor.emf.emodel.manager.test.model.library100.Book;
import com.humanfactor.emf.emodel.manager.test.model.library100.BookCategory;
import com.humanfactor.emf.emodel.manager.test.model.library100.Library;
import com.humanfactor.emf.emodel.manager.test.model.library100.LibraryFactory;
import com.humanfactor.emf.emodel.manager.test.model.library100.LibraryPackage;
import com.humanfactor.emf.emodel.manager.test.model.library100.Writer;
import com.humanfactor.emf.emodel.manager.test.model.library100.util.LibraryResourceFactoryImpl;

public class DynamicEMFTest {

	public static void main(String[] args) throws Exception {
		DynamicEMFTest test = new DynamicEMFTest();
		test.createAndSaveStaticLibrary("test-dynamic.library");
		test.createAndSaveDynamicLibrary("test-static.library");
		test.loadLibraryDynamically("test-dynamic.library");
		test.loadLibraryStatically("test-static.library");
		
		
		test.loadLibraryDynamically("test-static.library");
		test.loadLibraryStatically("test-dynamic.library");
	}

	public void createAndSaveStaticLibrary(String fileName) throws IOException {
		EPackage.Registry.INSTANCE.put("http:///com.humanfactor.emf.modelmanager.test/1.0.0/Library",
				LibraryPackage.eINSTANCE);

		// LibraryFactory factory = LibraryFactory.eINSTANCE;
		Library library = LibraryFactory.eINSTANCE.createLibrary();
		library.setName("Library created with generated code");

		Book book = LibraryFactory.eINSTANCE.createBook();
		// book.setTitle("Hamlet");
		// book.setPages(100);
		BookCategory bookCategory = BookCategory.SCIENCE_FICTION;
		book.setCategory(bookCategory);
		Writer writer = LibraryFactory.eINSTANCE.createWriter();
		writer.setName("Shakespeare");
		book.setAuthor(writer);
		library.getBooks().add(book);
		library.getWriters().add(writer);

		ResourceSet resourceSet = new ResourceSetImpl();
		Resource.Factory.Registry.INSTANCE.getExtensionToFactoryMap().put("library", new LibraryResourceFactoryImpl());
		Resource libraryResource = resourceSet.createResource(URI.createFileURI(fileName));
		libraryResource.getContents().add(library);
		libraryResource.save(null);
	}

	public void loadLibraryStatically(String fileName) throws IOException {
		EPackage.Registry.INSTANCE.put("http:///com.humanfactor.emf.modelmanager.test/1.0.0/Library",
				LibraryPackage.eINSTANCE);
		ResourceSet resourceSet = new ResourceSetImpl();
		URI fileURI = URI.createFileURI(fileName);
		LibraryResourceFactoryImpl libraryResourceFactory = new LibraryResourceFactoryImpl();
		Resource libraryResource = libraryResourceFactory.createResource(fileURI);
		libraryResource.load(null);

		Library library = (Library) libraryResource.getContents().get(0);

		// EObject library =
		// loadModelInstance(URI.createFileURI("model/1.0.0/gutenberg.library"),
		// LibraryPackage.eINSTANCE);
		EcoreUtil.Copier copier = new EcoreUtil.Copier();
		EObject newLibrary = copier.copy(library);
		copier.copyReferences();
		EPackage.Registry.INSTANCE.remove("http:///com.humanfactor.emf.modelmanager.test/1.0.0/Library");
	}

	public void createAndSaveDynamicLibrary(String fileName) throws IOException {
		// Set up resource factories
		Resource.Factory.Registry.INSTANCE.getExtensionToFactoryMap().put("ecore", new EcoreResourceFactoryImpl());
		Resource.Factory.Registry.INSTANCE.getExtensionToFactoryMap().put(Resource.Factory.Registry.DEFAULT_EXTENSION,
				new XMIResourceFactoryImpl());

		// Load the metamodel
		ResourceSet rs = new ResourceSetImpl();
		Resource r = rs.getResource(URI.createFileURI("model/1.0.0/library.ecore"), true);
		EList<EObject> packages = r.getContents();
		// EPackage typesPackage = (EPackage) packages.get(1);
		EPackage libraryPackage = (EPackage) packages.get(0);

		EFactory libraryFactory = libraryPackage.getEFactoryInstance();

		// Create a Library
		EClass libraryEClass = (EClass) libraryPackage.getEClassifier("Library");
		EObject library = libraryFactory.create(libraryEClass);

		// Create a Book

		EClass bookEClass = (EClass) libraryPackage.getEClassifier("Book");
		EObject book = libraryFactory.create(bookEClass);
		EAttribute categoryAttribute = (EAttribute) bookEClass.getEStructuralFeature("category");
		Object mysteryCategory = EcoreUtil.createFromString(categoryAttribute.getEAttributeType(), "ScienceFiction");
		book.eSet(categoryAttribute, mysteryCategory);
		EReference bookReference = (EReference) libraryEClass.getEStructuralFeature("books");
		((List<EObject>) library.eGet(bookReference)).add(book);

		// Create a Writer
		EClass writerEClass = (EClass) libraryPackage.getEClassifier("Writer");
		EObject writer = libraryFactory.create(writerEClass);
		EAttribute nameAttribute = (EAttribute) writerEClass.getEStructuralFeature("name");
		writer.eSet(nameAttribute, "William Shakespeare");
		EReference writerReference = (EReference) libraryEClass.getEStructuralFeature("writers");
		((List<EObject>) library.eGet(writerReference)).add(writer);

		// Connect the book and writer
		EReference authorReference = (EReference) bookEClass.getEStructuralFeature("author");
		book.eSet(authorReference, writer);

		EcoreUtil.Copier copier = new EcoreUtil.Copier();
		EObject copiedLibrary = copier.copy(library);
		copier.copyReferences();

		URI libraryURI = URI.createFileURI(fileName);
		Resource libraryResource = new XMIResourceFactoryImpl().createResource(libraryURI);
		libraryResource.getContents().add(library);

		Map<Object, Object> options = new HashMap<Object, Object>();
		options.put(XMLResource.OPTION_USE_FILE_BUFFER, Boolean.TRUE);
		libraryResource.save(options);
		if (!new File(libraryURI.toFileString()).exists()) {

		}
	}

	public void loadLibraryDynamically(String fileName) throws IOException {
		
		// Load the metamodel
		ResourceSet rs = new ResourceSetImpl();
		Resource r = rs.getResource(URI.createFileURI("model/1.0.0/library.ecore"), true);
		EList<EObject> packages = r.getContents();
		// EPackage typesPackage = (EPackage) packages.get(1);
		EPackage libraryPackage = (EPackage) packages.get(0);

		// Loading library in ResourceSet
		ResourceSet resourceSet = new ResourceSetImpl();
		// resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap().put("xmi",
		// new XMIResourceFactoryImpl());
		String nsURI = libraryPackage.getNsURI();
		resourceSet.getPackageRegistry().put(nsURI, libraryPackage);
		
		URI libraryURI = URI.createFileURI(fileName);
		Resource loadedResource = resourceSet.getResource(libraryURI, true);
		EObject loadedLibrary = loadedResource.getContents().get(0);
		
		EcoreUtil.Copier copier = new EcoreUtil.Copier();
		EObject copiedLibrary = copier.copy(loadedLibrary);
		copier.copyReferences();
	}
}
