package com.humanfactor.emf.util;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.impl.URIHandlerImpl;

/**
 * A {@link org.eclipse.emf.ecore.resource.URIHandler URIHandler} for the
 * {@code temp} scheme: {@code temp:/some/path} maps to
 * {@code <java.io.tmpdir>/some/path}. Lets the upgrade pipeline stage
 * intermediate models in the OS temp directory without hard-coding absolute
 * paths.
 */
public class TempURIHandler extends URIHandlerImpl {

	public static final String TEMP_SCHEME = "temp";

	@Override
	public boolean canHandle(URI uri) {
		return uri != null && TEMP_SCHEME.equals(uri.scheme());
	}

	protected URI toFileURI(URI uri) {
		String tmpDir = System.getProperty("java.io.tmpdir");
		String path = uri.path();
		if (path == null) {
			path = uri.opaquePart();
		}
		File file = new File(tmpDir, path == null ? "" : path);
		return URI.createFileURI(file.getAbsolutePath());
	}

	@Override
	public InputStream createInputStream(URI uri, Map<?, ?> options) throws IOException {
		return super.createInputStream(toFileURI(uri), options);
	}

	@Override
	public OutputStream createOutputStream(URI uri, Map<?, ?> options) throws IOException {
		URI fileURI = toFileURI(uri);
		File parent = new File(fileURI.toFileString()).getParentFile();
		if (parent != null) {
			parent.mkdirs();
		}
		return super.createOutputStream(fileURI, options);
	}

	@Override
	public void delete(URI uri, Map<?, ?> options) throws IOException {
		super.delete(toFileURI(uri), options);
	}

	@Override
	public boolean exists(URI uri, Map<?, ?> options) {
		return super.exists(toFileURI(uri), options);
	}

	@Override
	public Map<String, ?> contentDescription(URI uri, Map<?, ?> options) throws IOException {
		return super.contentDescription(toFileURI(uri), options);
	}
}
