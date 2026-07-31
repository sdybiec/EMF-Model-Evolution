package com.humanfactor.emf.tools.compare;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.compare.Comparison;
import org.eclipse.emf.compare.EMFCompare;
import org.eclipse.emf.compare.Match;
import org.eclipse.emf.compare.match.DefaultComparisonFactory;
import org.eclipse.emf.compare.match.DefaultEqualityHelperFactory;
import org.eclipse.emf.compare.match.DefaultMatchEngine;
import org.eclipse.emf.compare.match.IComparisonFactory;
import org.eclipse.emf.compare.match.IMatchEngine;
import org.eclipse.emf.compare.match.eobject.IEObjectMatcher;
import org.eclipse.emf.compare.match.impl.MatchEngineFactoryImpl;
import org.eclipse.emf.compare.match.impl.MatchEngineFactoryRegistryImpl;
import org.eclipse.emf.compare.scope.DefaultComparisonScope;
import org.eclipse.emf.compare.scope.IComparisonScope;
import org.eclipse.emf.compare.utils.UseIdentifiers;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.EcoreResourceFactoryImpl;

import com.humanfactor.emf.tools.detect.DetectedRenames;
import com.humanfactor.emf.tools.detect.RenameDetector;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * A {@link RenameDetector} backed by <b>EMF Compare</b>'s proximity matcher. Because an {@code
 * .ecore} is itself a model ({@code EClass}/{@code EStructuralFeature} are {@code EObject}s), it
 * loads both versions as {@link EPackage}s and runs EMF Compare with a content-similarity matcher
 * ({@link UseIdentifiers#NEVER}) rather than the default qualified-name matcher — so a classifier or
 * feature whose <em>name changed</em> is still paired, and surfaces as a rename.
 *
 * <p>This catches renames the built-in {@code heuristic} detector's exact-signature 1:1 pairing
 * misses (notably a feature renamed <em>and</em> retyped). It can also miss renames the heuristic
 * catches (a class renamed with an identical feature set but a very different name, below the
 * similarity threshold) — the two are complementary, which is why the framework keeps both behind
 * {@link RenameDetector#forName}. A detection is a suggestion to review, not a certainty.
 *
 * <p>Registered for {@link java.util.ServiceLoader} via
 * {@code META-INF/services/com.humanfactor.emf.tools.detect.RenameDetector}; selected with {@code
 * -Demf.matcher=compare} once {@code emodel-tools-compare} is on the classpath.
 */
public final class CompareRenameDetector implements RenameDetector {

	public String name() {
		return "compare";
	}

	public DetectedRenames detect(Path sourceEcore, Path targetEcore) throws ScaffoldException, IOException {
		EPackage source = loadEcore(sourceEcore);
		EPackage target = loadEcore(targetEcore);

		// EMF Compare convention: left is the "new" side, right the "old". So left=target, right=source;
		// a matched pair (right=old, left=new) with differing names is a rename old -> new.
		IComparisonScope scope = new DefaultComparisonScope(target, source, null);
		IEObjectMatcher matcher = DefaultMatchEngine.createDefaultEObjectMatcher(UseIdentifiers.NEVER);
		IComparisonFactory comparisonFactory = new DefaultComparisonFactory(new DefaultEqualityHelperFactory());
		IMatchEngine.Factory matchEngineFactory = new MatchEngineFactoryImpl(matcher, comparisonFactory);
		matchEngineFactory.setRanking(20);
		IMatchEngine.Factory.Registry registry = new MatchEngineFactoryRegistryImpl();
		registry.add(matchEngineFactory);

		Comparison comparison = EMFCompare.builder().setMatchEngineFactoryRegistry(registry).build().compare(scope);

		DetectedRenames renames = new DetectedRenames();
		// The match tree mirrors containment: EPackage -> EClass -> EStructuralFeature. Walking it
		// hierarchically means a feature rename is only reported inside a matched class pair (a
		// feature that jumped classes shows up as add+remove, i.e. a move, and is left alone).
		for (Match packageMatch : comparison.getMatches()) {
			collectClassRenames(packageMatch.getSubmatches(), renames);
		}
		return renames;
	}

	private void collectClassRenames(List<Match> classMatches, DetectedRenames renames) {
		for (Match classMatch : classMatches) {
			EObject left = classMatch.getLeft();
			EObject right = classMatch.getRight();
			if (!(left instanceof EClass) || !(right instanceof EClass)) {
				continue; // an added or removed class, not a rename
			}
			String sourceClassName = ((EClass) right).getName();
			String targetClassName = ((EClass) left).getName();
			if (sourceClassName != null && !sourceClassName.equals(targetClassName)) {
				renames.addClassRename(sourceClassName, targetClassName);
			}
			collectFeatureRenames(classMatch.getSubmatches(), sourceClassName, renames);
		}
	}

	private void collectFeatureRenames(List<Match> featureMatches, String sourceClassName, DetectedRenames renames) {
		for (Match featureMatch : featureMatches) {
			EObject left = featureMatch.getLeft();
			EObject right = featureMatch.getRight();
			if (!(left instanceof EStructuralFeature) || !(right instanceof EStructuralFeature)) {
				continue;
			}
			String oldName = ((EStructuralFeature) right).getName();
			String newName = ((EStructuralFeature) left).getName();
			if (oldName != null && !oldName.equals(newName)) {
				renames.addFeatureRename(sourceClassName, oldName, newName);
			}
		}
	}

	private EPackage loadEcore(Path ecore) throws ScaffoldException, IOException {
		if (ecore == null || !java.nio.file.Files.isRegularFile(ecore)) {
			throw new ScaffoldException("ecore not found: " + ecore);
		}
		ResourceSet resourceSet = new ResourceSetImpl();
		resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap()
				.put("ecore", new EcoreResourceFactoryImpl());
		resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap()
				.put(Resource.Factory.Registry.DEFAULT_EXTENSION, new EcoreResourceFactoryImpl());
		resourceSet.getPackageRegistry().put(EcorePackage.eNS_URI, EcorePackage.eINSTANCE);

		Resource resource = resourceSet.getResource(URI.createFileURI(ecore.toAbsolutePath().toString()), true);
		if (resource.getContents().isEmpty() || !(resource.getContents().get(0) instanceof EPackage)) {
			throw new ScaffoldException("not an Ecore package: " + ecore);
		}
		return (EPackage) resource.getContents().get(0);
	}
}
