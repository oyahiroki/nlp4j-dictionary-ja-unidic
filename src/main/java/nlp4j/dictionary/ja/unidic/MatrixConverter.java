// SPDX-License-Identifier: Apache-2.0
package nlp4j.dictionary.ja.unidic;

import java.io.BufferedInputStream;
import java.io.BufferedWriter;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Converts MeCab's little-endian signed connection costs in one pass. */
final class MatrixConverter {
	private MatrixConverter() {
	}

	static void write(InputStream source, Path target) throws IOException {
		var input = new DataInputStream(new BufferedInputStream(source, 65536));
		int rights = Short.toUnsignedInt(Short.reverseBytes(input.readShort()));
		int lefts = Short.toUnsignedInt(Short.reverseBytes(input.readShort()));
		if (rights == 0 || lefts == 0 || (long) rights * lefts > 240452888L) {
			throw new IOException("Invalid matrix dimensions: " + rights + " x " + lefts);
		}
		try (var out = new BufferedWriter(new OutputStreamWriter(
				Files.newOutputStream(target, StandardOpenOption.CREATE_NEW), StandardCharsets.US_ASCII), 65536)) {
			out.write(rights + " " + lefts + "\n");
			// MeCab stores cost[right + left * rights]. OpenNLP reads explicit IDs.
			String[] ids = new String[rights];
			for (int r = 0; r < rights; r++)
				ids[r] = r + " ";
			for (int l = 0; l < lefts; l++) {
				String left = l + " ";
				for (int r = 0; r < rights; r++) {
					short cost = Short.reverseBytes(input.readShort());
					out.write(ids[r]);
					out.write(left);
					out.write(Integer.toString(cost));
					out.write('\n');
				}
			}
			if (input.read() != -1)
				throw new IOException("Trailing bytes in matrix.bin");
		}
	}
}
