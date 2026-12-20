// SPDX-License-Identifier: Apache-2.0
package nlp4j.dictionary.ja.unidic;

import static org.junit.jupiter.api.Assertions.*;
import java.io.*;
import java.nio.file.*;
import java.util.List;
import opennlp.tools.tokenize.lattice.LatticeTokenizer;
import opennlp.tools.tokenize.lattice.MecabDictionary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UnidicTest {
    @TempDir Path dir;

    @Test void asymmetricSignedMatrix() throws IOException {
        byte[] bytes = {3,0,2,0, 1,0,2,0,3,0, -1,-1,0,-128,-1,127};
        Path target = dir.resolve("matrix.def");
        MatrixConverter.write(new ByteArrayInputStream(bytes), target);
        assertEquals("3 2\n0 0 1\n1 0 2\n2 0 3\n0 1 -1\n1 1 -32768\n2 1 32767\n", Files.readString(target));
        assertThrows(FileAlreadyExistsException.class, () -> MatrixConverter.write(new ByteArrayInputStream(bytes), target));
    }

    @Test void malformedMatrix() {
        for (byte[] bytes : new byte[][]{{0,0,1,0}, {1,0,1,0,0}, {1,0,1,0,0,0,1}}) {
            assertThrows(IOException.class, () -> MatrixConverter.write(
                    new ByteArrayInputStream(bytes), dir.resolve("m" + bytes.length)));
        }
    }

    @Test void resourceNames() {
        assertEquals("3.1.1", Unidic.version());
        assertEquals(List.of("lex_3_1.csv"), Unidic.csvFiles());
        assertThrows(IllegalArgumentException.class, () -> Unidic.openReader("../pom.xml"));
        assertThrows(IllegalArgumentException.class, () -> Unidic.openReader("matrix.bin"));
    }

    @Test void offlineAndCorruptZip() throws IOException {
        Path dest = dir.resolve("cache");
        Path wrong = Files.writeString(dir.resolve("bad.zip"), "bad");
        assertFalse(UnidicResources.available(dest));
        assertThrows(IOException.class, () -> UnidicResources.install(dest, wrong));
        assertFalse(Files.exists(dest));
        assertEquals("bad", Files.readString(wrong));
        Files.createDirectory(dest);
        Path keep = Files.writeString(dest.resolve("user.txt"), "keep");
        assertThrows(IOException.class, () -> UnidicResources.install(dest, wrong));
        assertTrue(Files.exists(keep));
    }

    @Test void cacheAndOpenNlp() throws IOException {
        Path source = dir.resolve("source.zip");
        String invalid = ",10643,4176,-1092,*,23697232981271040,86210";
        try (var z = new java.util.zip.ZipOutputStream(Files.newOutputStream(source))) {
            for (String entry : List.of("lex_3_1.csv", "char.def", "unk.def", "matrix.bin",
                    "liceses/BSD", "liceses/COPYING", "liceses/AUTHORS", "README", "dicrc")) {
                z.putNextEntry(new java.util.zip.ZipEntry(UnidicResources.PREFIX + entry));
                String text = switch (entry) {
                    case "lex_3_1.csv" -> invalid + "\n本,0,0,-3000,名詞,普通名詞,一般,*,*,*,ホン,本,本,ホン,本\n";
                    case "char.def" -> "DEFAULT 0 1 0\nSPACE 0 1 0\n0x0020 SPACE\n";
                    case "unk.def" -> "DEFAULT,0,0,9000,未知語\nSPACE,0,0,0,空白\n";
                    default -> "fixture";
                };
                if (entry.equals("matrix.bin")) z.write(new byte[]{1,0,1,0,0,0});
                else z.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                z.closeEntry();
            }
        }
        Path dest = Files.createDirectory(dir.resolve("test"));
        UnidicResources.expand(source, dest);
        assertTrue(Files.readString(dest.resolve("lex_3_1.csv")).startsWith("\n本,"));
        assertFalse(UnidicResources.available(dest));
        UnidicResources.mark(dest);
        assertTrue(UnidicResources.verify(dest));
        assertEquals(dest, UnidicResources.install(dest, null));
        var tokenizer = new LatticeTokenizer(MecabDictionary.load(dest, java.nio.charset.StandardCharsets.UTF_8));
        assertEquals("本", tokenizer.analyze("本").getFirst().features().get(7));
        assertTrue(tokenizer.analyze("猫").getFirst().unknown());
        Files.writeString(dest.resolve("README"), "changed");
        assertTrue(UnidicResources.available(dest));
        assertFalse(UnidicResources.verify(dest));
        Files.delete(dest.resolve("matrix.def"));
        assertFalse(UnidicResources.available(dest));
    }

    @Test void localHttpTransport() throws IOException {
        var server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/file", exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200, 3);
                exchange.getResponseBody().write(new byte[]{1,2,3});
            }
        });
        server.start();
        try {
            var uri = java.net.URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/file");
            Path out = dir.resolve("copy");
            UnidicResources.download(uri, out, 3);
            assertArrayEquals(new byte[]{1,2,3}, Files.readAllBytes(out));
            assertThrows(IOException.class, () -> UnidicResources.download(uri, dir.resolve("short"), 4));
            assertThrows(IOException.class, () -> UnidicResources.download(uri.resolve("/404"), dir.resolve("404"), 3));
        } finally {
            server.stop(0);
        }
    }
}
