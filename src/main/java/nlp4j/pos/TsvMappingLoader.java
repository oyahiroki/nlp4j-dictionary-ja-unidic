// SPDX-License-Identifier: Apache-2.0
package nlp4j.pos;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Strict UTF-8 TSV with an optional BOM and a mandatory header. */
public final class TsvMappingLoader implements PosMappingLoader {
    @Override
    public List<PosMappingRule> load(InputStream input) throws IOException {
        var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8.newDecoder()));
        var rules = new ArrayList<PosMappingRule>();
        var columns = new HashMap<String,Integer>();
        int number = 0;
        for (String line; (line = reader.readLine()) != null;) {
            if (++number == 1 && line.startsWith("\uFEFF")) line = line.substring(1);
            if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
            String[] fields = line.split("\t", -1);
            try {
                if (columns.isEmpty()) {
                    for (int i = 0; i < fields.length; i++) {
                        String name = fields[i].strip();
                        if (name.isEmpty() || columns.put(name, i) != null)
                            throw new IllegalArgumentException("Invalid or duplicate column " + name);
                    }
                    for (String key : List.of("type", "source", "target"))
                        if (!columns.containsKey(key)) throw new IllegalArgumentException("Missing column " + key);
                    continue;
                }
                if (fields.length != columns.size()) throw new IllegalArgumentException("Wrong field count");
                String p = columns.containsKey("priority") ? fields[columns.get("priority")].strip() : "";
                rules.add(new PosMappingRule(MatchType.valueOf(fields[columns.get("type")].strip()),
                        fields[columns.get("source")], fields[columns.get("target")],
                        p.isEmpty() ? 0 : Integer.parseInt(p)));
            } catch (IllegalArgumentException e) {
                throw new IOException("TSV line " + number + ": " + e.getMessage(), e);
            }
        }
        if (columns.isEmpty()) throw new IOException("Missing TSV header");
        return List.copyOf(rules);
    }
}
