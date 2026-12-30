"""检查指定依赖的实际 jar；这是元数据/JSON 检查，不会加载模组。"""
import collections
import json
from pathlib import Path
import tomllib
import zipfile

ROOT = Path(__file__).resolve().parents[2]
for mod in ("anvilcraft", "create", "mekanism"):
    path = ROOT / "build/plate-recipe-check/mods" / f"{mod}.jar"
    with zipfile.ZipFile(path) as jar:
        metadata = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode())
        print(f"\n{mod}: {metadata['mods'][0]['version']}")
        for dep in metadata.get("dependencies", {}).get(mod, []):
            if dep.get("type") == "required":
                print("requires", dep["modId"], dep.get("versionRange", ""))
        counts = collections.Counter()
        samples = {}
        for name in jar.namelist():
            if name.startswith("data/") and "/recipe/" in name and name.endswith(".json"):
                recipe = json.loads(jar.read(name))
                recipe_type = recipe.get("type", "<missing>")
                counts[recipe_type] += 1
                samples.setdefault(recipe_type, (name, recipe))
        for recipe_type in sorted(counts):
            if any(word in recipe_type for word in ("press", "rolling", "enrich")):
                print(recipe_type, counts[recipe_type], samples[recipe_type])
        print("advancedrocketry recipe types in bundled JSON:",
              sum(n for kind, n in counts.items() if kind.startswith("advancedrocketry:")))
