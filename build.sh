#!/usr/bin/env bash
# Compile ASTRANUM and package it as astranum.jar   (needs JDK 11+)
set -e
rm -rf out && mkdir out
javac -d out src/*.java src/astranum/story/*.java
printf "Main-Class: ASTRANUM\n" > out/manifest.txt
jar cfm astranum.jar out/manifest.txt -C out .
echo "Built astranum.jar  ->  run with:  java -jar astranum.jar"
