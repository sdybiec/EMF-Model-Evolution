package com.humanfactor.emf.emodel.property;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;
import java.util.Random;

import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.junit.Test;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.outofcore.ExtLibraryEvolution;
import com.humanfactor.emf.emodel.outofcore.ExtLibraryVersionCopier;
import com.humanfactor.emf.emodel.upgrade.copier.ValueCarryPolicy;
import com.humanfactor.emf.emodel.upgrade.copier.ValueLoss;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * The run-time check that a step carried every value across ({@code VersionCopier.checkValuesCarried}): ExtLibrary
 * 1.1.0 to 2.0.0 renames {@code Book.pages} to {@code pageCount}. A copier that forgets the rename loses every
 * book's page count, and the check says so; one that declares the feature handled, or the rename, does not.
 */
public class ValueCarryCheckTest {

	private final ExtLibraryEvolution extLibrary = ExtLibraryEvolution.get();
	private final EModel target = extLibrary.getEModel(ExtLibraryEvolution.V2_0_0);

	@Test
	public void aForgottenRenameLosesTheValuesAndTheCheckNamesThem() throws Exception {
		ExtLibraryVersionCopier forgetful = new ExtLibraryVersionCopier(target) {
			private static final long serialVersionUID = 1L;
		};
		List<ValueLoss> losses = copy(forgetful).checkValuesCarried();
		assertTrue("books with pages lost them", !losses.isEmpty());
		for (ValueLoss loss : losses) {
			assertEquals(loss.toString(), "Book", loss.getSourceClass());
			assertEquals("pages", loss.getFeature());
			assertEquals(ValueLoss.Kind.NO_TARGET_FEATURE, loss.getKind());
		}
	}

	@Test
	public void thePoliciesIgnoreWarnOrFail() throws Exception {
		ExtLibraryVersionCopier forgetful = copy(new ExtLibraryVersionCopier(target) {
			private static final long serialVersionUID = 1L;
		});
		assertEquals(0, forgetful.checkValuesCarried(ValueCarryPolicy.OFF, "the step").size());
		assertTrue(forgetful.checkValuesCarried(ValueCarryPolicy.WARN, "the step").size() > 0);
		try {
			forgetful.checkValuesCarried(ValueCarryPolicy.STRICT, "the step");
			fail("STRICT fails the step");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("Book.pages"));
			assertTrue(expected.getMessage(), expected.getMessage().contains("declareHandled"));
		}
	}

	@Test
	public void aHandledFeatureOrADeclaredRenameIsNoLoss() throws Exception {
		ExtLibraryVersionCopier dropsPages = new ExtLibraryVersionCopier(target) {
			private static final long serialVersionUID = 1L;
			{
				declareHandled("Book", "pages");
			}
		};
		assertEquals(0, copy(dropsPages).checkValuesCarried().size());
		ExtLibraryVersionCopier renames = new ExtLibraryVersionCopier(target) {
			private static final long serialVersionUID = 1L;
			{
				declareFeatureRename("Book", "pages", "pageCount");
			}
		};
		assertEquals(0, copy(renames).checkValuesCarried().size());
	}

	/** Copies a random ExtLibrary 1.1.0 model with {@code copier}, as a step does, and returns the copier. */
	private ExtLibraryVersionCopier copy(ExtLibraryVersionCopier copier) {
		EClass library = (EClass) extLibrary.getEPackage(ExtLibraryEvolution.V1_1_0).getEClassifier("Library");
		EObject root = new RandomInstances(new Random(11), 60).generate(library);
		copier.copy(root);
		copier.copyReferences();
		return copier;
	}
}
