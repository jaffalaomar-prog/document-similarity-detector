#!/bin/sh
# Compiles everything and runs the tests.
set -e
cd "$(dirname "$0")"
mkdir -p build
javac -encoding UTF-8 -d build src/similarity/*.java test/similarity/*.java
cp -r src/web build/
java -cp build similarity.Tests
