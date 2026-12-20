// SPDX-License-Identifier: Apache-2.0
package nlp4j.dictionary.ja.unidic;

import java.io.*;
import java.util.*;
import java.util.function.Function;
import nlp4j.pos.*;

/** Rule-based UniDic CWJ to UPOS conversion, with sentence-local sahen handling. */
public final class UnidicUposMapper {
    private final PosTagMapper base;
    private final SahenPolicy policy;

    private UnidicUposMapper(PosTagMapper base, SahenPolicy policy) {
        this.base = base;
        this.policy = policy;
    }

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private SahenPolicy policy = SahenPolicy.AUTO;
        private List<PosMappingRule> rules;

        public Builder sahenPolicy(SahenPolicy value) {
            policy = Objects.requireNonNull(value);
            return this;
        }

        /** Replace the bundled table. All targets must be UPOS names. */
        public Builder rules(List<PosMappingRule> value) {
            rules = List.copyOf(value);
            return this;
        }

        public UnidicUposMapper build() {
            var builder = PosTagMapper.builder().cacheSize(512);
            for (var rule : rules == null ? defaults() : rules) {
                UPOS.valueOf(rule.target());
                builder.rule(rule);
            }
            return new UnidicUposMapper(builder.build(), policy);
        }

        private static List<PosMappingRule> defaults() {
            try (var in = UnidicUposMapper.class.getResourceAsStream("unidic-upos.tsv")) {
                if (in == null) throw new IOException("Missing unidic-upos.tsv");
                return new TsvMappingLoader().load(in);
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }
    }

    private static String field(List<String> f, int i) {
        return i < f.size() ? Objects.toString(f.get(i), "") : "";
    }

    public static String posKey(List<String> features) {
        var key = new StringJoiner("-");
        for (int i = 0; i < 4; i++) {
            String part = field(features, i);
            if (!part.isBlank() && !part.equals("*")) key.add(part);
        }
        return key.toString();
    }

    private static boolean sahen(String key) {
        return "名詞-普通名詞-サ変可能".equals(key) || "名詞-普通名詞-サ変形状詞可能".equals(key);
    }

    private static boolean suru(List<String> f) {
        if (!field(f, 0).equals("動詞")) return false;
        String lemma = field(f, 7);
        return field(f, 10).equals("する") || lemma.equals("する") || lemma.equals("為る");
    }

    /** Convert an isolated POS key. AUTO assumes no following verb. */
    public String convert(String key) {
        if (sahen(key)) return policy == SahenPolicy.ALWAYS_VERB ? "VERB" : "NOUN";
        return base.convert(key);
    }

    /** Extract each feature list once. Pass one sentence per call. */
    public <T> String[] map(List<T> tokens, Function<? super T, ? extends List<String>> features) {
        return map(tokens.stream().map(features).toList());
    }

    /** One UPOS per input token, in original order. */
    public String[] map(List<? extends List<String>> sentence) {
        String[] tags = new String[sentence.size()];
        boolean previousSahen = false;
        int i = 0;
        for (var features : sentence) {
            String key = posKey(features);
            if (previousSahen && policy != SahenPolicy.ALWAYS_NOUN && suru(features)) {
                tags[i - 1] = "VERB";
                tags[i] = "AUX";
            } else {
                tags[i] = convert(key);
            }
            previousSahen = sahen(key);
            i++;
        }
        return tags;
    }
}
