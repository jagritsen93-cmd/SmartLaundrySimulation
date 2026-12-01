#!/bin/sh
# Compile and start the dashboard (needs a JDK 17 or newer).
cd "$(dirname "$0")"
mkdir -p out
javac -d out $(find src -name '*.java') && java -cp out com.assignment.laundry.Main "$@"
