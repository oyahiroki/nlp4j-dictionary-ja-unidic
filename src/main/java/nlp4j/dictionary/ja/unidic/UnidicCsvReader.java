// SPDX-License-Identifier: Apache-2.0
package nlp4j.dictionary.ja.unidic;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import nlp4j.dictionary.Dictionary;
import nlp4j.dictionary.DictionaryEntry;

/** Reads headerless MeCab user rows, retaining all original feature columns. */
public final class UnidicCsvReader {
    private UnidicCsvReader() {}

    public static Dictionary load(Path file) throws IOException {
        try (var in = Files.newInputStream(file)) {
            return load(in);
        } catch (IOException e) {
            throw new IOException(file + ": " + e.getMessage(), e);
        }
    }

    /** The caller owns the stream. A row must fit on one physical line. */
    public static Dictionary load(InputStream in) throws IOException {
        var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8.newDecoder()));
        Dictionary result = new Dictionary();
        int number = 0;
        for (String line; (line = reader.readLine()) != null;) {
            if (++number == 1 && line.startsWith("\uFEFF")) line = line.substring(1);
            if (line.isBlank()) continue;
            try {
                var row = split(line);
                if (row.size() < 4) throw new IllegalArgumentException("Expected surface,leftId,rightId,cost");
                var features = row.subList(4, row.size());
                var entry = DictionaryEntry.builder().surface(row.getFirst()).lang("ja")
                        .additionalProperty("unidic", Map.of("leftId", Integer.parseInt(row.get(1).strip()),
                                "rightId", Integer.parseInt(row.get(2).strip()),
                                "cost", Short.parseShort(row.get(3).strip()), "features", features))
                        .lemma(feature(features, 7)).reading(feature(features, 20)).build();
                UnidicCsvWriter.row(entry, -5000);
                result.add(entry);
            } catch (IllegalArgumentException e) {
                throw new IOException("CSV line " + number + ": " + e.getMessage(), e);
            }
        }
        return result;
    }

    private static String feature(List<String> f, int index) {
        return index < f.size() && !f.get(index).equals("*") ? f.get(index) : null;
    }

    private static List<String> split(String line) {
        var fields = new ArrayList<String>();
        var value = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    value.append('"');
                    i++;
                } else quoted = !quoted;
            } else if (!quoted && c == ',') {
                fields.add(value.toString());
                value.setLength(0);
            } else value.append(c);
        }
        if (quoted) throw new IllegalArgumentException("Unclosed quote");
        fields.add(value.toString());
        return fields;
    }
}
