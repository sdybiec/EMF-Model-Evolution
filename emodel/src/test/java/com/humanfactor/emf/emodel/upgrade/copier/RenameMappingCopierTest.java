package com.humanfactor.emf.emodel.upgrade.copier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.EcoreFactory;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import org.junit.jupiter.api.Test;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * The declarative rename map on {@link NameMatchingVersionCopier}: a step where a feature
 * ({@code Book.isbn} → {@code isbnNumber}) and a class ({@code Patron} → {@code Member}) were
 * renamed is migrated by a copier that <em>declares</em> the renames rather than hand-coding a
 * {@code mapToDifferent*} override. The positive test proves the values are carried across; the
 * negative control proves that without the declaration pure name-matching drops them — so the
 * declaration is exactly what closes the gap.
 */
class RenameMappingCopierTest {

	private static final String V1_NS = "http://humanfactor.com/rename/1.0.0";
	private static final String V2_NS = "http://humanfactor.com/rename/2.0.0";

	private final EcoreFactory ecore = EcoreFactory.eINSTANCE;
	private final EModelFactory emodel = EModelFactory.eINSTANCE;

	@Test
	void declaredRenamesCarryFeatureAndClassAcrossVersions() throws Exception {
		EObject migrated = migrate(new RenamingCopierMigrator(V1_NS, V2_NS));

		EPackage v2 = migrated.eClass().getEPackage();
		EClass v2Library = (EClass) v2.getEClassifier("Library");
		EClass v2Book = (EClass) v2.getEClassifier("Book");
		EClass v2Member = (EClass) v2.getEClassifier("Member");

		// Renamed FEATURE carried across: Book.isbn -> Book.isbnNumber.
		EObject book = (EObject) ((List<?>) migrated.eGet(v2Library.getEStructuralFeature("books"))).get(0);
		assertEquals("123", book.eGet(v2Book.getEStructuralFeature("isbnNumber")),
				"the renamed feature's value is carried into isbnNumber, not dropped");

		// Renamed CLASS mapped: Patron -> Member (its same-named feature comes along by name).
		EObject patron = (EObject) ((List<?>) migrated.eGet(v2Library.getEStructuralFeature("patrons"))).get(0);
		assertEquals("Member", patron.eClass().getName(), "the renamed class maps to Member");
		assertEquals("Ada", patron.eGet(v2Member.getEStructuralFeature("name")));
	}

	@Test
	void withoutTheDeclarationTheRenamedFeatureIsDropped() throws Exception {
		// Same schemas, but a plain name-matching copier with no rename declared. The class rename is
		// still unresolved too, so patrons cannot be created — the renamed feature is the clean signal.
		EObject migrated = migrate(new NameMatchingCopierMigrator(V1_NS, V2_NS));

		EPackage v2 = migrated.eClass().getEPackage();
		EClass v2Library = (EClass) v2.getEClassifier("Library");
		EClass v2Book = (EClass) v2.getEClassifier("Book");

		List<?> books = (List<?>) migrated.eGet(v2Library.getEStructuralFeature("books"));
		assertEquals(1, books.size(), "the Book is still copied (matched by name)");
		EObject book = (EObject) books.get(0);
		assertNull(book.eGet(v2Book.getEStructuralFeature("isbnNumber")),
				"without a declared rename, isbn has no by-name match and is dropped");
	}

	@Test
	void resolveMapsNamesTheWayTheMigrationDoesAndReportsNothing() throws Exception {
		EPackage v1 = buildV1();
		EPackage v2 = buildV2();
		EModel targetEModel = wireEvolution(v1, v2).findEModel(new VersionIdentifier("2.0.0"));
		NameMatchingVersionCopier copier = (NameMatchingVersionCopier) new RenamingCopierMigrator(V1_NS, V2_NS)
				.createCopier(targetEModel);

		EClass v1Book = (EClass) v1.getEClassifier("Book");
		EClass v1Patron = (EClass) v1.getEClassifier("Patron");
		assertEquals(v2.getEClassifier("Book"), copier.resolveTargetEClass(v2, v1Book), "by name");
		assertEquals(v2.getEClassifier("Member"), copier.resolveTargetEClass(v2, v1Patron), "declared rename");
		assertEquals(((EClass) v2.getEClassifier("Book")).getEStructuralFeature("isbnNumber"),
				copier.resolveTargetFeature(v2, v1Book.getEStructuralFeature("isbn")), "declared feature rename");
		assertEquals(((EClass) v2.getEClassifier("Member")).getEStructuralFeature("name"),
				copier.resolveTargetFeature(v2, v1Patron.getEStructuralFeature("name")),
				"by name, on a renamed class");

		EClass gone = klass(v1, "Gone");
		attr(gone, "what");
		assertNull(copier.resolveTargetEClass(v2, gone), "a class with no match maps to none");
		assertNull(copier.resolveTargetFeature(v2, gone.getEStructuralFeature("what")),
				"a feature of a class with no match maps to none");
		attr(v1Book, "dropped");
		assertNull(copier.resolveTargetFeature(v2, v1Book.getEStructuralFeature("dropped")),
				"a feature with no match maps to none");

		assertTrue(copier.getWarnings().isEmpty() && copier.getErrors().isEmpty(),
				"resolving records no problems, even for names with no match");
	}

	@Test
	void resolveFallsBackToTheImperativeHooks() throws Exception {
		EPackage v1 = buildV1();
		EPackage v2 = buildV2();
		EModel targetEModel = wireEvolution(v1, v2).findEModel(new VersionIdentifier("2.0.0"));
		EClass v2Book = (EClass) v2.getEClassifier("Book");
		NameMatchingVersionCopier copier = new NameMatchingVersionCopier(targetEModel) {
			private static final long serialVersionUID = 1L;

			@Override
			public EClass mapToDifferentEClass(EClass sourceEClass) {
				return "Patron".equals(sourceEClass.getName()) ? (EClass) v2.getEClassifier("Member") : null;
			}

			@Override
			public EStructuralFeature mapToDifferentFeature(EStructuralFeature sourceStructuralFeature) {
				return "isbn".equals(sourceStructuralFeature.getName()) ? v2Book.getEStructuralFeature("isbnNumber")
						: null;
			}

			@Override
			protected MetadataExtractor getMetadataExtractor() {
				return new URISegmentMetadataExtractor(0, 0, 1, "http");
			}

			@Override
			public void finalize(EObject sourceEObject, EObject copiedEObject) {
			}
		};
		EClass v1Book = (EClass) v1.getEClassifier("Book");
		assertEquals(v2.getEClassifier("Member"), copier.resolveTargetEClass(v2, (EClass) v1.getEClassifier("Patron")));
		assertEquals(v2Book.getEStructuralFeature("isbnNumber"),
				copier.resolveTargetFeature(v2, v1Book.getEStructuralFeature("isbn")));
	}

	/** Builds the v1 instance, migrates it with the given migrator, returns the migrated root. */
	private EObject migrate(CopierMigrator migrator) throws Exception {
		EPackage v1 = buildV1();
		EPackage v2 = buildV2();
		Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap().put(V1_NS, new XMIResourceFactoryImpl());
		Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap().put(V2_NS, new XMIResourceFactoryImpl());

		EModelEvolution evolution = wireEvolution(v1, v2);
		EModel targetEModel = evolution.findEModel(new VersionIdentifier("2.0.0"));

		EClass v1Library = (EClass) v1.getEClassifier("Library");
		EClass v1Book = (EClass) v1.getEClassifier("Book");
		EClass v1Patron = (EClass) v1.getEClassifier("Patron");

		EObject library = v1.getEFactoryInstance().create(v1Library);
		EObject book = v1.getEFactoryInstance().create(v1Book);
		book.eSet(v1Book.getEStructuralFeature("isbn"), "123");
		children(library, v1Library, "books").add(book);
		EObject patron = v1.getEFactoryInstance().create(v1Patron);
		patron.eSet(v1Patron.getEStructuralFeature("name"), "Ada");
		children(library, v1Library, "patrons").add(patron);

		ResourceSet resourceSet = new ResourceSetImpl();
		Resource sourceResource = resourceSet.createResource(URI.createURI("source.xmi"), V1_NS);
		sourceResource.getContents().add(library);

		migrator.setNextEModel(targetEModel);
		EObject migrated = migrator.migrate(library, new BasicMonitor());
		assertNotNull(migrated);
		assertEquals(V2_NS, migrated.eClass().getEPackage().getNsURI());
		return migrated;
	}

	// ---- fixture -----------------------------------------------------------

	/** v1: Library[ books: Book*, patrons: Patron* ], Book.isbn, Patron.name. */
	private EPackage buildV1() {
		EPackage p = pkg(V1_NS);
		EClass book = klass(p, "Book");
		attr(book, "isbn");
		EClass patron = klass(p, "Patron");
		attr(patron, "name");
		EClass library = klass(p, "Library");
		containment(library, "books", book);
		containment(library, "patrons", patron);
		return p;
	}

	/** v2: Book.isbn renamed to isbnNumber; Patron renamed to Member (containment names unchanged). */
	private EPackage buildV2() {
		EPackage p = pkg(V2_NS);
		EClass book = klass(p, "Book");
		attr(book, "isbnNumber");
		EClass member = klass(p, "Member");
		attr(member, "name");
		EClass library = klass(p, "Library");
		containment(library, "books", book);
		containment(library, "patrons", member);
		return p;
	}

	private EPackage pkg(String nsURI) {
		EPackage p = ecore.createEPackage();
		p.setName("rename");
		p.setNsPrefix("rename");
		p.setNsURI(nsURI);
		return p;
	}

	private EClass klass(EPackage p, String name) {
		EClass c = ecore.createEClass();
		c.setName(name);
		p.getEClassifiers().add(c);
		return c;
	}

	private void attr(EClass owner, String name) {
		EAttribute a = ecore.createEAttribute();
		a.setName(name);
		a.setEType(EcorePackage.Literals.ESTRING);
		owner.getEStructuralFeatures().add(a);
	}

	private void containment(EClass owner, String name, EClass type) {
		EReference r = ecore.createEReference();
		r.setName(name);
		r.setEType(type);
		r.setContainment(true);
		r.setUpperBound(-1);
		owner.getEStructuralFeatures().add(r);
	}

	@SuppressWarnings("unchecked")
	private List<EObject> children(EObject owner, EClass ownerClass, String reference) {
		return (List<EObject>) owner.eGet(ownerClass.getEStructuralFeature(reference));
	}

	private EModelEvolution wireEvolution(EPackage v1, EPackage v2) throws Exception {
		EModelEvolution evolution = emodel.createEModelEvolution();
		evolution.setName("rename");

		EPackageEvolution pe = emodel.createEPackageEvolution();
		pe.setPackageId("rename");
		evolution.getPackageEvolutions().add(pe);

		DynamicEPackageDescriptor d1 = emodel.createDynamicEPackageDescriptor();
		d1.setVersionId(new VersionIdentifier("1.0.0"));
		d1.setNsURI(v1.getNsURI());
		d1.setEPackage(v1);
		pe.getDynamicEPackageDescriptors().add(d1);

		DynamicEPackageDescriptor d2 = emodel.createDynamicEPackageDescriptor();
		d2.setVersionId(new VersionIdentifier("2.0.0"));
		d2.setNsURI(v2.getNsURI());
		d2.setEPackage(v2);
		pe.getDynamicEPackageDescriptors().add(d2);

		EModel m1 = emodel.createEModel();
		m1.setVersionId(new VersionIdentifier("1.0.0"));
		m1.getDependentEPackages().add(d1);
		evolution.getModels().add(m1);

		EModel m2 = emodel.createEModel();
		m2.setVersionId(new VersionIdentifier("2.0.0"));
		m2.getDependentEPackages().add(d2);
		evolution.getModels().add(m2);

		return evolution;
	}

	/** A migrator whose copier <em>declares</em> the step's renames instead of overriding a hook. */
	static class RenamingCopierMigrator extends CopierMigrator {
		RenamingCopierMigrator(String sourceURI, String targetURI) {
			super(sourceURI, targetURI);
		}

		@Override
		public VersionCopier createCopier(EModel targetEModel) {
			return new NameMatchingVersionCopier(targetEModel) {
				private static final long serialVersionUID = 1L;
				{
					declareFeatureRename("Book", "isbn", "isbnNumber");
					declareClassRename("Patron", "Member");
				}

				@Override
				protected MetadataExtractor getMetadataExtractor() {
					return new URISegmentMetadataExtractor(0, 0, 1, "http");
				}

				@Override
				public void finalize(EObject sourceEObject, EObject copiedEObject) {
					// Renames handle the whole delta; no structural fix-ups needed.
				}
			};
		}
	}
}
