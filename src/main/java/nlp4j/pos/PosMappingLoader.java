// SPDX-License-Identifier: Apache-2.0
package nlp4j.pos;

import java.io.*;
import java.util.List;

/** Loads rules in declaration order. The caller owns the stream. */
@FunctionalInterface
public interface PosMappingLoader {
    List<PosMappingRule> load(InputStream input) throws IOException;
}
