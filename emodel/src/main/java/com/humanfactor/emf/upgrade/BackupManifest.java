package com.humanfactor.emf.upgrade;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The record that makes a backup <b>verifiable</b> and <b>restorable</b>: a file (default
 * {@code backup-manifest.tsv} in the backup directory) mapping each backed-up file name to the SHA-256 of its
 * original bytes. On backup the copy is verified to match that hash; on {@link RestoreCli restore} the
 * restored bytes are verified against it, so a restore provably reproduces the exact pre-upgrade content.
 */
public final class BackupManifest {

	/** The manifest file name inside a backup directory. */
	public static final String FILE_NAME = "backup-manifest.tsv";

	private BackupManifest() {
	}

	/** The lowercase-hex SHA-256 of a file's bytes. */
	public static String sha256(Path file) throws IOException {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			try (InputStream in = Files.newInputStream(file);
					DigestInputStream din = new DigestInputStream(in, digest)) {
				byte[] buffer = new byte[8192];
				while (din.read(buffer) >= 0) {
					// digesting
				}
			}
			return toHex(digest.digest());
		} catch (NoSuchAlgorithmException e) {
			throw new IOException("SHA-256 unavailable", e);
		}
	}

	/** Writes {@code name -> sha256} entries as a TSV manifest in {@code backupDir}. */
	public static void write(Path backupDir, Map<String, String> hashes) throws IOException {
		StringBuilder sb = new StringBuilder("# file\tsha256\n");
		for (Map.Entry<String, String> entry : hashes.entrySet()) {
			sb.append(entry.getKey()).append('\t').append(entry.getValue()).append('\n');
		}
		Files.write(backupDir.resolve(FILE_NAME), sb.toString().getBytes(StandardCharsets.UTF_8));
	}

	/** Reads the {@code name -> sha256} entries from a backup directory's manifest. */
	public static Map<String, String> read(Path backupDir) throws IOException {
		Map<String, String> hashes = new LinkedHashMap<String, String>();
		for (String line : Files.readAllLines(backupDir.resolve(FILE_NAME), StandardCharsets.UTF_8)) {
			if (line.isEmpty() || line.charAt(0) == '#') {
				continue;
			}
			int tab = line.indexOf('\t');
			if (tab > 0) {
				hashes.put(line.substring(0, tab), line.substring(tab + 1).trim());
			}
		}
		return hashes;
	}

	private static String toHex(byte[] bytes) {
		StringBuilder sb = new StringBuilder(bytes.length * 2);
		for (byte b : bytes) {
			sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
		}
		return sb.toString();
	}
}
