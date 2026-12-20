#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
exec bash scripts/example.sh -Dexec.mainClass=nlp4j.dictionary.ja.unidic.UserDictionaryExample "-Dexec.args=${*:-all}"
