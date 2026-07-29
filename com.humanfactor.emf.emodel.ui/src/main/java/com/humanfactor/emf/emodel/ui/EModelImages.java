package com.humanfactor.emf.emodel.ui;

import java.net.URL;

import org.eclipse.core.runtime.FileLocator;
import org.eclipse.core.runtime.Path;
import org.eclipse.jface.resource.ImageDescriptor;
import org.osgi.framework.FrameworkUtil;

/**
 * Loads the plug-in's branded images (the Cambium wizard banners) as {@link ImageDescriptor}s from
 * the bundle's {@code icons/} folder. Returns {@code null} rather than throwing when an image is
 * missing or cannot be rendered (e.g. an SVG on an Eclipse without SVG support), so callers can
 * pass the result straight to {@code setDefaultPageImageDescriptor} and simply get no banner.
 */
public final class EModelImages {

	private EModelImages() {
	}

	/** The banner for a wizard, by icon file name (e.g. {@code "wizard-adopt.svg"}), or {@code null}. */
	public static ImageDescriptor wizardBanner(String fileName) {
		return descriptor("icons/wizards/" + fileName);
	}

	/** The image at a bundle-relative path (e.g. {@code "icons/cambium-ovr.svg"}), or {@code null} if absent. */
	public static ImageDescriptor descriptor(String bundlePath) {
		try {
			URL url = FileLocator.find(FrameworkUtil.getBundle(EModelImages.class), new Path(bundlePath), null);
			return url == null ? null : ImageDescriptor.createFromURL(url);
		} catch (Exception e) {
			return null;
		}
	}
}
