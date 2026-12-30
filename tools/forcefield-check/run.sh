#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
neo_version=$(sed -n 's/^neo_version=//p' gradle.properties)
: "${neo_version:?Missing neo_version in gradle.properties}"
out=/data/java/advancedrocket-forcefield-check
mkdir -p "$out/classes" "$out/empty"
cp_value=.gradle/repositories/ng_dummy_ng/net/neoforged/neoforge/${neo_version}/neoforge-${neo_version}.jar
while IFS= read -r jar; do cp_value="$cp_value:$jar"; done < <(find /data/java/neoforge/libraries build/lightwood-check/deps build/plate-recipe-check/deps build/space-render-check/deps -name '*.jar')
javac -proc:none -implicit:none -sourcepath "$out/empty" -cp "$cp_value" -d "$out/classes" tools/forcefield-check/stubs/passplease/advancedRocketry/block/BlockRegister.java src/main/java/passplease/advancedRocketry/block/BlockForceField.java src/main/java/passplease/advancedRocketry/block/BlockForceFieldProjector.java tools/forcefield-check/ForceFieldCheck.java
java -cp "$out/classes:$cp_value" passplease.advancedRocketry.block.ForceFieldCheck
