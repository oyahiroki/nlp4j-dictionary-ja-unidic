// SPDX-License-Identifier: Apache-2.0
package nlp4j.dictionary.ja.unidic;

import static org.junit.jupiter.api.Assertions.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import nlp4j.dictionary.Dictionary;
import nlp4j.dictionary.DictionaryEntry;
import opennlp.tools.tokenize.lattice.LatticeTokenizer;
import opennlp.tools.tokenize.lattice.MecabDictionary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UnidicUserDictionaryTest {
    @TempDir Path tmp;

    private static InputStream input(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String csv(UnidicUserDictionary users) throws IOException {
        var out = new ByteArrayOutputStream();
        users.writeCsv(out);
        return out.toString(StandardCharsets.UTF_8);
    }

    @Test void examplesRunWithoutFullInstallation() throws IOException {
        assertEquals(2, UserDictionaryExample_0.fromBuilder().size());
        assertEquals(1, UserDictionaryExample_0.fromCsv().size());
        assertEquals(2, UserDictionaryExample_0.fromJsonl().size());
        assertEquals(2, UserDictionaryExample_0.fromStreams().size());
        assertEquals(5, UserDictionaryExample_0.combined().size());
        assertTrue(csv(UserDictionaryExample_0.combined()).contains("NLP4J,475,9601,-5000,名詞,固有名詞"));
    }

    @Test void defaultCostAndImmutableSnapshot() throws IOException {
        var b = UnidicUserDictionary.builder().defaultCost(-20).add("東京").add("東京");
        var users = b.build();
        b.add("大阪");
        assertEquals(1, users.size());
        assertTrue(csv(users).startsWith("東京,5342,8584,-20,名詞,普通名詞"));
        assertEquals(2, b.build().size());
    }

    @Test void jsonlOverridesAndAliases() throws IOException {
        var json = """
                {"surface":"生成AI","aliases":["生成ＡＩ"],"unidic":{"leftId":10,"rightId":12,"cost":-30}}
                """;
        var b = UnidicUserDictionary.builder().addJsonl(input(json));
        assertEquals(1, b.build().size());
        var users = b.expandAliases(true).build();
        assertEquals(2, users.size());
        assertTrue(csv(users).contains("生成ＡＩ,10,12,-30"));
        assertEquals("生成AI", UnidicCsvReader.load(input(csv(users))).entries().getLast().lemma());
    }

    @Test void quotedCsvRoundTripAndExtraFeatures() throws IOException {
        String row = "\"X,\"\"Y\"\"\",0,0,-42,名詞,一般,\"a,b\",,";
        var dictionary = UnidicCsvReader.load(input("\uFEFF" + row + "\r\n"));
        var path = tmp.resolve("out.csv");
        UnidicCsvWriter.write(dictionary, path);
        assertEquals(row + "\n", Files.readString(path));
        var json = tmp.resolve("copy.jsonl");
        dictionary.save(json);
        var out = new ByteArrayOutputStream();
        UnidicCsvWriter.write(Dictionary.load(json), out);
        assertEquals(row + "\n", out.toString(StandardCharsets.UTF_8));
    }

    @Test void builderQuotedFields() throws IOException {
        String word = "テスト,\"値\"";
        var users = UnidicUserDictionary.builder().add(word, "テスト").build();
        var entry = UnidicCsvReader.load(input(csv(users))).entries().getFirst();
        assertEquals(word, entry.surface());
        assertEquals("テスト", entry.reading());
    }

    @ParameterizedTest
    @ValueSource(strings={"word",",0,0,0","a,15388,0,3","a,0,15626,4","a,0,0,32768","a,0,0,1,\"bad"})
    void badCsv(String row) {
        IOException e = assertThrows(IOException.class, () -> UnidicCsvReader.load(input("\n" + row)));
        assertTrue(e.getMessage().contains("line 2"));
    }

    @Test void invalidOverrides() {
        assertThrows(IllegalArgumentException.class, () -> UnidicUserDictionary.builder().add("a\nb").build());
        assertThrows(IllegalArgumentException.class, () -> UnidicUserDictionary.builder()
                .add(DictionaryEntry.builder().surface("a").upos("VERB").build()).build());
        assertThrows(IllegalArgumentException.class, () -> UnidicUserDictionary.builder()
                .addJsonl(input("{\"surface\":\"a\",\"unidic\":{\"cost\":1.25}}")).build());
        assertThrows(IOException.class, () -> UnidicCsvReader.load(new ByteArrayInputStream(new byte[]{(byte)255})));
    }

    private Path fixture() throws IOException {
        Path base = Files.createDirectory(tmp.resolve("base"));
        for (String file : Unidic.dictionaryFiles()) Files.writeString(base.resolve(file), switch (file) {
            case "char.def" -> "DEFAULT 0 1 0\n";
            case "matrix.def" -> "1 1\n0 0 0\n";
            case "unk.def" -> "DEFAULT,0,0,10000,未知語\n";
            case "lex_3_1.csv" -> "米,0,0,100,名詞\n騒動,0,0,100,名詞\n";
            default -> "";
        });
        return base;
    }

    @Test void viterbiAndIsolation() throws IOException {
        Path base = fixture();
        for (int cost : new int[]{50, 300}) {
            var users = UnidicUserDictionary.builder().addCsv(input("米騒動,0,0," + cost + ",名詞")).build();
            var dict = Unidic.loadWithUser(base, MecabDictionary::load, users);
            assertEquals(cost == 50 ? 1 : 2, new LatticeTokenizer(dict).tokenize("米騒動").length);
        }
        assertEquals(2, new LatticeTokenizer(MecabDictionary.load(base)).tokenize("米騒動").length);
        assertFalse(Files.exists(base.resolve("user.csv")));
        try (var dirs = Files.list(tmp)) { assertEquals(List.of(base), dirs.toList()); }
    }

    @Test void cleanupOnLoadFailure() throws IOException {
        Path base = fixture();
        var user = UnidicUserDictionary.builder().add("米騒動").build();
        var stage = new AtomicReference<Path>();
        assertThrows(IOException.class, () -> Unidic.loadWithUser(base, (dir, cs) -> {
            stage.set(dir);
            assertTrue(Files.isRegularFile(dir.resolve("user.csv")));
            throw new IOException("test");
        }, user));
        assertFalse(Files.exists(stage.get()));
        assertTrue(Files.exists(base.resolve("matrix.def")));
    }
}
