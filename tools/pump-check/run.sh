#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
neo_version=$(sed -n 's/^neo_version=//p' gradle.properties)
: "${neo_version:?Missing neo_version in gradle.properties}"
out=/data/java/advancedrocket-pump-check
mkdir -p "$out/classes" "$out/empty"
cp_value=.gradle/repositories/ng_dummy_ng/net/neoforged/neoforge/${neo_version}/neoforge-${neo_version}.jar
while IFS= read -r jar; do cp_value="$cp_value:$jar"; done < <(find /data/java/neoforge/libraries build/lightwood-check/deps build/plate-recipe-check/deps build/space-render-check/deps -name '*.jar')
mapfile -t stubs < <(find tools/pump-check/stubs -name '*.java')
r=src/main/java/passplease/advancedRocketry
sources=(TransformHelper.java api/Constants.java block/BaseBlockEntityHolder.java block/BlockPump.java tile/TilePump.java block/BlockSolarGenerator.java tile/TileSolarPanel.java GUI/SolarGeneratorMenu.java GUI/SolarGeneratorScreen.java block/BlockPressurizedFluidTank.java tile/TileFluidTank.java GUI/FluidTankMenu.java GUI/FluidTankScreen.java network/PacketFluidParticle.java client/VentEffects.java entity/fx/InverseTrailFluid.java entity/fx/OxygenTraceFX.java entity/fx/OxygenCloudFX.java)
for i in "${!sources[@]}"; do sources[$i]="$r/${sources[$i]}"; done
javac -proc:none -implicit:none -sourcepath "$out/empty" -cp "$cp_value" -d "$out/classes" "${stubs[@]}" "${sources[@]}"
if test -f tools/pump-check/PumpCheck.java; then
javac -proc:none -cp "$out/classes:$cp_value" -d "$out/classes" tools/pump-check/PumpCheck.java
java -cp "$out/classes:$cp_value" passplease.advancedRocketry.tile.PumpCheck
fi
