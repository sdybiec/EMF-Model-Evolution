package com.humanfactor.emf.emodel.evolutionbuilder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import com.humanfactor.emf.emodel.ContentHandlerDescriptor;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.PatternContentHandlerDescriptor;
import com.humanfactor.emf.emodel.ResourceType;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.evolutionbuilder.AbstractEvolutionBuilder;
import com.humanfactor.emf.emodel.evolutionbuilder.ContentHandlerDefinition;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;

/**
 * Locks the extraction of the content handler from hardcoded construction in {@code
 * AbstractEvolutionBuilder.buildContentHandler()} into a merged list of {@link ContentHandlerDefinition}
 * (see {@code docs/EModel-Evolution-Authority-Design.md}, phase 1). The default must reproduce the
 * former single handler derived from {@code getNSURIRegExPattern()}, and an overriding builder must be
 * able to declare several.
 */
public class EvolutionContentHandlerOverlayTest {

	private static final String PATTERN = "http://acme\\.com/foo/\\d+\\.\\d+\\.\\d+$";

	/** A minimal builder that only exercises {@code buildContentHandler()}. */
	private static class ProbeBuilder extends AbstractEvolutionBuilder {
		private final List<ContentHandlerDefinition> handlers;

		ProbeBuilder(List<ContentHandlerDefinition> handlers) {
			this.handlers = handlers;
		}

		EModelEvolution buildHandlers() throws EPackageEvolutionFactoryException {
			createNewEModelEvolution();
			buildContentHandler();
			return getEModelEvolution();
		}

		@Override
		protected List<ContentHandlerDefinition> getContentHandlerDefinitions() {
			return handlers == null ? super.getContentHandlerDefinitions() : handlers;
		}

		@Override
		public String getNSURIRegExPattern() {
			return PATTERN;
		}

		@Override
		protected String[] getPackageIds() {
			return new String[0];
		}

		@Override
		public void buildPackageEvolutions() throws EPackageEvolutionFactoryException {
		}

		@Override
		public void buildEModels() throws VersionedEPackageException {
		}

		@Override
		protected String getFileExtension(VersionedEPackageDescriptor descriptor) {
			return "xmi";
		}
	}

	@Test
	public void defaultReproducesTheSingleHandlerDerivedFromTheNsUriPattern() throws Exception {
		List<ContentHandlerDescriptor> handlers = new ProbeBuilder(null).buildHandlers().getContentHandlers();

		assertEquals("one handler by default", 1, handlers.size());
		ContentHandlerDescriptor handler = handlers.get(0);
		assertTrue("is a pattern handler", handler instanceof PatternContentHandlerDescriptor);
		assertEquals("id unchanged", "", handler.getId());
		assertEquals("resource type unchanged", ResourceType.XMI, handler.getXmlResourceType());
		assertEquals("pattern taken from getNSURIRegExPattern()", PATTERN,
				((PatternContentHandlerDescriptor) handler).getNsURIPattern().pattern());
	}

	@Test
	public void multipleDefinitionsAreMergedInOrder() throws Exception {
		List<ContentHandlerDefinition> defs = Arrays.asList(
				new ContentHandlerDefinition("", PATTERN, ResourceType.XMI),
				new ContentHandlerDefinition("legacy", "http://old\\.acme\\.com/foo$", ResourceType.XML));

		List<ContentHandlerDescriptor> handlers = new ProbeBuilder(defs).buildHandlers().getContentHandlers();

		assertEquals("both handlers merged", 2, handlers.size());
		assertEquals("", handlers.get(0).getId());
		assertEquals(ResourceType.XMI, handlers.get(0).getXmlResourceType());
		assertEquals(PATTERN, ((PatternContentHandlerDescriptor) handlers.get(0)).getNsURIPattern().pattern());
		assertEquals("legacy", handlers.get(1).getId());
		assertEquals(ResourceType.XML, handlers.get(1).getXmlResourceType());
		assertEquals("http://old\\.acme\\.com/foo$",
				((PatternContentHandlerDescriptor) handlers.get(1)).getNsURIPattern().pattern());
	}
}
