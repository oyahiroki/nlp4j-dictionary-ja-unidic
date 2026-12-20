// SPDX-License-Identifier: Apache-2.0
package nlp4j.dictionary.ja.unidic;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import nlp4j.pos.*;
import org.junit.jupiter.api.Test;

class UnidicUposMapperTest {
    private final UnidicUposMapper mapper = UnidicUposMapper.builder().build();
    private static final List<String> DEVELOPMENT = List.of("名詞", "普通名詞", "サ変可能", "*");
    private static final List<String> DO = List.of("動詞","非自立可能","*","*","サ行変格","連用形-一般",
            "スル","為る","し","シ","する");

    @Test void exampleSentence() {
        var tokens = List.of("代名詞", "助詞-係助詞", "名詞-普通名詞-一般", "助詞-格助詞",
                "動詞-一般", "助動詞", "補助記号-句点");
        assertArrayEquals(new String[]{"PRON","ADP","NOUN","ADP","VERB","AUX","PUNCT"},
                mapper.map(tokens, s -> List.of(s.split("-"))));
    }

    @Test void autoUsesOnlyAdjacentTokensInSameSentence() {
        assertArrayEquals(new String[]{"VERB","AUX","AUX"},
                mapper.map(List.of(DEVELOPMENT, DO, List.of("助動詞"))));
        assertArrayEquals(new String[]{"NOUN","ADP","VERB"},
                mapper.map(List.of(DEVELOPMENT, List.of("助詞","格助詞"), DO)));
        assertArrayEquals(new String[]{"NOUN"}, mapper.map(List.of(DEVELOPMENT)));
        assertArrayEquals(new String[]{"VERB"}, mapper.map(List.of(DO)));
    }

    @Test void sahenAdjectivalAndLemmaOnly() {
        assertArrayEquals(new String[]{"VERB","AUX"}, mapper.map(List.of(
                List.of("名詞","普通名詞","サ変形状詞可能"), DO.subList(0,8))));
    }

    @Test void nounPolicy() {
        var noun = UnidicUposMapper.builder().sahenPolicy(SahenPolicy.ALWAYS_NOUN).build();
        assertArrayEquals(new String[]{"NOUN","VERB"}, noun.map(List.of(DEVELOPMENT, DO)));
    }

    @Test void verbPolicy() {
        var verb = UnidicUposMapper.builder().sahenPolicy(SahenPolicy.ALWAYS_VERB).build();
        assertArrayEquals(new String[]{"VERB","ADP"}, verb.map(List.of(DEVELOPMENT, List.of("助詞","格助詞"))));
    }

    @Test void noFeaturesAndUnknownTags() {
        assertEquals(0, mapper.map(List.of()).length);
        assertArrayEquals(new String[]{"X","X","X"}, mapper.map(List.of(List.of(), List.of("*"), List.of("未定義"))));
    }

    @Test void specificRulesWin() {
        assertEquals("PROPN", mapper.convert("名詞-固有名詞-人名-姓"));
        assertEquals("NUM", mapper.convert("名詞-数詞"));
        assertEquals("SCONJ", mapper.convert("助詞-接続助詞"));
        assertEquals("ADJ", mapper.convert("形容詞-一般"));
        assertEquals("SYM", mapper.convert("補助記号-一般"));
    }

    @Test void customRulesAndValidation() {
        var r = new PosMappingRule(MatchType.EXACT, "test", "INTJ", 1);
        var custom = UnidicUposMapper.builder().rules(List.of(r)).build();
        assertEquals("INTJ", custom.convert("test"));
        assertEquals("X", custom.convert("代名詞"));
        assertThrows(IllegalArgumentException.class, () -> UnidicUposMapper.builder().rules(List.of(
                new PosMappingRule(MatchType.EXACT, "test", "BAD", 0))).build());
    }
}
