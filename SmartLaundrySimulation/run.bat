@echo off
rem Compile and start the dashboard (needs a JDK 17 or newer).
cd /d "%~dp0"
if not exist out mkdir out
dir /s /b src\*.java > sources.txt
javac -d out @sources.txt && java -cp out com.assignment.laundry.Main %*
del sources.txt
