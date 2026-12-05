@echo off
rem Compile ASTRANUM and package it as astranum.jar   (needs JDK 11+)
if exist out rmdir /s /q out
mkdir out
javac --release 17 -d out src\*.java src\astranum\story\*.java || exit /b 1
xcopy /E /I /Q /Y resources out >nul
echo Main-Class: ASTRANUM> out\manifest.txt
jar cfm astranum.jar out\manifest.txt -C out .
echo Built astranum.jar. Run with:  java -jar astranum.jar
