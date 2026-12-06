#!/bin/bash
# Rebuild against whatever Iron's / Controllable / Framework jars are in ./libs.
# To update: drop the new jars into libs/ and run this. A compile error means an API changed.
set -e
cd "$(dirname "$0")"
rm -rf out build gen && mkdir -p out build gen/dev/chosti/ironscontrollable
VER=$(grep -m1 '^version=' resources/META-INF/mods.toml | cut -d'"' -f2)
# The version shown in the startup message comes from mods.toml.
printf 'package dev.chosti.ironscontrollable;\nfinal class BuildInfo { private BuildInfo() {} static final String VERSION = "%s"; }\n' "$VER" > gen/dev/chosti/ironscontrollable/BuildInfo.java
CP="out-stubs:$(ls libs/*.jar | tr '\n' ':')"
mkdir -p out-stubs && javac -nowarn -d out-stubs $(find stubs -name '*.java')
javac --release 17 -cp "$CP" -d out $(find src gen -name '*.java')
cp -r resources/* out/
(cd out && jar --create --file "../build/ironscontrollable-1.20.1-$VER.jar" .)
echo "Built build/ironscontrollable-1.20.1-$VER.jar"
