package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.jupiter.api.Test;

import com.humanfactor.emf.tools.spec.EModelProjectSpec.PackagingStyle;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.render.BundleLayout;

/**
 * The BundleLayout seam (§8): the one mapping from packaging to file locations. Native PDE uses the
 * bundle-root {@code src/} + {@code model/} layout with {@code plugin.xml} shipped via {@code bin.includes};
 * Maven and Tycho use the Maven layout ({@code src/main/java} + {@code src/main/resources}) with {@code
 * plugin.xml} shipped by the resources copy. The jar-relative resource dir is the same for every packaging.
 */
class BundleLayoutTest {

	@Test
	void nativePdeUsesTheBundleRootLayoutAndShipsPluginXmlViaBinIncludes() {
		BundleLayout pde = BundleLayout.of(PackagingStyle.PDE);
		assertTrue(pde.isNativePde());
		assertEquals("src", pde.javaDir());
		assertEquals("model", pde.modelDir());
		assertEquals("", pde.resourceRoot());
		assertEquals("plugin.xml", pde.pluginXmlPath());
		assertTrue(pde.pluginXmlShippedViaBinIncludes());
		assertEquals(Paths.get("/bundle/plugin.xml"), pde.pluginXml(Path.of("/bundle")));
	}

	@Test
	void mavenAndTychoUseTheMavenLayoutAndShipPluginXmlViaTheResourcesCopy() {
		for (PackagingStyle style : new PackagingStyle[] { PackagingStyle.MAVEN, PackagingStyle.TYCHO }) {
			BundleLayout layout = BundleLayout.of(style);
			assertFalse(layout.isNativePde(), style + " is not native PDE");
			assertEquals("src/main/java", layout.javaDir());
			assertEquals("src/main/resources/model", layout.modelDir());
			assertEquals("src/main/resources", layout.resourceRoot());
			assertEquals("src/main/resources/plugin.xml", layout.pluginXmlPath());
			assertFalse(layout.pluginXmlShippedViaBinIncludes(), style + " ships plugin.xml via the resources copy");
			assertEquals(Paths.get("/bundle/src/main/resources/plugin.xml"), layout.pluginXml(Path.of("/bundle")));
		}
	}

	@Test
	void resourceSourceDirIsTheCorpusDirForPdeAndTheResourceRootForMaven() {
		// The source folder callers ensure exists so build.properties / .classpath resolve.
		assertEquals("model", BundleLayout.of(PackagingStyle.PDE).resourceSourceDir());
		assertEquals("src/main/resources", BundleLayout.of(PackagingStyle.MAVEN).resourceSourceDir());
		assertEquals("src/main/resources", BundleLayout.of(PackagingStyle.TYCHO).resourceSourceDir());
	}

	@Test
	void theJarRelativeResourceDirIsPackagingIndependent() {
		for (PackagingStyle style : PackagingStyle.values()) {
			assertEquals("model", BundleLayout.of(style).jarResourceDir(),
					style + " ships its Ecores at the same jar-relative model/ location");
		}
	}

	@Test
	void managedBinIncludesShipsModelOnlyForNativePdeCorpusBundles() {
		// Native PDE has no resources copy, so a corpus bundle must name model/ in bin.includes.
		assertEquals(java.util.List.of("META-INF/", ".", "model/"),
				BundleLayout.of(PackagingStyle.PDE).managedBinIncludes(true));
		// A native-PDE non-corpus bundle (e.g. a runtime bundle) ships no model/.
		assertEquals(java.util.List.of("META-INF/", "."),
				BundleLayout.of(PackagingStyle.PDE).managedBinIncludes(false));
		// Maven/Tycho copy the corpus to the output root, so it ships via '.'; listing model/ would duplicate it.
		for (PackagingStyle style : new PackagingStyle[] { PackagingStyle.MAVEN, PackagingStyle.TYCHO }) {
			assertEquals(java.util.List.of("META-INF/", "."), BundleLayout.of(style).managedBinIncludes(true),
					style + " ships its corpus via the resources copy, not a bin.includes model/ entry");
		}
	}

	@Test
	void ofSpecReadsThePackagingFromTheSpec() {
		assertTrue(BundleLayout.of(new EModelProjectSpec().setPackaging(PackagingStyle.PDE)).isNativePde());
		assertFalse(BundleLayout.of(new EModelProjectSpec().setPackaging(PackagingStyle.TYCHO)).isNativePde());
	}
}
