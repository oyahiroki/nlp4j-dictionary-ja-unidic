// SPDX-License-Identifier: Apache-2.0
package nlp4j.pos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PosTagMapperTest {
	private List<PosMappingRule> read(String input) throws IOException {
		return new TsvMappingLoader().load(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
	}

	@Test
	void precedenceAndFullMatch() {
		var m = PosTagMapper.builder().regex("NOUN.*", "noun").prefix("NOUN-", "prefix").map("NOUN-A", "exact")
				.map("NOUN-A", "late").defaultTag("?").build();
		assertEquals("exact", m.convert("NOUN-A"));
		assertEquals("prefix", m.convert("NOUN-B"));
		assertEquals("noun", m.convert("NOUN_PL"));
		assertEquals("?", m.convert("XNOUN"));
		assertEquals("?", m.convert(null));
	}

	@Test
	void bomCrLfAndExtendedColumns() throws IOException {
		var rules = read("\uFEFF# comment\r\n\r\ntarget\tsource\ttype\tpriority\tnote\r\n"
				+ "VERB\t動詞.*\tREGEX\t10\t\r\nNOUN\t動詞\tEXACT\t\ttest\r\n");
		var builder = PosTagMapper.builder();
		rules.forEach(builder::rule);
		assertEquals("VERB", builder.build().convert("動詞"));
		assertEquals(0, rules.get(1).priority());
	}

	@ParameterizedTest
	@ValueSource(strings = { "BAD\tx\ty\t0", "EXACT\tx\t\t0", "PREFIX\t\ty\t0", "REGEX\t[\ty\t0",
			"EXACT\tx\ty\tinvalid", "EXACT\tx" })
	void badRowsIncludeLineNumber(String row) {
		var e = assertThrows(IOException.class, () -> read("# rules\ntype\tsource\ttarget\tpriority\n" + row));
		assertTrue(e.getMessage().contains("line 3"));
	}

	@Test
	void invalidHeaders() {
		for (String header : List.of("# empty", "type\tsource", "type\tsource\ttarget\ttype"))
			assertThrows(IOException.class, () -> read(header));
	}

	@Test
	void invalidUtf8Fails() {
		byte[] bytes = "type\tsource\ttarget\nEXACT\tA\tB".getBytes(StandardCharsets.UTF_8);
		bytes[bytes.length - 1] = (byte) 0xff;
		assertThrows(java.nio.charset.MalformedInputException.class,
				() -> new TsvMappingLoader().load(new ByteArrayInputStream(bytes)));
	}

	@Test
	void cacheIsThreadSafeAndBuilderIsDetached() {
		var b = PosTagMapper.builder().map("a", "A").cacheSize(2);
		var m = b.build();
		b.map("b", "B");
		IntStream.range(0, 1000).parallel().forEach(i -> {
			assertEquals("X", m.convert(Integer.toString(i)));
			assertEquals("A", m.convert("a"));
		});
		assertEquals("X", m.convert("b"));
	}
}
