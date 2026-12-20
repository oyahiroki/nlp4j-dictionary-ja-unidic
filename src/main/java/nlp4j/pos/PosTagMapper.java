// SPDX-License-Identifier: Apache-2.0
package nlp4j.pos;

import java.util.*;

/** Converts native tags to arbitrary target strings. */
@FunctionalInterface
public interface PosTagMapper {
    String convert(String tag);

    static Builder builder() { return new Builder(); }

    /** Higher priority first, then exact, prefix, regex, then declaration order. */
    final class Builder {
        private final List<PosMappingRule> rules = new ArrayList<>();
        private String fallback = "X";
        private int capacity;

        public Builder rule(PosMappingRule rule) {
            rules.add(Objects.requireNonNull(rule));
            return this;
        }

        public Builder map(String from, String to) { return rule(new PosMappingRule(MatchType.EXACT, from, to, 0)); }
        public Builder prefix(String from, String to) { return rule(new PosMappingRule(MatchType.PREFIX, from, to, 0)); }
        public Builder regex(String from, String to) { return rule(new PosMappingRule(MatchType.REGEX, from, to, 0)); }

        public Builder defaultTag(String value) {
            if (value.isBlank()) throw new IllegalArgumentException("Blank default tag");
            fallback = value;
            return this;
        }

        /** Zero disables caching. */
        public Builder cacheSize(int size) {
            if (size < 0) throw new IllegalArgumentException("Negative cache size");
            capacity = size;
            return this;
        }

        public PosTagMapper build() {
            var sorted = rules.stream().sorted(Comparator.comparingInt(PosMappingRule::priority)
                    .reversed().thenComparing(PosMappingRule::type)).toList();
            String unknown = fallback;
            PosTagMapper mapper = tag -> {
                if (tag != null) for (var r : sorted) if (r.matches(tag)) return r.target();
                return unknown;
            };
            int limit = capacity;
            if (limit == 0) return mapper;
            var cache = new LinkedHashMap<String,String>(16, .75f, true);
            return tag -> {
                synchronized (cache) {
                    String result = cache.computeIfAbsent(tag, mapper::convert);
                    if (cache.size() > limit) cache.pollFirstEntry();
                    return result;
                }
            };
        }
    }
}
