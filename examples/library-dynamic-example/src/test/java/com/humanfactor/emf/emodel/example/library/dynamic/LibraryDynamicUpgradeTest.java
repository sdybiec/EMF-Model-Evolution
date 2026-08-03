package com.humanfactor.emf.emodel.example.library.dynamic;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.Diagnostician;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.impl.RootXMLContentHandlerImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import org.junit.jupiter.api.Test;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.evolutionbuilder.EModelEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.example.library.dynamic.runtime.LibraryDynamicEvolutionBuilder;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.upgrade.IModelUpgrader;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.emodel.upgrade.contenthandler.NamespaceVersionExtractorContentHandler;
import com.humanfactor.emf.emodel.upgrade.contenthandler.SingleAttributeVersionExtractorContentHandler;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Probe/acceptance for the all-dynamic Library example: bootstrap the evolution from the .ecore corpus, load
 * the 0.5.0 gutenberg golden, and upgrade it across the whole lineage to 2.4.0 with the reflective copier
 * series — then validate the result. No generated Java is on the classpath.
 */
class LibraryDynamicUpgradeTest {

	@Test
	void upgradesEarliestGoldenToTerminalAndValidates() throws Exception {
		String modelBaseUrl = resolveModelBaseUrl();
		ResourceSet resourceSet = new ResourceSetImpl();

		// Build the all-dynamic evolution from the .ecore corpus.
		EModelEvolution evolution = new EModelEvolutionBuilderFactory(
				new LibraryDynamicEvolutionBuilder(modelBaseUrl)).createEModelEvolution();

		// Register every version's package(s) + a generic XMI resource factory keyed by content type, so the
		// pipeline can read/write each format (mirrors the framework's standalone registry setup).
		for (EModel model : evolution.getModels()) {
			for (VersionedEPackageDescriptor descriptor : model.getDependentEPackages()) {
				EPackage ePackage = descriptor.getEPackage();
				registerWithSubpackages(resourceSet, ePackage);
			}
			String contentType = model.getResourceDescriptor().getContentType();
			resourceSet.getResourceFactoryRegistry().getContentTypeToFactoryMap()
					.put(contentType, new XMIResourceFactoryImpl());
			Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap()
					.put(contentType, new XMIResourceFactoryImpl());
		}

		VersionIdentifier terminal = new VersionIdentifier(2, 4, 0);
		String terminalNsURI = evolution.findEModel(terminal).getResourceDescriptor().getContentType();
		assertNotNull(resourceSet.getPackageRegistry().getEPackage(terminalNsURI), "2.4.0 package registered");

		// Upgrading converter with the version extractors that detect 0.5.0..2.4.0.
		IModelUpgrader upgrader = new EModelEvolutionModelUpgrader(evolution);
		upgrader.setResourceSet(resourceSet);
		UpgradingURIConverter converter = new UpgradingURIConverter(upgrader);
		Pattern nsPattern = Pattern.compile("http://www.humanfactor.com/Library/\\d+\\.\\d+\\.\\d+$");
		converter.getContentHandlers().add(new NamespaceVersionExtractorContentHandler(null,
				new String[] { "library" }, RootXMLContentHandlerImpl.XMI_KIND, nsPattern, null, "\\d+\\.\\d+\\.\\d+"));
		converter.getContentHandlers().add(new SingleAttributeVersionExtractorContentHandler(null,
				new String[] { "library" }, RootXMLContentHandlerImpl.XMI_KIND, "http:///www.humanfactor.com/Library",
				null, "version"));
		resourceSet.setURIConverter(converter);

		// Load the 0.5.0 golden and upgrade it to 2.4.0 in one pipeline pass.
		URI sourceURI = URI.createFileURI(new File("instances/gutenberg-0.5.0.library").getAbsolutePath());
		Map<String, Object> options = new HashMap<String, Object>();
		options.put(UpgradingURIConverter.OPTION_TARGET_MODEL_CONTENT_TYPE, terminalNsURI);
		options.put(UpgradingURIConverter.OPTION_PROGRESS_MONITOR, new BasicMonitor.Printing(System.out));
		InputStream in = converter.createInputStream(sourceURI, options);

		URI upgradedURI = URI.createURI("upgraded:/2.4.0/gutenberg.library");
		Resource upgraded = resourceSet.createResource(upgradedURI, terminalNsURI);
		upgraded.load(in, null);
		EcoreUtil.resolveAll(upgraded);

		assertFalse(upgraded.getContents().isEmpty(), "upgrade to 2.4.0 produced a root object");
		EObject root = upgraded.getContents().get(0);
		assertTrue(root.eClass().getEPackage().getNsURI().endsWith("/2.4.0"),
				"root is a 2.4.0 object, got " + root.eClass().getEPackage().getNsURI());

		org.eclipse.emf.common.util.Diagnostic d = Diagnostician.INSTANCE.validate(root);
		assertTrue(d.getSeverity() < org.eclipse.emf.common.util.Diagnostic.ERROR,
				"upgraded 2.4.0 instance validates clean: " + d);
	}

	private static void registerWithSubpackages(ResourceSet rs, EPackage ePackage) {
		if (ePackage.getNsURI() != null) {
			rs.getPackageRegistry().put(ePackage.getNsURI(), ePackage);
			EPackage.Registry.INSTANCE.put(ePackage.getNsURI(), ePackage);
		}
		for (EPackage sub : ePackage.getESubpackages()) {
			registerWithSubpackages(rs, sub);
		}
	}

	private static String resolveModelBaseUrl() {
		java.net.URL model = LibraryDynamicUpgradeTest.class.getClassLoader().getResource("model");
		assertNotNull(model, "model/ corpus is on the classpath");
		String s = model.toString();
		// getPluginBaseURL()+"model/" must equal the model dir; return the parent (strip trailing "model" or "model/").
		if (s.endsWith("/")) {
			s = s.substring(0, s.length() - 1);
		}
		return s.substring(0, s.length() - "model".length());
	}
}
