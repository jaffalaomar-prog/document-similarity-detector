#!/bin/sh
# Rebuilds the online demo in docs/ from the web page and the samples.
set -e
cd "$(dirname "$0")"
mkdir -p build
javac -encoding UTF-8 -d build src/similarity/*.java demo/DemoBuilder.java
cp -r src/web build/
java -cp build similarity.DemoBuilder
