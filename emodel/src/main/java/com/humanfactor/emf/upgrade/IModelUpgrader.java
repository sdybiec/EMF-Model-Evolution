package com.humanfactor.emf.upgrade;

import java.io.IOException;
import java.io.InputStream;

import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.ecore.resource.ResourceSet;

public interface IModelUpgrader {

	InputStream upgradeModel(InputStream inputStream, String sourceContentType, String targetContentType,
			Monitor monitor) throws IOException, ModelEvolutionException, ResourceLoadException;

	boolean needsUpgrade(String sourceContentType) throws ModelEvolutionException;

	int getNumberOfUpgradesNeeded(String sourceContentType, String targetContentType) throws ModelEvolutionException;

	int getUpgradedFileSize();

	String getMostRecentContentType();

	void setResourceSet(ResourceSet resourceSet);
}
