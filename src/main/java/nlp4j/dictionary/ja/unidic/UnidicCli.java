// SPDX-License-Identifier: Apache-2.0
package nlp4j.dictionary.ja.unidic;

import java.io.IOException;
import java.nio.file.Path;

/** Standalone installation and verification tools. */
public final class UnidicCli {
	private UnidicCli() {
	}

	public static void main(String[] args) throws IOException {
		if (args.length == 1 && args[0].equals("install")) {
			System.out.println(Unidic.install());
		} else if (args.length == 2 && args[0].equals("install")) {
			System.out.println(Unidic.install(Path.of(args[1])));
		} else if (args.length == 1 && args[0].equals("status")) {
			System.out.println(Unidic.directory() + " available=" + Unidic.isAvailable());
		} else if (args.length == 1 && args[0].equals("verify")) {
			if (!Unidic.verify())
				throw new IOException("Missing or invalid cache: " + Unidic.directory());
			System.out.println("Verified " + Unidic.directory());
		} else {
			throw new IllegalArgumentException("Usage: java -jar JAR install [ZIP] | status | verify");
		}
	}
}
