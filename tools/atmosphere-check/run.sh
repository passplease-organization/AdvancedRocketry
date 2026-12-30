#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
neo_version=$(sed -n 's/^neo_version=//p' gradle.properties)
: "${neo_version:?Missing neo_version in gradle.properties}"
check_dir="${ATMOSPHERE_CHECK_DIR:-/data/java/advancedrocket-atmosphere-check}"
mkdir -p "$check_dir/classes" "$check_dir/empty"
vent_cp=.gradle/repositories/ng_dummy_ng/net/neoforged/neoforge/${neo_version}/neoforge-${neo_version}.jar
while IFS= read -r jar; do vent_cp="$vent_cp:$jar"; done < <(find /data/java/neoforge/libraries build/lightwood-check/deps build/plate-recipe-check/deps build/space-render-check/deps -name '*.jar')
vent_cp="$vent_cp:.references/aviation/META-INF/jarjar/*:.references/aviation/sable-2.0.6.jar:.references/aviation/create.jar:.references/aviation/META-INF/jarjar/sable-companion-common-1.21.1-1.6.0.jar:.references/aviation/META-INF/jarjar/dev.simulated_team.simulated.simulated-neoforge-1.21.1-1.3.3.jar"
printf '%s' "$vent_cp" > "$check_dir/classpath.txt"
mapfile -t vent_stubs < <(find tools/atmosphere-check/stubs -name '*.java' ! -name 'SableAtmosphereAdapter.java')
vent_src=src/main/java/passplease/advancedRocketry
javac -proc:none -implicit:none -sourcepath "$check_dir/empty" -cp "$vent_cp" -d "$check_dir/classes" "${vent_stubs[@]}" \
 "$vent_src/TransformHelper.java" "$vent_src/api/Constants.java" "$vent_src/api/INetworkMachine.java" "$vent_src/api/atmosphere/ISealableBlock.java" "$vent_src/api/atmosphere/IAtmosphere.java" "$vent_src/api/atmosphere/IAtmosphereSpreader.java" "$vent_src/api/atmosphere/IAtmosphereDetector.java" \
 "$vent_src/atmosphere/AtmospherePosition.java" "$vent_src/atmosphere/AtmosphereType.java" "$vent_src/atmosphere/AtmosphereExposure.java" "$vent_src/item/ItemAtmosphereAnalyzer.java" "$vent_src/atmosphere/AtmosphereProtection.java" "$vent_src/atmosphere/SealRules.java" "$vent_src/atmosphere/SealableBlockHandler.java" "$vent_src/atmosphere/AtmosphereTraversal.java" "$vent_src/atmosphere/AtmosphereHandler.java" "$vent_src/atmosphere/SableAtmosphereAdapter.java" \
 "$vent_src/block/BlockDoor2.java" "$vent_src/block/BaseBlockEntityHolder.java" "$vent_src/block/BlockOxygenVent.java" "$vent_src/tile/atmosphere/TileOxygenVent.java" \
 "$vent_src/GUI/OxygenVentMenu.java" "$vent_src/GUI/OxygenVentScreen.java" \
 "$vent_src/block/BlockRedstoneEmitter.java" "$vent_src/GUI/AtmosphereDetectorMenu.java" "$vent_src/GUI/AtmosphereDetectorScreen.java" \
 "$vent_src/client/VentEffects.java" "$vent_src/client/VentSound.java" "$vent_src/entity/fx/MachineParticle.java" "$vent_src/entity/fx/InverseTrailFluid.java" "$vent_src/entity/fx/OxygenTraceFX.java" "$vent_src/entity/fx/OxygenCloudFX.java" \
 "$vent_src/network/PacketMachine.java" "$vent_src/network/PacketAirParticle.java" "$vent_src/network/AtmosphereExposurePayload.java"

vent_cp="$check_dir/classes:$vent_cp"
javac -proc:none -cp "$vent_cp" -d "$check_dir/classes" tools/atmosphere-check/MovingAtmosphereCheck.java tools/atmosphere-check/VentRegionCheck.java tools/atmosphere-check/DetectorSubscriptionCheck.java tools/atmosphere-check/AirlockCheck.java tools/atmosphere-check/PipeSealCheck.java
java -cp "$vent_cp" passplease.advancedRocketry.atmosphere.VentRegionCheck
java -cp "$vent_cp" passplease.advancedRocketry.atmosphere.MovingAtmosphereCheck
java -cp "$vent_cp" passplease.advancedRocketry.atmosphere.DetectorSubscriptionCheck

java -cp "$vent_cp" passplease.advancedRocketry.atmosphere.AirlockCheck

java -cp "$vent_cp" passplease.advancedRocketry.atmosphere.PipeSealCheck
