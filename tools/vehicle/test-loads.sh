#!/bin/sh
set -eu
cd "$(dirname "$0")/../.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" mods/exile-core/src/main/java/com/cybersicilian/exile_core/vehicle/LoadArithmetic.java tools/vehicle/LoadArithmeticTest.java
java -cp "$tmp" com.cybersicilian.exile_core.vehicle.LoadArithmeticTest
