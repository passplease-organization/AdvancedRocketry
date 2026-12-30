#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
neo_version=$(sed -n 's/^neo_version=//p' gradle.properties)
: "${neo_version:?Missing neo_version in gradle.properties}"
out=/data/java/advancedrocket-fluid-tank-check
mkdir -p "$out/classes" "$out/empty"
cp_value=.gradle/repositories/ng_dummy_ng/net/neoforged/neoforge/${neo_version}/neoforge-${neo_version}.jar
while IFS= read -r jar; do cp_value="$cp_value:$jar"; done < <(find /data/java/neoforge/libraries build/lightwood-check/deps build/plate-recipe-check/deps build/space-render-check/deps -name '*.jar')
mapfile -t stubs < <(find tools/fluid-tank-check/stubs -name '*.java')
root=src/main/java/passplease/advancedRocketry
javac -proc:none -implicit:none -sourcepath "$out/empty" -cp "$cp_value" -d "$out/classes" "${stubs[@]}" "$root/TransformHelper.java" "$root/block/BaseBlockEntityHolder.java" "$root/block/BlockPressurizedFluidTank.java" "$root/tile/TileFluidTank.java" "$root/GUI/FluidTankMenu.java" "$root/GUI/FluidTankScreen.java" "$root/client/render/RenderTank.java"
if test -f tools/fluid-tank-check/FluidTankCheck.java; then
javac -proc:none -cp "$out/classes:$cp_value" -d "$out/classes" tools/fluid-tank-check/FluidTankCheck.java
java -cp "$out/classes:$cp_value" passplease.advancedRocketry.tile.FluidTankCheck
fi
