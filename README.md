# NLP4J Japanese Dictionary — UniDic CWJ

Version 0.4.0.0 is a Java 21 installer, offline loader and UPOS mapper for UniDic CWJ 3.1.1.
The installer CLI still runs on the JDK alone. User dictionaries use
org.nlp4j:nlp4j-dictionary:0.1.0.0 and its transitive Gson dependency. Apache OpenNLP 3.0.1 is a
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
lemma, orthographic base form, kana, pronunciation unknown status and UPOS.
Pass other sentences with `"-Dexec.args=東京都に住んでいます。 私は学生です。"`.
In Eclipse, import an existing Maven project and launch
[OpenNlpUniDicExample](src/test/java/nlp4j/dictionary/ja/unidic/OpenNlpUniDicExample.java)
with VM arguments `-Xmx8g -Dopennlp.max.matrix.cells=240452888`.
The scripts supply both options. Set `-Dunidic.offline=true` to skip the
example's install call. The option applies to the sample, not to Maven dependency resolution.

## User dictionaries

Run [UserDictionaryExample](src/test/java/nlp4j/dictionary/ja/unidic/UserDictionaryExample.java)
from the project root. Each mode analyzes the same sentences, so it is easy to
see which terms a given source adds. Use **all** to load all sources in one pass.
Analysis uses the same installation and memory settings as the basic example.
**export** only converts files and works without the large UniDic download.

| Mode | Windows cmd.exe | Linux, macOS or WSL | Source |
| --- | --- | --- | --- |
| builder | `scripts\user.bat builder` | `bash scripts/user.sh builder` | 米騒動 and 形態素解析 |
| csv | `scripts\user.bat csv` | `bash scripts/user.sh csv` | [自然言語処理](examples/user.csv) |
| jsonl | `scripts\user.bat jsonl` | `bash scripts/user.sh jsonl` | [生成AI and its alias](examples/user.jsonl) |
| dictionary | `scripts\user.bat dictionary` | `bash scripts/user.sh dictionary` | NLP4J as a proper noun |
| streams | `scripts\user.bat streams` | `bash scripts/user.sh streams` | CSV and JSONL input streams |
| all | `scripts\user.bat all` | `bash scripts/user.sh all` | All four sources |
| export | `scripts\user.bat export` | `bash scripts/user.sh export` | Write target/user.csv |

For Eclipse, run UserDictionaryExample with the same VM options as the basic
example and a mode as the first program argument. Additional arguments replace
the default sentences. To skip installation, include `-Dunidic.offline=true`
in the JVM options. The example scripts use Maven's test classpath.

### Register terms in Java

Each example below constructs a separate dictionary. The project uses
`nlp4j.dictionary.Dictionary` (avoid importing `java.util.Dictionary`).

```java
import java.nio.file.Files;
import java.nio.file.Path;
import nlp4j.dictionary.Dictionary;
import nlp4j.dictionary.DictionaryEntry;
import nlp4j.dictionary.ja.unidic.*;
import opennlp.tools.tokenize.lattice.LatticeTokenizer;
import opennlp.tools.tokenize.lattice.MecabDictionary;

// Inside a method that throws IOException
var manual = UnidicUserDictionary.builder()
        .add("米騒動", "コメソウドウ").add("形態素解析").build();

var csv = UnidicUserDictionary.builder().addCsv(Path.of("examples/user.csv")).build();

var jsonl = UnidicUserDictionary.builder()
        .addJsonl(Path.of("examples/user.jsonl")).expandAliases(true).build();

Dictionary terms = new Dictionary();
terms.add(DictionaryEntry.builder().surface("NLP4J").upos("PROPN").build());
var existing = UnidicUserDictionary.builder().addAll(terms).build();

var users = UnidicUserDictionary.builder()
        .defaultCost(-5000).expandAliases(true)
        .add("米騒動", "コメソウドウ")
        .addCsv(Path.of("examples/user.csv"))
        .addJsonl(Path.of("examples/user.jsonl"))
        .addAll(terms).build();

// Install UniDic once before this step. Reuse the loaded tokenizer.
var tokenizer = new LatticeTokenizer(Unidic.load(MecabDictionary::load, users));
System.out.println(java.util.Arrays.toString(tokenizer.tokenize("米騒動を調べる。")));
// [米騒動, を, 調べる, 。]
```

### Streams and conversion without tokenization

```java
try (var in = Files.newInputStream(Path.of("examples/user.jsonl"))) {
    var users = UnidicUserDictionary.builder().addJsonl(in).build();
    users.writeCsv(System.out);
}
var terms = UnidicCsvReader.load(Path.of("examples/user.csv"));
UnidicCsvWriter.write(terms, Path.of("converted.csv"));
```

Both input formats accept Path and InputStream. CSV output accepts Path and
OutputStream. Callers own their streams. Exports replace the destination.
Keep source JSONL for metadata such as tags, IDs and descriptions.

### Format and matching behavior

- UTF-8, optional leading BOM, one record per line. JSONL requires a nonblank
  surface. Optional fields include reading, lemma, lang (ja or jpn), upos,
  aliases and unidic. See [user.jsonl](examples/user.jsonl).
- Generated entries use CWJ 3.1.1 noun templates. NOUN (default) uses IDs
  5342/8584 and PROPN uses 475/9601. Missing readings become *. A supplied
  reading is also used as an approximate pronunciation. Alias expansion is
  off by default. Enabled aliases reuse the lemma and reading. Use separate
  entries for different readings. Identical serialized rows are deduplicated.
- Optional unidic fields include leftId, rightId, cost and pos1 through pos4.
  Explicit costs override defaultCost. For other POS types supply full native
  features and matching IDs via CSV or unidic.features. Native features take
  precedence over generated features. The caller is responsible for their consistency.
- Headerless CSV starts with surface,leftId,rightId,cost followed by UniDic
  features. Quote fields containing commas and double embedded quotes.
  The reader retains the native feature array, including empty trailing fields.
  Use IDs from the same dictionary release. IPADIC IDs are incompatible.
- OpenNLP chooses the lowest total path cost, including connections. The
  default word cost of -5000 favors the registered word but cannot guarantee
  a match. A changed dictionary requires a new load. Whitespace splits the
  input before lattice search.
- The nonempty user overload prepares a private directory next to the cache
  or under the system temporary directory. It hard-links base files when
  supported and copies them otherwise (allow about 4 GiB extra if needed).
  It writes user.csv there and removes the temporary files after loading,
  including on loader errors. Use an eager, read-only loader. Never edit
  hard-linked files. A forced process termination may leave a temporary folder.
- OpenNLP 3.0.1 reads paths. Stream inputs are consumed by the Java adapter.
  No permanent user CSV is needed. The original single-argument load still works.

## UniDic to Universal POS

The bundled [mapping table](src/main/resources/nlp4j/dictionary/ja/unidic/unidic-upos.tsv)
converts UniDic tags to the [17 UPOS labels](https://universaldependencies.org/u/pos/).
This makes it possible to supply aligned token and POS arrays to a parser trained on
[UD Japanese-GSD](https://github.com/UniversalDependencies/UD_Japanese-GSD).
The mapper uses hand-written rules. It does not run the parser or reproduce all
context-dependent annotations in the treebank. Token boundaries are unchanged.

With a loaded tokenizer, create a mapper once and pass one sentence per call.

```java
import nlp4j.dictionary.ja.unidic.SahenPolicy;
import nlp4j.dictionary.ja.unidic.UnidicUposMapper;
import opennlp.tools.tokenize.lattice.Morpheme;

// Inside a method with a LatticeTokenizer named tokenizer
var mapper = UnidicUposMapper.builder().sahenPolicy(SahenPolicy.AUTO).build();
var tokens = tokenizer.analyze("私は本を読みます。");
String[] words = tokens.stream().map(Morpheme::surface).toArray(String[]::new);
String[] tags = mapper.map(tokens, Morpheme::features);
// 私    は   本    を   読み  ます  。
// PRON ADP NOUN ADP VERB AUX PUNCT
```

The mapper joins POS1 through POS4 with hyphens, skipping empty levels and
`*`. Unmatched keys return `X`. Native features remain available on each token.
A token marked unknown can still have a usable native POS.

### Sahen policy

| Policy | 開発 / する | 開発 / を / 行う |
| --- | --- | --- |
| AUTO (default) | VERB AUX | NOUN ADP VERB |
| ALWAYS_NOUN | NOUN VERB | NOUN ADP VERB |
| ALWAYS_VERB | VERB AUX | VERB ADP VERB |

The policy takes precedence over the table for 名詞-普通名詞-サ変可能 and
名詞-普通名詞-サ変形状詞可能. AUTO checks whether the immediately following
verb has orthBase する or lemma する or 為る, including inflections such as
し in 開発した. It does not look across particles. For isolated keys,
`mapper.convert("名詞-普通名詞-サ変可能")` has no following verb and returns
`NOUN` in AUTO. Each token receives a single tag.

### Reusable string mapping

```java
var mapping = nlp4j.pos.PosTagMapper.builder()
    .map("NOUN-PROPER", "PROPN")
    .prefix("VERB-", "VERB")
    .regex("NOUN.*", "NOUN")
    .defaultTag("X").cacheSize(512).build();
String tag = mapping.convert("NOUN-PL"); // NOUN
```

Targets can be any nonblank string in the generic API. The UniDic adapter
validates targets against `nlp4j.pos.UPOS`. Only context-free lookups are cached.
The generic builder disables caching by default. The UniDic adapter caches up
to 512 POS keys.

### Custom TSV

Copy the bundled table and edit it as UTF-8. Load it as a replacement table.

```java
try (var input = java.nio.file.Files.newInputStream(java.nio.file.Path.of("custom.tsv"))) {
    var rules = new nlp4j.pos.TsvMappingLoader().load(input);
    var custom = UnidicUposMapper.builder().rules(rules).build();
    System.out.println(custom.convert("名詞-普通名詞-一般"));
}
```

- UTF-8 only. A leading BOM is accepted. LF and CRLF are supported.
- Blank lines and lines starting with `#` after optional whitespace are ignored.
- The first remaining line names the columns. Required names are `type`, `source`
  and `target`. Optional integer `priority` defaults to zero. Extra named columns
  are ignored. Keep all tabs, including those before empty trailing fields.
- Use literal tab separators without quoting. Source and target are preserved
  verbatim. No Unicode normalization is applied.
- Higher priority wins. Ties use EXACT before PREFIX before REGEX, then file
  order. Java regexes match the whole key. Use trusted rule files.
- Implement `PosMappingLoader` for another format. The caller closes the stream.

Run `mvn clean verify` for the offline fixture and mapping tests. The full
OpenNLP example requires a separate dictionary installation or download.

## Standalone installer

The following commands run with just Java. Choose one install method.
A populated cache is reused even when install is called again.

### Local ZIP (offline)

Use the standard [unidic-cwj-3.1.1.zip](https://data.nlp4j.org/dictionary/ja/unidic/unidic-cwj-3.1.1.zip).
Leave it zipped. The full archive and matrix.bin alone are incompatible.

```bat
java -jar target\nlp4j-dictionary-ja-unidic-0.4.0.0.jar install "%USERPROFILE%\Downloads\unidic-cwj-3.1.1.zip"
scripts\example.bat -Dunidic.offline=true
```

```bash
java -jar target/nlp4j-dictionary-ja-unidic-0.4.0.0.jar install "$HOME/Downloads/unidic-cwj-3.1.1.zip"
bash scripts/example.sh -Dunidic.offline=true
```

### Online installation and offline checks

```shell
java -jar target/nlp4j-dictionary-ja-unidic-0.4.0.0.jar install
java -jar target/nlp4j-dictionary-ja-unidic-0.4.0.0.jar status
java -jar target/nlp4j-dictionary-ja-unidic-0.4.0.0.jar verify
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
  <version>0.4.0.0</version>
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
- The installer stores the prepared lexicon and matrix.def. The dictionary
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
