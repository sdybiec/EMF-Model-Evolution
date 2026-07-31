package com.humanfactor.emf.tools.project;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Discovers what a project contains for the Eclipse tooling's dropdowns and the Lineage view — the
 * versions of a model (from the corpus layout {@code <modelDir>/<host>/<Model>/<version>/}), each
 * version's Ecore, and whether a project is still a <em>pre-adoption</em> flat EMF model. JDK-only and
 * {@code Path}-based so the same discovery backs the wizards (over an {@code IProject}'s location) and
 * a headless caller.
 */
public final class ModelDiscovery {

	private ModelDiscovery() {
	}

	/**
	 * The versions of {@code modelName} found under {@code modelDir/host/modelName/}, ascending. A
	 * subdirectory counts as a version only if its name parses as a {@link Version}.
	 */
	public static List<String> findVersions(Path modelDir, String host, String modelName) throws IOException {
		Path base = modelDir.resolve(host).resolve(modelName);
		List<Version> versions = new ArrayList<Version>();
		if (Files.isDirectory(base)) {
			try (DirectoryStream<Path> dirs = Files.newDirectoryStream(base)) {
				for (Path dir : dirs) {
					if (!Files.isDirectory(dir)) {
						continue;
					}
					try {
						versions.add(Version.parse(dir.getFileName().toString()));
					} catch (ScaffoldException notAVersion) {
						// skip non-version directories
					}
				}
			}
		}
		Collections.sort(versions, new Comparator<Version>() {
			public int compare(Version a, Version b) {
				return a.compareTo(b);
			}
		});
		List<String> result = new ArrayList<String>();
		for (Version v : versions) {
			result.add(v.toString());
		}
		return result;
	}

	/** The Ecore for a given version, or {@code null} if absent. */
	public static Path findVersionEcore(Path modelDir, String host, String modelName, String version,
			String modelFileBaseName) {
		Path ecore = modelDir.resolve(host).resolve(modelName).resolve(version)
				.resolve(modelFileBaseName + ".ecore");
		return Files.isRegularFile(ecore) ? ecore : null;
	}

	/**
	 * Whether {@code modelDir} looks like a <em>pre-adoption</em> brown-field model: it holds a flat
	 * {@code .ecore} (directly, or one level down) with no versioned {@code <host>/<Model>/<version>/}
	 * layout yet. Such a project is offered <b>Adopt</b> rather than the evolution actions.
	 */
	public static boolean looksPreAdoption(Path modelDir) throws IOException {
		if (!Files.isDirectory(modelDir)) {
			return false;
		}
		boolean flatEcore = false;
		try (DirectoryStream<Path> top = Files.newDirectoryStream(modelDir)) {
			for (Path entry : top) {
				if (isEcore(entry)) {
					flatEcore = true;
				} else if (Files.isDirectory(entry)) {
					try (DirectoryStream<Path> nested = Files.newDirectoryStream(entry)) {
						for (Path child : nested) {
							if (isEcore(child)) {
								flatEcore = true;
							}
						}
					}
				}
			}
		}
		return flatEcore && !hasVersionedLayout(modelDir);
	}

	/** Whether any {@code <host>/<Model>/<version>/} versioned directory exists under {@code modelDir}. */
	private static boolean hasVersionedLayout(Path modelDir) throws IOException {
		return corpusCoordinates(modelDir) != null;
	}

	/**
	 * The {@code [host, segment]} of the first versioned corpus found under {@code modelDir} — i.e. a
	 * {@code <host>/<segment>/<version>/} where {@code <version>} parses as a {@link Version} — or
	 * {@code null} if none. Derives the corpus grouping directory (host) and packageId (segment) from the
	 * on-disk layout itself, so a caller need not know them from project settings (which a brown-field
	 * project adopted before those settings existed may lack).
	 */
	public static String[] corpusCoordinates(Path modelDir) throws IOException {
		if (!Files.isDirectory(modelDir)) {
			return null;
		}
		try (DirectoryStream<Path> hosts = Files.newDirectoryStream(modelDir)) {
			for (Path host : hosts) {
				if (!Files.isDirectory(host)) {
					continue;
				}
				try (DirectoryStream<Path> segments = Files.newDirectoryStream(host)) {
					for (Path segment : segments) {
						if (!Files.isDirectory(segment)) {
							continue;
						}
						try (DirectoryStream<Path> versions = Files.newDirectoryStream(segment)) {
							for (Path version : versions) {
								if (Files.isDirectory(version)) {
									try {
										Version.parse(version.getFileName().toString());
										return new String[] { host.getFileName().toString(),
												segment.getFileName().toString() };
									} catch (ScaffoldException notAVersion) {
										// keep looking
									}
								}
							}
						}
					}
				}
			}
		}
		return null;
	}

	private static boolean isEcore(Path p) {
		return Files.isRegularFile(p) && p.getFileName().toString().endsWith(".ecore");
	}
}
