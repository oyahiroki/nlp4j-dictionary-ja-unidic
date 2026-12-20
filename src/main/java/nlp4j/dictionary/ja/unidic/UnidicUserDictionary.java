// SPDX-License-Identifier: Apache-2.0
package nlp4j.dictionary.ja.unidic;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import nlp4j.dictionary.Dictionary;
import nlp4j.dictionary.DictionaryEntry;

/** Immutable, validated additional lexicon. No file is created until export or load. */
public final class UnidicUserDictionary {
    private final List<String> rows;

    private UnidicUserDictionary(Collection<String> rows) {
        this.rows = List.copyOf(rows);
    }

    public static Builder builder() { return new Builder(); }
    public int size() { return rows.size(); }

    /** Flushes but does not close the caller's stream. */
    public void writeCsv(OutputStream out) throws IOException {
        var writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
        for (String row : rows) {
            writer.write(row);
            writer.write('\n');
        }
        writer.flush();
    }

    /** Replace the destination only after successful serialization. */
    public void writeCsv(Path file) throws IOException {
        var temp = Files.createTempFile(file.toAbsolutePath().getParent(), "user-", ".tmp");
        try {
            try (var out = Files.newOutputStream(temp)) { writeCsv(out); }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /** Combines sources in insertion order. Input streams remain open. */
    public static final class Builder {
        private final List<DictionaryEntry> entries = new ArrayList<>();
        private int cost = -5000;
        private boolean aliases;

        private Builder() {}

        public Builder add(String surface) { return add(surface, null); }
        public Builder add(String surface, String reading) {
            return add(DictionaryEntry.builder().surface(surface).reading(reading).build());
        }

        public Builder add(DictionaryEntry entry) {
            entries.add(Objects.requireNonNull(entry));
            return this;
        }

        public Builder addAll(Dictionary dictionary) {
            entries.addAll(dictionary.entries());
            return this;
        }

        public Builder addJsonl(Path path) throws IOException { return addAll(Dictionary.load(path)); }
        public Builder addJsonl(InputStream in) throws IOException { return addAll(Dictionary.load(in)); }
        public Builder addCsv(Path path) throws IOException { return addAll(UnidicCsvReader.load(path)); }
        public Builder addCsv(InputStream in) throws IOException { return addAll(UnidicCsvReader.load(in)); }

        /** Applies to all generated rows without explicit costs. */
        public Builder defaultCost(int value) {
            if (value < Short.MIN_VALUE || value > Short.MAX_VALUE) throw new IllegalArgumentException("Invalid cost");
            cost = value;
            return this;
        }

        /** Also emit spelling variants with the canonical lemma. Disabled by default. */
        public Builder expandAliases(boolean value) { aliases = value; return this; }

        public UnidicUserDictionary build() {
            var rows = new LinkedHashSet<String>();
            for (var e : entries) {
                rows.add(UnidicCsvWriter.row(e, cost));
                if (aliases) for (String spelling : e.aliases()) {
                    var alias = new DictionaryEntry(spelling, e.id(), e.lang(), e.reading(),
                            Objects.requireNonNullElse(e.lemma(), e.surface()), e.upos(),
                            List.of(), e.tags(), e.description(), e.attributes(), e.additionalProperties());
                    rows.add(UnidicCsvWriter.row(alias, cost));
                }
            }
            return new UnidicUserDictionary(rows);
        }
    }
}
