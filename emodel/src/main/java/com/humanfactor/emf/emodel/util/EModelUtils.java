package com.humanfactor.emf.emodel.util;

import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Filesystem helpers used by the directory-scanning package-evolution builders.
 */
public class EModelUtils {

	private EModelUtils() {
	}

	/**
	 * Recursively collects every regular file under {@code root} (directories
	 * themselves are not included) and returns an iterator over them. Returns an
	 * empty iterator if {@code root} is null or not a directory.
	 *
	 * @param root the directory to walk.
	 * @return an iterator over all files in the tree.
	 */
	public static Iterator<File> filesInTree(File root) {
		List<File> files = new ArrayList<File>();
		collect(root, files);
		return files.iterator();
	}

	private static void collect(File file, List<File> files) {
		if (file == null || !file.exists()) {
			return;
		}
		if (file.isDirectory()) {
			File[] children = file.listFiles();
			if (children != null) {
				for (File child : children) {
					collect(child, files);
				}
			}
		} else {
			files.add(file);
		}
	}
}
