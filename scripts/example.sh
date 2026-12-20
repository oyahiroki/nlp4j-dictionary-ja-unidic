#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
export MAVEN_OPTS="${MAVEN_OPTS:-} -Xmx8g -Dopennlp.max.matrix.cells=240452888"
exec mvn -q test-compile exec:java "$@"
