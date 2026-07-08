package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * Runs a composite <b>bump-and-freeze</b> version add in one atomic-in-intent operation,
 * removing the manual, order-sensitive steps that a hand-run version bump gets wrong.
 *
 * <p>Given the living (newest, unversioned) model's {@code .ecore}, it:
 * <ol>
 * <li><b>Freezes</b> the <i>current</i> schema into a version-suffixed snapshot under the
 * corpus layout ({@code <host>/<Model>/<oldVersion>/}), renaming only the root package to
 * {@code <model><digits>} (e.g. {@code library230}) so it coexists with the living package
 * on one classpath. The snapshot's nsURI stays the outgoing version. The living {@code
 * .genmodel} is copied alongside it when supplied.</li>
 * <li><b>Bumps</b> the living {@code .ecore}'s nsURI in place to the new version.</li>
 * <li><b>Scaffolds</b> the copier/migrator pair from the frozen snapshot (source) to the
 * living package (target), type-safe against both generated models.</li>
 * </ol>
 *
 * <p>The freeze reads the living Ecore into memory <i>before</i> the bump and writes the
 * snapshot from that captured content, so the snapshot can never accidentally capture a
 * post-edit schema — the classic "froze the wrong version" slip is structurally impossible.
 * Because the nsURI carries version identity, the bump also guarantees the new version and
 * the frozen one no longer collide.
 *
 * <p>UI-agnostic: JDK-only (DOM for the Ecore rewrites), no Maven or Eclipse dependency.
 */
public final class BumpAndFreezeEngine {

	private BumpAndFreezeEngine() {
	}

	/** What the run did — for reporting and testing. */
	public static final class Result {
		private final String outgoingVersion;
		private final List<Path> frozen;
		private final Path bumped;
		private final List<Path> migrator;
		private final boolean bumpApplied;

		Result(String outgoingVersion, List<Path> frozen, Path bumped, boolean bumpApplied, List<Path> migrator) {
			this.outgoingVersion = outgoingVersion;
			this.frozen = frozen;
			this.bumped = bumped;
			this.bumpApplied = bumpApplied;
			this.migrator = migrator;
		}

		/** The outgoing version read from the living Ecore (the one that was frozen). */
		public String getOutgoingVersion() {
			return outgoingVersion;
		}

		/** Files written for the frozen snapshot (empty if it already existed and not overwriting). */
		public List<Path> getFrozenFiles() {
			return frozen;
		}

		/** The living Ecore whose nsURI was bumped. */
		public Path getBumpedEcore() {
			return bumped;
		}

		/** True when the bump changed the file; false if it was already at the new version. */
		public boolean isBumpApplied() {
			return bumpApplied;
		}

		/** Files written for the copier/migrator pair (empty if they already existed). */
		public List<Path> getMigratorFiles() {
			return migrator;
		}
	}

	public static Result run(BumpAndFreezeSpec spec) throws ScaffoldException, IOException {
		requireIdentifierish("modelName", spec.getModelName());
		requirePackage("basePackage", spec.getBasePackage());
		if (spec.getLivingEcore() == null || !Files.isRegularFile(spec.getLivingEcore())) {
			throw new ScaffoldException("livingEcore not found: " + spec.getLivingEcore());
		}
		Version newVersion = Version.parse(spec.getNewVersion());

		// Read the living Ecore ONCE, before touching anything.
		String livingXml = new String(Files.readAllBytes(spec.getLivingEcore()), StandardCharsets.UTF_8);
		Document livingDoc = parse(livingXml);
		Element root = livingDoc.getDocumentElement();
		String oldNsUri = root.getAttribute("nsURI");
		String livingPackageName = root.getAttribute("name");
		if (oldNsUri.isEmpty() || livingPackageName.isEmpty()) {
			throw new ScaffoldException("living Ecore root EPackage is missing nsURI/name: " + spec.getLivingEcore());
		}

		NsUri parsed = NsUri.parse(oldNsUri, spec.getModelName());
		Version oldVersion = Version.parse(parsed.version);
		if (newVersion.compareTo(oldVersion) <= 0) {
			throw new ScaffoldException("newVersion (" + newVersion + ") must exceed the living version ("
					+ oldVersion + ") read from " + spec.getLivingEcore());
		}
		String newNsUri = parsed.base + "/" + spec.getModelName() + "/" + newVersion;

		List<Path> frozenFiles = new ArrayList<Path>();

		// 1. Freeze: version-suffixed root package name, nsURI unchanged (still the old version).
		String frozenPackageName = spec.getModelName().toLowerCase() + oldVersion.compact();
		Path frozenDir = spec.getModelDirectory().resolve(parsed.host).resolve(spec.getModelName())
				.resolve(oldVersion.toString());

		Document frozenDoc = parse(livingXml); // fresh parse of the captured pre-bump content
		frozenDoc.getDocumentElement().setAttribute("name", frozenPackageName);
		frozenFiles.addAll(writeXml(frozenDir, fileName(spec.getLivingEcore()), frozenDoc, spec.isOverwrite()));

		if (spec.getLivingGenmodel() != null) {
			if (!Files.isRegularFile(spec.getLivingGenmodel())) {
				throw new ScaffoldException("livingGenmodel not found: " + spec.getLivingGenmodel());
			}
			byte[] genmodel = Files.readAllBytes(spec.getLivingGenmodel());
			frozenFiles.addAll(writeBytes(frozenDir, fileName(spec.getLivingGenmodel()), genmodel, spec.isOverwrite()));
		}

		// 2. Bump: rewrite the living nsURI in place (targeted string replace → minimal diff).
		boolean bumpApplied = false;
		if (!oldNsUri.equals(newNsUri)) {
			String bumpedXml = livingXml.replace("nsURI=\"" + oldNsUri + "\"", "nsURI=\"" + newNsUri + "\"");
			if (!bumpedXml.equals(livingXml)) {
				Files.write(spec.getLivingEcore(), bumpedXml.getBytes(StandardCharsets.UTF_8));
				bumpApplied = true;
			}
		}

		// 3. Migrator: frozen snapshot (source) -> living package (target), type-safe on both ends.
		MigratorSpec migratorSpec = new MigratorSpec()
				.setModelName(spec.getModelName())
				.setSourceVersion(oldVersion.toString())
				.setTargetVersion(newVersion.toString())
				.setBasePackage(spec.getBasePackage())
				.setNsUriBase(parsed.base)
				.setGeneratedSource(true)
				.setGeneratedTarget(true)
				.setGeneratedBasePackage(spec.getBasePackage())
				.setTargetGeneratedPackage(spec.getBasePackage() + "." + livingPackageName)
				.setScenario(spec.getScenario());
		List<Path> migratorFiles = MigratorScaffold.generate(migratorSpec, spec.getOutputDirectory(),
				spec.isOverwrite());

		return new Result(oldVersion.toString(), frozenFiles, spec.getLivingEcore(), bumpApplied, migratorFiles);
	}

	/** Parsed {@code <base>/<Model>/<version>} nsURI. */
	private static final class NsUri {
		final String base;
		final String host;
		final String version;

		private NsUri(String base, String host, String version) {
			this.base = base;
			this.host = host;
			this.version = version;
		}

		static NsUri parse(String nsUri, String modelName) throws ScaffoldException {
			String marker = "/" + modelName + "/";
			int at = nsUri.lastIndexOf(marker);
			if (at < 0) {
				throw new ScaffoldException("living nsURI '" + nsUri + "' does not match the expected "
						+ "'<base>/" + modelName + "/<version>' shape");
			}
			String base = nsUri.substring(0, at);
			String version = nsUri.substring(at + marker.length());
			if (version.contains("/") || version.isEmpty()) {
				throw new ScaffoldException("could not extract a version from living nsURI '" + nsUri + "'");
			}
			// host = the authority of the base URI (scheme and any path stripped).
			String host = base.replaceFirst("^[a-zA-Z][a-zA-Z0-9+.-]*://", "");
			int slash = host.indexOf('/');
			if (slash >= 0) {
				host = host.substring(0, slash);
			}
			return new NsUri(base, host, version);
		}
	}

	// --- XML helpers (JDK DOM) ---

	private static Document parse(String xml) throws ScaffoldException {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(true);
			DocumentBuilder builder = factory.newDocumentBuilder();
			return builder.parse(new java.io.ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
		} catch (Exception e) {
			throw new ScaffoldException("could not parse Ecore XML: " + e.getMessage());
		}
	}

	private static List<Path> writeXml(Path dir, String fileName, Document doc, boolean overwrite)
			throws ScaffoldException, IOException {
		Path file = dir.resolve(fileName);
		List<Path> written = new ArrayList<Path>();
		if (Files.exists(file) && !overwrite) {
			return written;
		}
		Files.createDirectories(dir);
		try {
			Transformer transformer = TransformerFactory.newInstance().newTransformer();
			transformer.setOutputProperty(OutputKeys.INDENT, "yes");
			transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
			transformer.transform(new DOMSource(doc), new StreamResult(file.toFile()));
		} catch (Exception e) {
			throw new ScaffoldException("could not write Ecore " + file + ": " + e.getMessage());
		}
		written.add(file.toAbsolutePath());
		return written;
	}

	private static List<Path> writeBytes(Path dir, String fileName, byte[] content, boolean overwrite)
			throws IOException {
		Path file = dir.resolve(fileName);
		List<Path> written = new ArrayList<Path>();
		if (Files.exists(file) && !overwrite) {
			return written;
		}
		Files.createDirectories(dir);
		Files.write(file, content);
		written.add(file.toAbsolutePath());
		return written;
	}

	private static String fileName(Path path) {
		return path.getFileName().toString();
	}

	private static void requireIdentifierish(String field, String value) throws ScaffoldException {
		if (value == null || value.trim().isEmpty()) {
			throw new ScaffoldException(field + " is required");
		}
		if (!value.matches("[A-Za-z_][A-Za-z0-9_]*")) {
			throw new ScaffoldException(field + " '" + value + "' is not a valid identifier");
		}
	}

	private static void requirePackage(String field, String value) throws ScaffoldException {
		if (value == null || value.trim().isEmpty()) {
			throw new ScaffoldException(field + " is required");
		}
		if (!value.matches("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*")) {
			throw new ScaffoldException(field + " '" + value + "' is not a valid Java package name");
		}
	}
}
