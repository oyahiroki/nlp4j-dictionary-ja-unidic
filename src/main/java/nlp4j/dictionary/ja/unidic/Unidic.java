// SPDX-License-Identifier: Apache-2.0
package nlp4j.dictionary.ja.unidic;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * Offline access to a versioned UniDic CWJ installation. Only install() can
 * download.
 */
public final class Unidic {
	private Unidic() {
	}

	public static String version() {
		return "3.1.1";
	}

	/** Root priority: JVM property, environment variable, then the user's home. */
	public static Path directory() {
		String home = System.getProperty("nlp4j.home");
		if (home == null || home.isBlank())
			home = System.getenv("NLP4J_HOME");
		Path root = home == null || home.isBlank() ? Path.of(System.getProperty("user.home"), ".nlp4j") : Path.of(home);
		return root.toAbsolutePath().normalize().resolve("dictionary/ja/unidic").resolve(version());
	}

	public static List<String> csvFiles() {
		return List.of("lex_3_1.csv");
	}

	public static List<String> dictionaryFiles() {
		return UnidicResources.FILES;
	}

	/** Fast path: check marker, metadata and lengths without hashing gigabytes. */
	public static boolean isAvailable() {
		return UnidicResources.available(directory());
	}

	public static List<String> missingFiles() {
		return dictionaryFiles().stream() //
				.filter(n -> !Files.isRegularFile(directory().resolve(n))).toList();
	}

	/** Downloads the pinned archive only when no installation exists. */
	public static Path install() throws IOException {
		return UnidicResources.install(directory(), null);
	}

	/** Uses a local standard ZIP. Never downloads or deletes the input. */
	public static Path install(Path zip) throws IOException {
		return UnidicResources.install(directory(), java.util.Objects.requireNonNull(zip));
	}

	/** Recompute all cached file digests. No network access. */
	public static boolean verify() throws IOException {
		return UnidicResources.verify(directory());
	}

	private static Path requireInstalled() throws IOException {
		Path dir = directory();
		if (!UnidicResources.available(dir)) {
			throw new IOException("UniDic CWJ " + version() + " missing or incomplete at " + dir
					+ ". Use Unidic.install() (526 MiB) or Unidic.install(pathToZip)."
					+ " Move an invalid cache aside first.");
		}
		return dir;
	}

	public static BufferedReader openReader(String name) throws IOException {
		if (!dictionaryFiles().contains(name))
			throw new IllegalArgumentException("Unknown file: " + name);
		return Files.newBufferedReader(requireInstalled().resolve(name), StandardCharsets.UTF_8);
	}

	/**
	 * Iterate over the usable entries, excluding the blank placeholder at line 484.
	 */
	public static void forEachCsvLine(Consumer<? super String> consumer) throws IOException {
		try (var reader = openReader("lex_3_1.csv")) {
			String line;
			while ((line = reader.readLine()) != null)
				if (!line.isEmpty())
					consumer.accept(line);
		}
	}

	/** Export prepared files. Existing files are never overwritten. */
	public static void extractTo(Path destination) throws IOException {
		Path source = requireInstalled();
		Files.createDirectories(destination);
		for (String name : dictionaryFiles()) {
			if (Files.exists(destination.resolve(name), LinkOption.NOFOLLOW_LINKS))
				throw new FileAlreadyExistsException(destination.resolve(name).toString());
		}
		for (String name : dictionaryFiles())
			Files.copy(source.resolve(name), destination.resolve(name));
	}

	@FunctionalInterface
	public interface DictionaryLoader<T> {
		T load(Path directory, Charset charset) throws IOException;
	}

	/** Reads from the prepared directory. The loader must treat it as read-only. */
	public static <T> T load(DictionaryLoader<T> loader) throws IOException {
		return loader.load(requireInstalled(), StandardCharsets.UTF_8);
	}
}
