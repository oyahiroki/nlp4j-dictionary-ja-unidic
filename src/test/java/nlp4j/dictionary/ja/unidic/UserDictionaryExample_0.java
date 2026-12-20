// SPDX-License-Identifier: Apache-2.0
package nlp4j.dictionary.ja.unidic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import nlp4j.dictionary.Dictionary;
import nlp4j.dictionary.DictionaryEntry;
import opennlp.tools.tokenize.lattice.LatticeTokenizer;
import opennlp.tools.tokenize.lattice.MecabDictionary;
import opennlp.tools.util.ResourceLimits;

/**
 * Run from the project root with builder, csv, jsonl, dictionary, streams, all
 * or export.
 */
public final class UserDictionaryExample_0 {

	private static final Path CSV = Path.of("examples/user.csv");
	private static final Path JSONL = Path.of("examples/user.jsonl");

	static UnidicUserDictionary fromBuilder() {
		return UnidicUserDictionary.builder().add("米騒動", "コメソウドウ").add("形態素解析").build();
	}

	static UnidicUserDictionary fromCsv() throws IOException {
		return UnidicUserDictionary.builder().addCsv(CSV).build();
	}

	static UnidicUserDictionary fromJsonl() throws IOException {
		return UnidicUserDictionary.builder().addJsonl(JSONL).expandAliases(true).build();
	}

	static Dictionary existingDictionary() {
		Dictionary dictionary = new Dictionary();
		dictionary.add(DictionaryEntry.builder() //
				.surface("NLP4J") //
				.reading("エヌエルピーフォージェイ") //
				.upos("PROPN").build());
		return dictionary;
	}

	static UnidicUserDictionary fromStreams() throws IOException {
		try (var csv = Files.newInputStream(CSV); var jsonl = Files.newInputStream(JSONL)) {
			return UnidicUserDictionary.builder().addCsv(csv).addJsonl(jsonl).build();
		}
	}

	static UnidicUserDictionary combined() throws IOException {
		return UnidicUserDictionary.builder() //
				.add("米騒動", "コメソウドウ") //
				.addCsv(CSV) //
				.addJsonl(JSONL) //
				.addAll(existingDictionary()) //
				.expandAliases(true) //
				.build();
	}

	public static void main(String[] args) throws IOException {
		String mode = args.length == 0 ? "all" : args[0];
		if (mode.equals("export")) {
			Path file = Files.createDirectories(Path.of("target")).resolve("user.csv");
			combined().writeCsv(file);
			System.out.println(file.toAbsolutePath());
			return;
		}
		var users = switch (mode) {
		case "builder" -> fromBuilder();
		case "csv" -> fromCsv();
		case "jsonl" -> fromJsonl();
		case "dictionary" -> UnidicUserDictionary.builder().addAll(existingDictionary()).build();
		case "streams" -> fromStreams();
		case "all" -> combined();
		default -> throw new IllegalArgumentException("Unknown mode: " + mode);
		};
		if (ResourceLimits.MAX_MATRIX_CELLS < 240452888)
			throw new IllegalStateException("Start Java with -Dopennlp.max.matrix.cells=240452888");
		if (!Boolean.getBoolean("unidic.offline"))
			Unidic.install();
		System.out.println("User rows: " + users.size());
		var tokenizer = new LatticeTokenizer(Unidic.load(MecabDictionary::load, users));
		var mapper = UnidicUposMapper.builder().build();
		var sentences = args.length > 1 ? List.of(args).subList(1, args.length)
				: List.of("米騒動を調べる。", "自然言語処理を学ぶ。", "生成AIを使う。", "NLP4Jを使う。");
		for (String text : sentences)
			OpenNlpUniDicExample.print(tokenizer, text, mapper);
	}
}
