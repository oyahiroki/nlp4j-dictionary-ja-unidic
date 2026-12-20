# Three ways to register the same two terms

Extract this ZIP into the directory containing the pom.xml of
nlp4j-dictionary-ja-unidic 0.4.0.0. The original UserDictionaryExample
can stay in place. Run from the project root so that relative paths resolve.

| Class | Registration in Step 2 |
| --- | --- |
| UserDictionaryExample_1_CSV | Read UniDic rows from examples/user-terms.csv |
| UserDictionaryExample2_JSONL | Read NLP4J records from examples/user-terms.jsonl |
| UserDictionaryExample3_Builder | Supply the spelling and reading in Java |

All three classes have a single main method. Steps 1 and 3–5 are identical.
The sentence is 自然言語処理で米騒動を調べる。 Look for 自然言語処理 and 米騒動
on separate lines, each tagged NOUN.

## Eclipse

Use JDK 21. Select a class and use Run As → Java Application.
Set the working directory to the project root. Use these VM arguments.

```text
-Xmx8g -Dopennlp.max.matrix.cells=240452888
```

The first run can download about 526 MiB and prepare the UniDic cache.
Add -Dunidic.offline=true to use an existing installation without downloading.

## Windows Command Prompt

Run any one of these commands. Each invocation loads the full dictionary.

```bat
scripts\example.bat -Dexec.mainClass=nlp4j.dictionary.ja.unidic.UserDictionaryExample_1_CSV
scripts\example.bat -Dexec.mainClass=nlp4j.dictionary.ja.unidic.UserDictionaryExample2_JSONL
scripts\example.bat -Dexec.mainClass=nlp4j.dictionary.ja.unidic.UserDictionaryExample3_Builder
```

For Linux, macOS or WSL use `bash scripts/example.sh` with the same -Dexec.mainClass argument.
