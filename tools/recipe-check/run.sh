#!/usr/bin/env bash
# 通过 dev --in java 'cd /workdir/code/AdvancedRocket && bash tools/recipe-check/run.sh' 运行。
set -euo pipefail
cd "$(dirname "$0")/../.."
neo_version=$(sed -n 's/^neo_version=//p' gradle.properties)
: "${neo_version:?Missing neo_version in gradle.properties}"
game_jar=.gradle/repositories/ng_dummy_ng/net/neoforged/neoforge/${neo_version}/neoforge-${neo_version}.jar
test -f "$game_jar"
test -d /data/java/neoforge/libraries
mkdir -p build/plate-recipe-check/classes build/plate-recipe-check/empty
recipe_cp="$game_jar:build/plate-recipe-check/classes:build/lightwood-check/deps/*:build/plate-recipe-check/deps/*"
while IFS= read -r dependency; do
    recipe_cp="$recipe_cp:$dependency"
done < <(find /data/java/neoforge/libraries -name '*.jar')
javac -proc:none -implicit:none -sourcepath build/plate-recipe-check/empty \
    -cp "$recipe_cp" -d build/plate-recipe-check/classes \
    src/main/java/passplease/advancedRocketry/api/Constants.java \
    src/main/java/passplease/advancedRocketry/recipe/RecipeRegister.java \
    src/main/java/passplease/advancedRocketry/recipe/PlatePressRecipe.java \
    tools/recipe-check/PlatePressRecipeCheck.java \
    tools/recipe-check/PlatePressRecipeProviderCheck.java
java -cp "$recipe_cp" PlatePressRecipeCheck
java -cp "$recipe_cp" PlatePressRecipeProviderCheck
