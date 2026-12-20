// SPDX-License-Identifier: Apache-2.0
package nlp4j.dictionary.ja.unidic;

import java.io.IOException;
import java.nio.file.Path;

import opennlp.tools.tokenize.lattice.LatticeTokenizer;
import opennlp.tools.tokenize.lattice.MecabDictionary;
import opennlp.tools.tokenize.lattice.Morpheme;
import opennlp.tools.util.ResourceLimits;

/**
 * Run from the project root with JDK 21.
 * VM options: -Xmx8g -Dopennlp.max.matrix.cells=240452888
 */
public final class UserDictionaryExample_2_JSONL {

	public static void main(String[] args) throws IOException {

		// Step 1 (common) - Use the same sentence in all three examples.
		String text = "自然言語処理で米騒動を調べる。";

		// Step 2 (THIS PART DIFFERS) - Read one NLP4J dictionary entry per line from a UTF-8 JSONL file.
		var users = UnidicUserDictionary.builder()
				.addJsonl(Path.of("examples/user-terms.jsonl"))
				.build();

		// Step 3 (common) - Prepare UniDic and load the additional terms.
		if (ResourceLimits.MAX_MATRIX_CELLS < 240452888) {
			throw new IllegalStateException("Start Java with -Dopennlp.max.matrix.cells=240452888");
		}
		if (!Boolean.getBoolean("unidic.offline")) {
			Unidic.install(); // Downloads UniDic on first use.
		}
		MecabDictionary dictionary = Unidic.load(MecabDictionary::load, users);
		var tokenizer = new LatticeTokenizer(dictionary);

		// Step 4 (common) - Analyze the sentence and map the native tags to UPOS.
		var tokens = tokenizer.analyze(text);
		var mapper = UnidicUposMapper.builder().build();
		String[] tags = mapper.map(tokens, Morpheme::features);

		// Step 5 (common) - Each registered term should appear on a single line.
		System.out.println("Surface\tPOS\tUPOS");
		for (int i = 0; i < tokens.size(); i++) {
			Morpheme token = tokens.get(i);
			String pos = UnidicUposMapper.posKey(token.features());
			System.out.printf("%s\t%s\t%s%n", token.surface(), pos, tags[i]);
		}
	}
}
