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
		if (!Boolean.getBoolean("unidic.offline"))
			Unidic.install();
		System.err.println("Loading the lattice from " + Unidic.directory());
		long time1 = System.currentTimeMillis();
		MecabDictionary dictionary = Unidic.load(MecabDictionary::load);
		long time2 = System.currentTimeMillis();
		System.err.println("UniDic load time (ms): " + (time2 - time1));
		LatticeTokenizer tokenizer = new LatticeTokenizer(dictionary);
		String[] texts = args.length == 0 ? new String[] { "私は本を読みます。", "自然言語処理で米騒動を調べる。", "今年は令和八年です。" } : args;
		var mapper = UnidicUposMapper.builder().build();
		for (String text : texts)
			print(tokenizer, text, mapper);
	}

	static void print(LatticeTokenizer tokenizer, String text, UnidicUposMapper mapper) {
		System.out.println("Surface\tStart\tEnd\tPOS1\tPOS2\tLemma\tOrthBase\tKana\tPron\tUnknown\tUPOS");
		var tokens = tokenizer.analyze(text);
		String[] tags = mapper.map(tokens, Morpheme::features);
		int index = 0;
		for (Morpheme m : tokens) {
			System.out.printf("%s\t%d\t%d\t%s\t%s\t%s\t%s\t%s\t%s\t%b\t%s%n" //
					, m.surface(), m.span().getStart(), m.span().getEnd() //
					, feature(m, 0), feature(m, 1), feature(m, 7), //
					feature(m, 10), feature(m, 20), feature(m, 9), m.unknown(), tags[index++]);
		}
	}
}
