// SPDX-License-Identifier: Apache-2.0
package nlp4j.pos;

import java.util.Objects;
import java.util.regex.Pattern;

/** Immutable rule. Regexes are compiled once and match the entire tag. */
public final class PosMappingRule {
    private final MatchType type;
    private final String source, target;
    private final int priority;
    private final Pattern pattern;

    public PosMappingRule(MatchType type, String source, String target, int priority) {
        this.type = Objects.requireNonNull(type);
        if (source.isBlank() || target.isBlank()) throw new IllegalArgumentException("Blank source or target");
        this.source = source;
        this.target = target;
        this.priority = priority;
        pattern = type == MatchType.REGEX ? Pattern.compile(source) : null;
    }

    public MatchType type() { return type; }
    public String source() { return source; }
    public String target() { return target; }
    public int priority() { return priority; }

    public boolean matches(String tag) {
        return switch (type) {
            case EXACT -> source.equals(tag);
            case PREFIX -> tag.startsWith(source);
            case REGEX -> pattern.matcher(tag).matches();
        };
    }
}
