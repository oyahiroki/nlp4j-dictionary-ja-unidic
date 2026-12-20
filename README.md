# NLP4J Japanese Dictionary — UniDic CWJ

Version 0.2.0.0 is a Java 21 installer and offline loader for UniDic CWJ 3.1.1.
The library and executable JAR use only the JDK. Apache OpenNLP 3.0.1 is a
test dependency for the example. The Maven build excludes dictionary data.

## Quick start

Run from the directory containing pom.xml with JDK 21 and Maven 3.9.x.

```shell
mvn clean install
```

This builds and installs the Java artifact in your local Maven repository.
No dictionary is needed for the build. Unit tests use a tiny fixture and a
loopback HTTP server. Maven needs network access for uncached build dependencies.

**The example opts into a one-time download of about 526 MiB.**
Reserve at least 5 GiB on the cache volume. To avoid any dictionary download,
follow the local ZIP instructions first.

Windows cmd.exe

```bat
scripts\example.bat
```

Linux, macOS and WSL

```bash
bash scripts/example.sh
```

The example parses 私は本を読みます。 and prints offsets, native POS,
lemma, orthographic base form, kana, pronunciation and unknown status.
Pass other sentences with `"-Dexec.args=東京都に住んでいます。 私は学生です。"`.
In Eclipse, import an existing Maven project and launch
[OpenNlpUniDicExample](src/test/java/nlp4j/dictionary/ja/unidic/OpenNlpUniDicExample.java)
with VM arguments `-Xmx8g -Dopennlp.max.matrix.cells=240452888`.
The scripts supply both options. Set `-Dunidic.offline=true` to skip the
example's install call. The option applies to the sample, not to Maven dependency resolution.

## Standalone installer

The following commands run with just Java. Choose one install method.
A populated cache is reused even when install is called again.

### Local ZIP (offline)

Use the standard [unidic-cwj-3.1.1.zip](https://data.nlp4j.org/dictionary/ja/unidic/unidic-cwj-3.1.1.zip).
Leave it zipped. The full archive and matrix.bin alone are incompatible.

```bat
java -jar target\nlp4j-dictionary-ja-unidic-0.2.0.0.jar install "%USERPROFILE%\Downloads\unidic-cwj-3.1.1.zip"
scripts\example.bat -Dunidic.offline=true
```

```bash
java -jar target/nlp4j-dictionary-ja-unidic-0.2.0.0.jar install "$HOME/Downloads/unidic-cwj-3.1.1.zip"
bash scripts/example.sh -Dunidic.offline=true
```

### Online installation and offline checks

```shell
java -jar target/nlp4j-dictionary-ja-unidic-0.2.0.0.jar install
java -jar target/nlp4j-dictionary-ja-unidic-0.2.0.0.jar status
java -jar target/nlp4j-dictionary-ja-unidic-0.2.0.0.jar verify
```

`status` checks the completion marker and file sizes. `verify` reads the
entire cache and compares SHA-256 values against the local installation
manifest. It exits with an error for missing or changed data. This check
detects accidental changes and assumes a trusted local manifest.

## Use from Java

After local installation, add the following dependencies to a consumer POM.

```xml
<dependency>
  <groupId>org.nlp4j</groupId>
  <artifactId>nlp4j-dictionary-ja-unidic</artifactId>
  <version>0.2.0.0</version>
</dependency>
<dependency>
  <groupId>org.apache.opennlp</groupId>
  <artifactId>opennlp-runtime</artifactId>
  <version>3.0.1</version>
</dependency>
```

```java
import java.io.IOException;
import nlp4j.dictionary.ja.unidic.Unidic;
import opennlp.tools.tokenize.lattice.LatticeTokenizer;
import opennlp.tools.tokenize.lattice.MecabDictionary;
import opennlp.tools.tokenize.lattice.Morpheme;

public class Example {
    public static void main(String[] args) throws IOException {
        Unidic.install(); // Explicit network opt-in. Omit for offline use.
        MecabDictionary dictionary = Unidic.load(MecabDictionary::load);
        LatticeTokenizer tokenizer = new LatticeTokenizer(dictionary);
        for (Morpheme m : tokenizer.analyze("私は本を読みます。")) {
            System.out.println(m.surface() + "\t" + m.features());
        }
    }
}
```

For a local installation use `Unidic.install(java.nio.file.Path.of("unidic-cwj-3.1.1.zip"))`.
Only the no-argument install method can access the network. The loader fails
with instructions if the dictionary is unavailable. Reuse a loaded tokenizer
across sentences. Treat the directory passed to the loader as read-only.

## Storage and migration from 0.1.0.0

- Root precedence is `-Dnlp4j.home=PATH`, then `NLP4J_HOME`, then
  `${user.home}/.nlp4j`. The relative path is `dictionary/ja/unidic/3.1.1`.
  Use the same root for installation and parsing. Windows and WSL have
  different home directories by default.
- The old scripts/ImportUniDic.java workflow is retired. Install from the
  original ZIP once. Existing project-local dictionary files remain untouched.
  Use a fresh checkout or remove obsolete scripts before importing in Eclipse.
- Version 0.2 stores the prepared lexicon and matrix.def. The dictionary
  occupies about 3.70 GiB. Maven clean leaves it in place. The 15,626 × 15,388
  matrix requires the OpenNLP limit shown above. Matrix conversion runs only
  once. OpenNLP still reads the 3.74 GB text matrix into memory at startup.
- A file lock coordinates processes. The installer stages work in a sibling
  folder, checks the archive size and SHA-256, and publishes the completed
  directory by rename. Failed transfers can be retried from the beginning.
  Only temporary downloads are removed. User-supplied ZIPs are retained.
- For a damaged cache, stop applications using it, move the version directory
  aside, then reinstall. After a forced shutdown an abandoned .install-*
  staging directory may need manual cleanup when no installer is running.
- The pinned standard ZIP is 551,323,689 bytes. SHA-256 measured from the
  NLP4J mirror is
  `6f547a3e715639a3e0178a22df94223a147d95aceb112a590f2d684c644ad310`.
- The installer preserves the source ZIP and blanks the empty-surface record
  at lex_3_1.csv line 484 in the prepared copy. The public CSV iterator skips
  blank lines. `dictionaryFiles()`, `openReader(name)` and `extractTo(path)`
  refer to prepared files, including matrix.def in place of matrix.bin.

## Licensing

Java code is distributed under [Apache-2.0](LICENSE). For the external
dictionary see the [NINJAL archive](https://clrd.ninjal.ac.jp/unidic_archive/cwj/3.1.1/),
[NOTICE](NOTICE) and the original licensing files in the cache.
