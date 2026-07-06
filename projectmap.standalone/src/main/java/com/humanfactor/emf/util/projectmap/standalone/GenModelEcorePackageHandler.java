package com.humanfactor.emf.util.projectmap.standalone;

import org.eclipse.emf.common.util.URI;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * GenModelEcorePackageHandler provides the SAX callbacks to support reading the
 * genPackages element in a genmodel file and invoking {@link addDynamicEcorePackage()}
 * for each encounter.
 */
public class GenModelEcorePackageHandler extends DefaultHandler {

	public static final String genmodelTag = "genmodel:GenModel";

	public static final String genPackagesTag = "genPackages";
	
	public static final String nestedGenPackagesTag = "nestedGenPackages";

	public static final String ecorePackageTag = "ecorePackage";

	public static final String ecorePackageAttribute = "ecorePackage";

	public static final String hrefAttribute = "href";

	protected final IPackageDescriptor.Internal packageDescriptor;

	private int genmodelCount = 0;

	private int genPackagesCount = 0;
	
	private int nestedGenPackagesCount = 0;

	private int ecorePackageCount = 0;

	public GenModelEcorePackageHandler(IPackageDescriptor.Internal packageDescriptor) {
		this.packageDescriptor = packageDescriptor;
	}

	@Override
	public void endElement(String uri, String localName, String qName) throws SAXException {
		if (genmodelCount == 1) {
			if (genmodelTag.equals(qName)) {
				genmodelCount--;
			}
			if (genPackagesCount == 1) {
				if (genPackagesTag.equals(qName)) {
					genPackagesCount--;
				}
				if (ecorePackageCount == 1) {
					if (ecorePackageTag.equals(qName)) {
						ecorePackageCount--;
					}
				}
			}
		}
	}

	/**
	 * <pre>
	 * <extension point="org.eclipse.emf.ecore.generated_package">
	  <package
	        uri="http://www.humanfactor.com/Library/1.0.0"
	        class="com.humanfactor.emf.emodel.manager.test.model.library100.LibraryPackage"
	        genModel="model/www.humanfactor.com/Library/1.0.0/library.genmodel"/>
	   </extension>
	 * </pre>
	 * 
	 * 
	 */
	@Override
	public void startElement(String uri, String localName, String qName, Attributes attributes) throws SAXException {
		if (genmodelCount == 0) {
			if (genmodelTag.equals(qName)) {
				genmodelCount++;
			}
		} else if (genmodelCount == 1) {
			if ((genPackagesCount == 0) && genPackagesTag.equals(qName)) {
				genPackagesCount++;
				String ecorePackagePath = attributes.getValue(ecorePackageAttribute);
				if (ecorePackagePath != null) {
					URI dynamicPackagePathURI = resolveDynamicPackagePath(ecorePackagePath);
					packageDescriptor.addDynamicPackage(dynamicPackagePathURI.toString());
					//packageDescriptor.addDynamicPackage(ecorePackagePath);
				}
			} else if ((genPackagesCount == 1) && ecorePackageTag.equals(qName)) {
				ecorePackageCount++;
				String ecorePackage = attributes.getValue(hrefAttribute);
				URI dynamicPackagePathURI = resolveDynamicPackagePath(ecorePackage);
				packageDescriptor.addDynamicPackage(dynamicPackagePathURI.toString());
				//packageDescriptor.addDynamicPackage(ecorePackage);
			} else if ((genPackagesCount == 1) && nestedGenPackagesTag.equals(qName)) {
				nestedGenPackagesCount++;
				String ecorePackage = attributes.getValue(ecorePackageAttribute);
				URI dynamicPackagePathURI = resolveDynamicPackagePath(ecorePackage);
				//packageDescriptor.addNestedPackage(nsURI));
				//packageDescriptor.addDynamicPackage(ecorePackage);
			}
		}
	}
	
	private URI resolveDynamicPackagePath(String ecorePackagePath) {
		URI ecorePackagePathURI = URI.createURI(ecorePackagePath);
		URI locationURI = packageDescriptor.getProjectDescriptor().getLocationURI();
		URI absoluteGenModelURI = packageDescriptor.getGenModelURI().resolve(locationURI);
		URI absolutePackageURI = ecorePackagePathURI.resolve(absoluteGenModelURI);
		URI dynamicPackagePathURI = absolutePackageURI.deresolve(locationURI, true, true, true);
		return dynamicPackagePathURI.trimFragment();
	}
}