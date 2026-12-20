// SPDX-License-Identifier: Apache-2.0
package nlp4j.dictionary.ja.unidic;

import java.io.IOException;
import opennlp.tools.tokenize.lattice.LatticeTokenizer;
import opennlp.tools.tokenize.lattice.MecabDictionary;
import opennlp.tools.tokenize.lattice.Morpheme;
import opennlp.tools.util.ResourceLimits;

/** Analyze a Japanese sentence with UniDic CWJ and OpenNLP. */
public final class OpenNlpUniDicExample {
	private static String feature(Morpheme m, int index) {
		return index < m.features().size() ? m.features().get(index) : "*";
	}

	public static void main(String[] args) throws IOException {
		if (ResourceLimits.MAX_MATRIX_CELLS < 240452888) {
			throw new IllegalStateException("Start Java with -Dopennlp.max.matrix.cells=240452888");
		}
		// Explicitly opt into the download for this example only.
		if (!Boolean.getBoolean("unidic.offline")) Unidic.install();
		System.err.println("Loading the lattice from " + Unidic.directory());
		long time1 = System.currentTimeMillis();
		MecabDictionary dictionary = Unidic.load(MecabDictionary::load);
		long time2 = System.currentTimeMillis();
		System.err.println("UniDic load time (ms): " + (time2 - time1));
		LatticeTokenizer tokenizer = new LatticeTokenizer(dictionary);
		String[] texts = args.length == 0 ? new String[] { "私は本を読みます。" } : args;
		for (String text : texts)
			print(tokenizer, text);
	}

	static void print(LatticeTokenizer tokenizer, String text) {
		System.out.println("Surface\tStart\tEnd\tPOS1\tPOS2\tLemma\tOrthBase\tKana\tPron\tUnknown");
		for (Morpheme m : tokenizer.analyze(text)) {
			System.out.printf("%s\t%d\t%d\t%s\t%s\t%s\t%s\t%s\t%s\t%b%n" //
					, m.surface(), m.span().getStart(), m.span().getEnd() //
					, feature(m, 0), feature(m, 1), feature(m, 7), //
					feature(m, 10), feature(m, 20), feature(m, 9), m.unknown());
		}
	}
}
// Example output (load time varies)
//Surface	Start	End	POS1	POS2	Lemma	OrthBase	Kana	Pron	Unknown
//私	0	1	代名詞	*	私-代名詞	私	ワタクシ	ワタクシ	false
//は	1	2	助詞	係助詞	は	は	ハ	ワ	false
//本	2	3	名詞	普通名詞	本	本	ホン	ホン	false
//を	3	4	助詞	格助詞	を	を	ヲ	オ	false
//読み	4	6	動詞	一般	読む	読む	ヨミ	ヨミ	false
//ます	6	8	助動詞	*	ます	ます	マス	マス	false
//。	8	9	補助記号	句点	。	。	*	*	false
