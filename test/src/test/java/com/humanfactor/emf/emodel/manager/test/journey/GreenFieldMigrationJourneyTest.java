package com.humanfactor.emf.emodel.manager.test.journey;

import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EFactory;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;

import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.evolutionbuilder.BaseEvolutionBuilder;
import com.humanfactor.emf.emodel.evolutionbuilder.ModelDirectoryEPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.evolutionbuilder.projectmap.EModelUpgrades;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.directory.EPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.BaseMetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.tools.EModelProjectSpec;
import com.humanfactor.emf.tools.ProjectScaffold;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

import junit.framework.TestCase;

/**
 * The developer-journey harness's <b>real instance migration</b>: generate the worked example, compile its
 * generated code in-process, then drive an <i>actual</i> version-A instance through the framework's upgrading
 * {@link ResourceSet} and assert it comes back as a version-B object with the migrator's default applied.
 * Extends the Phase 0 spike ({@link GreenFieldJourneyTest}) — where the assertion stopped at "the migration
 * classes load and are well-formed" — all the way to "an older instance genuinely upgrades on load".
 *
 * <p>What runs is the real thing end to end: the generated <b>.ecore</b> files are loaded and parsed into
 * dynamic {@link EPackage}s, the generated <b>migrator</b> and <b>copier</b> are compiled, discovered by the
 * framework's classpath scan, instantiated, and executed, and the whole upgrade goes through the same
 * {@link EModelUpgrades}/{@code UpgradingURIConverter} path an application ships. So a defect anywhere in the
 * generated migration code — a copier that drops a value, a mis-stamped source/target nsURI, an ecore the
 * tooling wrote wrong — surfaces here as a failed migration, not just a failed compile.
 *
 * <p>Discovery note (honest about the one seam this test swaps): the evolution's <i>versions</i> are sourced
 * from the generated ecores through the framework's {@link ModelDirectoryEPackageEvolutionBuilderFactory
 * model-directory} builder rather than the generated {@code WidgetEvolutionBuilder}'s {@code plugin.xml}
 * classpath scan. That front-end resolves projects by scanning {@code java.class.path} for {@code
 * .project}/{@code plugin.xml}, which a fresh temp project isn't on; exercising it faithfully belongs to the
 * opt-in packaging ITs (Phase 5), which build the generated reactor for real. Everything downstream of "here
 * are the versions" — the migrator scan, the copier execution, the upgrade — is the untouched runtime path.
 */
public class GreenFieldMigrationJourneyTest extends TestCase {

	private static final String V1 = "http://example.com/Widget/1.0.0";
	private static final String V2 = "http://example.com/Widget/1.1.0";
	private static final String MIGRATOR_PACKAGE = "com.example.journey.migrator";

	private Path work;

	@Override
	protected void setUp() throws Exception {
		work = Files.createTempDirectory("journey-migration");
	}

	@Override
	protected void tearDown() throws Exception {
		if (work != null) {
			deleteRecursively(work);
		}
	}

	public void testGreenFieldGenerateCompileAndMigrateInstance() throws Exception {
		if (!InProcessBuild.compilerAvailable()) {
			// A JRE-only runtime has no javac; skip rather than fail (matches the plan's "no silent caps" rule).
			System.out.println("SKIP GreenFieldMigrationJourneyTest: no system Java compiler (JRE runtime)");
			return;
		}

		// 1. Generate the worked EXAMPLE: a dynamic Widget model with two versions (1.0.0 -> 1.1.0, which adds
		//    Item.quantity) plus the completed migrator + name-matching copier that defaults the new value.
		Path project = work.resolve("project");
		EModelProjectSpec spec = new EModelProjectSpec()
				.setGroupId("com.example").setArtifactId("journey")
				.setBasePackage("com.example.journey").setModelName("Widget")
				.setInitialVersion("1.0.0").setNsUriBase("http://example.com")
				.setHost("example.com").setModelFileBaseName("widget")
				.setGenerated(false).setExample(true);
		ProjectScaffold.generate(spec, project);

		Path modelSrc = project.resolve("model/src/main/java");
		Path modelResources = project.resolve("model/src/main/resources");

		// 2. Compile the generated model code in-process (the migrator, copiers, overlay, evolution builder).
		Path classes = work.resolve("classes");
		InProcessBuild.Result build = InProcessBuild.compile(modelSrc, classes);
		assertTrue("the tooling-generated example must compile in-process; diagnostics:\n" + build.diagnostics,
				build.success);

		// 3. Make the compiled classes the thread's context classloader so the framework's migrator scan
		//    (ClasspathMigratorScanner, which reads the context loader) discovers the freshly compiled migrator.
		ClassLoader previous = Thread.currentThread().getContextClassLoader();
		try (URLClassLoader loader = InProcessBuild.loaderOver(classes)) {
			Thread.currentThread().setContextClassLoader(loader);

			// 4. Build the real evolution from the generated ecores + the scanned migrator, and wire an
			//    upgrading ResourceSet — the exact one-call consumption path an application uses.
			ResourceSet resourceSet = EModelUpgrades.install(new ResourceSetImpl(),
					new WidgetDirectoryEvolutionBuilder(modelResources));

			// 5. Persist a v1.0.0 instance the way a v1 application would have (before Item.quantity existed).
			Path oldFile = writeV1Instance(resourceSet);

			// 6. Load it back through the framework: getResource(oldUri, true) upgrades on load.
			Resource loaded = resourceSet.getResource(URI.createFileURI(oldFile.toString()), true);
			assertUpgraded(loaded);
		} finally {
			Thread.currentThread().setContextClassLoader(previous);
		}
	}

	/** Persist a v1.0.0 Widget (one Item with a label, no quantity) the way a v1 app would have. */
	@SuppressWarnings("unchecked")
	private Path writeV1Instance(ResourceSet resourceSet) throws Exception {
		EPackage pkg = resourceSet.getPackageRegistry().getEPackage(V1);
		assertNotNull("v1.0.0 package registered from the generated ecore", pkg);
		EFactory factory = pkg.getEFactoryInstance();
		EClass widget = (EClass) pkg.getEClassifier("Widget");
		EClass item = (EClass) pkg.getEClassifier("Item");
		EObject root = factory.create(widget);
		root.eSet(widget.getEStructuralFeature("name"), "demo");
		EObject anItem = factory.create(item);
		anItem.eSet(item.getEStructuralFeature("label"), "widget");
		((List<EObject>) root.eGet(widget.getEStructuralFeature("items"))).add(anItem);

		Path oldFile = Files.createTempFile(work, "widget", ".widget");
		// Write with a plain XMI factory so the file is a genuine v1 instance, untouched by the upgrading converter.
		Resource source = new XMIResourceFactoryImpl().createResource(URI.createFileURI(oldFile.toString()));
		source.getContents().add(root);
		source.save(null);
		return oldFile;
	}

	/** The instance came back at the terminal version with the migrator's added Item.quantity defaulted to 1. */
	private void assertUpgraded(Resource loaded) {
		EObject root = loaded.getContents().get(0);
		assertEquals("migrated to the terminal version", V2, root.eClass().getEPackage().getNsURI());
		EObject item = (EObject) ((List<?>) root.eGet(root.eClass().getEStructuralFeature("items"))).get(0);
		Object quantity = item.eGet(item.eClass().getEStructuralFeature("quantity"));
		assertEquals("the generated migrator defaulted Item.quantity", Integer.valueOf(1), quantity);
	}

	/**
	 * A {@link BaseEvolutionBuilder} that sources its versions from the generated model directory (both
	 * generated ecores) and links the migrator chain by scanning the compiled migrator package — the same
	 * scan-derived shape the generated builder uses, but with a filesystem model directory in place of the
	 * plugin.xml classpath scan, so it works against a freshly generated temp project.
	 */
	static final class WidgetDirectoryEvolutionBuilder extends BaseEvolutionBuilder {

		private final EPackageEvolutionBuilderFactory factory;

		WidgetDirectoryEvolutionBuilder(Path modelResources) {
			// getModelDirectory() appends "model/" to this base, yielding <resources>/model/ where the
			// generated ecores live under <host>/<Model>/<version>/widget.ecore.
			String base = modelResources.toUri().toString();
			final String pluginBaseUrl = base.endsWith("/") ? base : base + "/";
			this.factory = new ModelDirectoryEPackageEvolutionBuilderFactory() {
				@Override
				protected String[] getEcoreFileNames(String packageId) {
					return new String[] { "widget.ecore" };
				}

				@Override
				protected String[] getGenModelFileNames(String packageId) {
					return new String[0];
				}

				@Override
				protected MetadataExtractor getMetadataExtractor() {
					// Derive version/packageId/host from each ecore's ACTUAL nsURI (the ground truth), not from
					// fixed filesystem segment offsets — the temp path depth is not a stable index.
					return new NsUriMetadataExtractor();
				}

				@Override
				protected String getModelPluginSymbolicName() {
					return "com.example.journey.model"; // unused standalone (the file URL below is authoritative)
				}

				@Override
				protected String getPluginBaseURL() {
					return pluginBaseUrl;
				}
			};
		}

		@Override
		public EPackageEvolutionBuilderFactory getPackageEvolutionBuilderFactory() {
			return factory;
		}

		@Override
		protected String[] getPackageIds() {
			return new String[] { "Widget" };
		}

		@Override
		public String getNSURIRegExPattern() {
			return "http://example.com/Widget/\\d+\\.\\d+\\.\\d+$";
		}

		@Override
		public void buildEModels() throws VersionedEPackageException {
			buildEModelsFromScan("Widget", MIGRATOR_PACKAGE);
		}

		@Override
		protected String getFileExtension(VersionedEPackageDescriptor descriptor) {
			return "widget";
		}
	}

	/**
	 * Reads a versioned model's metadata straight from the ecore's own nsURI (loaded via
	 * {@link BaseMetadataExtractor#getNsURI}). For {@code http://example.com/Widget/1.0.0} the packageId is
	 * the second-to-last segment ({@code Widget}), the version the last ({@code 1.0.0}), and the scheme+host
	 * {@code http://example.com} — so it is independent of where on disk the ecore happens to sit.
	 */
	static final class NsUriMetadataExtractor extends BaseMetadataExtractor {

		@Override
		public VersionIdentifier extractVersion(URI ecoreFileURI) throws EPackageEvolutionFactoryException {
			URI ns = URI.createURI(getNsURI(ecoreFileURI));
			try {
				return new VersionIdentifier(ns.segment(ns.segmentCount() - 1));
			} catch (VersionException e) {
				throw new EPackageEvolutionFactoryException(e);
			}
		}

		@Override
		public String extractPackageId(URI ecoreFileURI) throws EPackageEvolutionFactoryException {
			URI ns = URI.createURI(getNsURI(ecoreFileURI));
			return ns.segment(ns.segmentCount() - 2);
		}

		@Override
		public String extractNsURISchemeAndHostName(URI ecoreFileURI) throws EPackageEvolutionFactoryException {
			URI ns = URI.createURI(getNsURI(ecoreFileURI));
			return ns.scheme() + "://" + ns.host();
		}
	}

	private static void deleteRecursively(Path dir) throws Exception {
		if (!Files.exists(dir)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(dir)) {
			walk.sorted(Comparator.reverseOrder()).forEach(p -> {
				try {
					Files.delete(p);
				} catch (Exception ignore) {
					// best-effort temp cleanup
				}
			});
		}
	}
}
