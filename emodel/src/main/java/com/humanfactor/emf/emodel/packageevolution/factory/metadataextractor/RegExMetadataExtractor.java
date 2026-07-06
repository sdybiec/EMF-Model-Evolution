package com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor;

import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

public class RegExMetadataExtractor extends BaseMetadataExtractor {

	public static String ENCODED_DIRECTORY_REGEX = "(([a-zA-Z0-9]([a-zA-Z0-9\\-]{0,61}[a-zA-Z0-9])?\\.)+([a-zA-Z]{2,6}))/(([a-zA-Z][a-zA-Z0-9\\-]?[a-zA-Z0-9])+)/(\\d+\\.\\d+\\.\\d+)$";
	
	// ENCODED_DIRECTORY_REGEX:
	// (([a-zA-Z0-9]([a-zA-Z0-9\-]{0,61}[a-zA-Z0-9])?\.)+([a-zA-Z]{2,6}))/(([a-zA-Z][a-zA-Z0-9\-]?[a-zA-Z0-9])+)/(\d+\.\d+\.\d+)$
	// input: /home/username/www.somesite.com/Library/1.2.0
	// regex match:
	// Found 1 match(es):
	// start=15, end=45
	// Group(0) = www.somesite.com/Library/1.2.0
	// Group(1) = www.somesite.com
	// Group(2) = somesite.
	// Group(3) = omesite
	// Group(4) = com
	// Group(5) = Library
	// Group(6) = ry
	// Group(7) = 1.2.0
	
	private String encodedDirectoryRegEx;
	private int versionMatchGroup;
	private int packageIdMatchGroup;
	private int namespaceAndHostNameMatchGroup;
	
	private String nsScheme;

	public RegExMetadataExtractor() {
		this(ENCODED_DIRECTORY_REGEX, 7, 5, 1, "http");
	}

	public RegExMetadataExtractor(String encodedDirectoryRegEx, int versionMatchGroup,
			int packageIdMatchGroup, int namespaceAndHostNameMatchGroup, String nsScheme) {
		super();
		this.encodedDirectoryRegEx = encodedDirectoryRegEx;
		this.versionMatchGroup = versionMatchGroup;
		this.packageIdMatchGroup = packageIdMatchGroup;
		this.namespaceAndHostNameMatchGroup = namespaceAndHostNameMatchGroup;
		this.nsScheme = nsScheme;
	}

	public VersionIdentifier extractVersion(URI fileURI) throws EPackageEvolutionFactoryException {
		VersionIdentifier versionId;
		String versionString = getMatchGroup(fileURI, versionMatchGroup);
		try {
			versionId = new VersionIdentifier(versionString);
		} catch (VersionException e) {
			throw new EPackageEvolutionFactoryException("Bad version string '" + versionString + "'");
		}
		return versionId;
	}

	public String extractPackageId(URI fileURI) throws EPackageEvolutionFactoryException {
		return getMatchGroup(fileURI, packageIdMatchGroup);
	}

	public String extractNsURISchemeAndHostName(URI fileURI) throws EPackageEvolutionFactoryException {
		return nsScheme + "://" + getMatchGroup(fileURI, namespaceAndHostNameMatchGroup);
	}
	
	public String getMatchGroup(URI fileURI, int index) throws EPackageEvolutionFactoryException {
		MatchResult matchResult;
		Pattern regExPattern = Pattern.compile(encodedDirectoryRegEx);
		String path = fileURI.path();
		Matcher matcher = regExPattern.matcher(path);
		if (matcher.find()) {
			matchResult = matcher.toMatchResult();
		} else {
			throw new EPackageEvolutionFactoryException("No regular expression match found for directory " + path);
		}

		String matchGroup;
		try {
			matchGroup = matchResult.group(index);
		} catch (IndexOutOfBoundsException e) {
			throw new EPackageEvolutionFactoryException(e);
		}

		return matchGroup;
	}

}
