#!/bin/sh
# Compiles and starts the app. Usage: ./run.sh [web [port] | chat | report [folder]]
set -e
cd "$(dirname "$0")"
mkdir -p build
javac -encoding UTF-8 -d build src/similarity/*.java
cp -r src/web build/
exec java -cp build similarity.Main "$@"
