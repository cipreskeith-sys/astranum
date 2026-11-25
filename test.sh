#!/usr/bin/env bash
# Compile and run the account-system tests (no libraries needed)
set -e
rm -rf out && mkdir out
javac -d out src/*.java src/astranum/story/*.java test/*.java
java -cp out AccountManagerTest
java -cp out AccountStoryTest
java -cp out StoryProgressTest
java -cp out StoryCollectionPanelTest
