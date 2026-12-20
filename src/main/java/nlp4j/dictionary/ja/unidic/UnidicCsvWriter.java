// SPDX-License-Identifier: Apache-2.0
package nlp4j.dictionary.ja.unidic;

import java.io.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.*;
import nlp4j.dictionary.Dictionary;
import nlp4j.dictionary.DictionaryEntry;

/** Converts dictionary entries to UTF-8 UniDic CWJ 3.1.1 lexicon rows. */
public final class UnidicCsvWriter {
    private UnidicCsvWriter() {}

    public static void write(Dictionary dictionary, Path path) throws IOException {
        UnidicUserDictionary.builder().addAll(dictionary).build().writeCsv(path);
    }

    public static void write(Dictionary dictionary, OutputStream out) throws IOException {
        UnidicUserDictionary.builder().addAll(dictionary).build().writeCsv(out);
    }

    private static int number(Map<?,?> m, String key, int fallback, int min, int max) {
        if (!m.containsKey(key)) return fallback;
        if (m.get(key) instanceof Number n) {
            try {
                int value = new BigDecimal(n.toString()).intValueExact();
                if (value >= min && value <= max) return value;
            } catch (ArithmeticException ignored) { /* fall through to diagnostic */ }
        }
        throw new IllegalArgumentException(key + " must be an integer in [" + min + ", " + max + "]");
    }

    static String row(DictionaryEntry e, int cost) {
        if (e.lang() != null && !Set.of("ja", "jpn").contains(e.lang()))
            throw new IllegalArgumentException("Expected Japanese entry: " + e.surface());
        Object options = e.additionalProperties().getOrDefault("unidic", Map.of());
        if (!(options instanceof Map<?,?> m)) throw new IllegalArgumentException("Expected unidic object");
        boolean proper = "PROPN".equals(e.upos());
        var columns = new ArrayList<String>();
        columns.add(e.surface());
        // OpenNLP checks leftId against the second matrix dimension and rightId against the first.
        columns.add(Integer.toString(number(m, "leftId", proper ? 475 : 5342, 0, 15387)));
        columns.add(Integer.toString(number(m, "rightId", proper ? 9601 : 8584, 0, 15625)));
        columns.add(Integer.toString(number(m, "cost", cost, Short.MIN_VALUE, Short.MAX_VALUE)));
        if (m.containsKey("features")) {
            if (!(m.get("features") instanceof List<?> list)) throw new IllegalArgumentException("Expected features array");
            for (Object f : list) {
                if (!(f instanceof String s)) throw new IllegalArgumentException("Expected string feature");
                columns.add(s);
            }
        } else {
            if (e.upos() != null && !proper && !"NOUN".equals(e.upos()))
                throw new IllegalArgumentException("Use explicit CSV features for " + e.upos());
            String reading = Objects.requireNonNullElse(e.reading(), "*");
            String lemma = Objects.requireNonNullElse(e.lemma(), e.surface());
            String[] features = {"名詞", proper ? "固有名詞" : "普通名詞", "一般", "*", "*", "*",
                    reading, lemma, e.surface(), reading, e.surface(), reading, "*", "*", "*", "*", "*",
                    "*", "*", proper ? "固有名" : "体", reading, reading, reading, reading, "*", "*", "*", "*", "*"};
            for (int i = 0; i < 4; i++) {
                String key = "pos" + (i + 1);
                if (m.containsKey(key)) {
                    if (!(m.get(key) instanceof String s) || s.isBlank()) throw new IllegalArgumentException(key);
                    features[i] = s;
                }
            }
            Collections.addAll(columns, features);
        }
        columns.replaceAll(UnidicCsvWriter::quote);
        return String.join(",", columns);
    }

    private static String quote(String s) {
        if (s.contains("\n") || s.contains("\r") || s.indexOf(0) >= 0)
            throw new IllegalArgumentException("Newline or NUL in CSV field");
        return s.contains(",") || s.contains("\"") ? "\"" + s.replace("\"", "\"\"") + "\"" : s;
    }
}
