package com.humanfactor.emf.emodel.evolutionbuilder;

import com.humanfactor.emf.emodel.ResourceType;

/**
 * An immutable, framework-model-free declaration of one pattern content handler: the {@code id}, the
 * nsURI {@code regEx} that selects which resources it handles, and the {@code xmlResourceType} to read
 * them as. It is the unit {@link AbstractEvolutionBuilder#getContentHandlerDefinitions()} supplies and
 * {@link AbstractEvolutionBuilder#buildContentHandler()} turns into a {@code
 * PatternContentHandlerDescriptor} — the content-handler facet of the "authored" overlay layer
 * (see {@code docs/EModel-Evolution-Authority-Design.md}), lifted out of the hardcoded single-handler
 * construction so a model can declare its handler(s) as data.
 *
 * <p>The default keeps exactly one handler, derived from the builder's model-specific
 * {@link AbstractEvolutionBuilder#getNSURIRegExPattern() nsURI pattern}. A builder that needs several
 * (e.g. distinct patterns per resource type) overrides {@code getContentHandlerDefinitions()}.
 */
public final class ContentHandlerDefinition {

	private final String id;
	private final String regEx;
	private final ResourceType xmlResourceType;

	public ContentHandlerDefinition(String id, String regEx, ResourceType xmlResourceType) {
		this.id = id;
		this.regEx = regEx;
		this.xmlResourceType = xmlResourceType;
	}

	public String getId() {
		return id;
	}

	/** The nsURI regular expression selecting the resources this handler applies to. */
	public String getRegEx() {
		return regEx;
	}

	public ResourceType getXmlResourceType() {
		return xmlResourceType;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof ContentHandlerDefinition)) {
			return false;
		}
		ContentHandlerDefinition other = (ContentHandlerDefinition) o;
		return eq(id, other.id) && eq(regEx, other.regEx) && xmlResourceType == other.xmlResourceType;
	}

	private static boolean eq(Object a, Object b) {
		return a == null ? b == null : a.equals(b);
	}

	@Override
	public int hashCode() {
		int h = id == null ? 0 : id.hashCode();
		h = 31 * h + (regEx == null ? 0 : regEx.hashCode());
		h = 31 * h + (xmlResourceType == null ? 0 : xmlResourceType.hashCode());
		return h;
	}

	@Override
	public String toString() {
		return "ContentHandlerDefinition[id='" + id + "', regEx=" + regEx + ", " + xmlResourceType + "]";
	}
}
