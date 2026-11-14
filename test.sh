#!/usr/bin/env bash
# Compile and run the account-system tests (no libraries needed)
set -e
rm -rf out && mkdir out
javac -d out src/*.java test/*.java
java -cp out AccountManagerTest
