// SPDX-License-Identifier: Apache-2.0
package nlp4j.dictionary.ja.unidic;

import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.CREATE_NEW;
import static java.nio.file.StandardOpenOption.WRITE;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Properties;
import java.util.zip.ZipFile;

/**
 * Package-private installer. Only the network install path creates an HTTP
 * client.
 */
final class UnidicResources {
	static final String PREFIX = "unidic-cwj-3.1.1/";
	static final URI URL = URI.create("https://data.nlp4j.org/dictionary/ja/unidic/unidic-cwj-3.1.1.zip");
	static final long LENGTH = 551323689L;
	static final String SHA = "6f547a3e715639a3e0178a22df94223a147d95aceb112a590f2d684c644ad310";
	static final List<String> FILES = List.of("lex_3_1.csv", "char.def", "unk.def", "dicrc", "README", "AUTHORS",
			"COPYING", "BSD", "matrix.def");
	private static final String MARKER = ".installed";

	private UnidicResources() {
	}

	static String digest(Path path) throws IOException {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			try (var in = Files.newInputStream(path)) {
				byte[] buf = new byte[262144];
				int n;
				while ((n = in.read(buf)) >= 0)
					md.update(buf, 0, n);
			}
			return HexFormat.of().formatHex(md.digest());
		} catch (NoSuchAlgorithmException impossible) {
			throw new AssertionError(impossible);
		}
	}

	private static Properties manifest(Path dir) throws IOException {
		Properties p = new Properties();
		try (var in = Files.newInputStream(dir.resolve(MARKER))) {
			p.load(in);
		}
		return p;
	}

	static boolean available(Path dir) {
		if (!Files.isRegularFile(dir.resolve(MARKER)))
			return false;
		try {
			Properties p = manifest(dir);
			if (!SHA.equals(p.getProperty("zip.sha256")) || !"1".equals(p.getProperty("format")))
				return false;
			for (String name : FILES) {
				Path file = dir.resolve(name);
				if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
						|| !Long.toString(Files.size(file)).equals(p.getProperty(name + ".size"))
						|| p.getProperty(name + ".sha256", "").length() != 64)
					return false;
			}
			return true;
		} catch (IOException | IllegalArgumentException e) {
			return false;
		}
	}

	static boolean verify(Path dir) throws IOException {
		if (!available(dir))
			return false;
		Properties p = manifest(dir);
		for (String name : FILES) {
			if (!digest(dir.resolve(name)).equals(p.getProperty(name + ".sha256")))
				return false;
		}
		return true;
	}

	static void mark(Path stage) throws IOException {
		Properties p = new Properties();
		p.setProperty("zip.sha256", SHA);
		p.setProperty("format", "1");
		p.setProperty("version", Unidic.version());
		for (String name : FILES) {
			Path file = stage.resolve(name);
			p.setProperty(name + ".size", Long.toString(Files.size(file)));
			p.setProperty(name + ".sha256", digest(file));
		}
		try (var out = Files.newOutputStream(stage.resolve(MARKER), CREATE_NEW)) {
			p.store(out, "NLP4J UniDic CWJ local cache");
		}
	}

	static void download(URI url, Path dest, long expected) throws IOException {
		System.err.println("Downloading " + url + " (" + expected + " bytes)");
		var request = HttpRequest.newBuilder(url).timeout(Duration.ofMinutes(60)).GET().build();
		try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build()) {
			var response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
			try (var in = response.body()) {
				if (response.statusCode() != 200)
					throw new IOException("HTTP " + response.statusCode() + " from " + url);
				try (var out = Files.newOutputStream(dest, CREATE_NEW)) {
					byte[] buf = new byte[131072];
					long total = 0, next = 10;
					int n;
					while ((n = in.read(buf)) >= 0) {
						total += n;
						if (total > expected)
							throw new IOException("Unexpected ZIP size");
						out.write(buf, 0, n);
						if (total * 100 >= expected * next) {
							System.err.println("Received " + total * 100 / expected + "%");
							next += 10;
						}
					}
					if (total != expected)
						throw new EOFException("Incomplete ZIP: " + total);
				}
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("Interrupted during dictionary download", e);
		}
	}

	static void writeLexicon(InputStream in, Path dest) throws IOException {
		try (var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8.newDecoder()));
				var out = Files.newBufferedWriter(dest, StandardCharsets.UTF_8, CREATE_NEW)) {
			String line;
			while ((line = reader.readLine()) != null) {
				// CWJ 3.1.1 line 484 lacks a surface. Preserve its line number.
				if (!line.startsWith(",10643,4176,-1092,") || !line.endsWith(",23697232981271040,86210"))
					out.write(line);
				out.write('\n');
			}
		}
	}

	static void expand(Path archive, Path stage) throws IOException {
		try (ZipFile zip = new ZipFile(archive.toFile())) {
			for (String name : FILES) {
				String entry = switch (name) {
				case "AUTHORS", "COPYING", "BSD" -> "liceses/" + name;
				case "matrix.def" -> "matrix.bin";
				default -> name;
				};
				var item = zip.getEntry(PREFIX + entry);
				if (item == null)
					throw new IOException("Missing ZIP entry: " + entry);
				Path dest = stage.resolve(name);
				try (InputStream in = zip.getInputStream(item)) {
					switch (name) {
					case "lex_3_1.csv" -> writeLexicon(in, dest);
					case "matrix.def" -> {
						System.err.println("Converting matrix.bin to matrix.def ...");
						MatrixConverter.write(in, dest);
					}
					default -> Files.copy(in, dest);
					}
				}
			}
		}
	}

	static synchronized Path install(Path dir, Path local) throws IOException {
		if (available(dir))
			return dir;
		Path parent = Files.createDirectories(dir.getParent());
		try (var channel = FileChannel.open(parent.resolve(".install-3.1.1.lock"), CREATE, WRITE);
				var lock = channel.lock()) {
			if (available(dir))
				return dir;
			if (Files.exists(dir, LinkOption.NOFOLLOW_LINKS))
				throw new IOException("Incomplete cache. Move it aside before installing: " + dir);
			Path stage = Files.createTempDirectory(parent, ".install-");
			try {
				Path zip = local == null ? stage.resolve("download.part") : local;
				if (local == null)
					download(URL, zip, LENGTH);
				if (Files.size(zip) != LENGTH || !SHA.equals(digest(zip)))
					throw new IOException("Wrong size or SHA-256. Expected the original " + URL);
				expand(zip, stage);
				if (local == null)
					Files.delete(zip);
				System.err.println("Recording SHA-256 checksums ...");
				mark(stage);
				try {
					Files.move(stage, dir, StandardCopyOption.ATOMIC_MOVE);
				} catch (AtomicMoveNotSupportedException e) {
					Files.move(stage, dir);
				}
				return dir;
			} finally {
				if (Files.isDirectory(stage)) {
					try (var paths = Files.list(stage)) {
						for (Path path : paths.toList())
							Files.deleteIfExists(path);
					}
					Files.deleteIfExists(stage);
				}
			}
		}
	}
}
