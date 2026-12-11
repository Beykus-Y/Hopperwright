import json
import sys
import zipfile

with zipfile.ZipFile(sys.argv[1]) as jar:
    names = set(jar.namelist())
    meta = json.loads(jar.read("fabric.mod.json"))
    assert meta["id"] == "hopperwright" and meta["depends"]["minecraft"] == "26.4"
    assert "${" not in meta["version"]
    assert meta["license"] == "MIT"
    for path in (
        "LICENSE", meta["icon"], "assets/hopperwright/lang/en_us.json",
        "assets/hopperwright/lang/ru_ru.json",
        "data/hopperwright/recipe/automatic_stonecutter.json",
        "data/hopperwright/loot_table/blocks/automatic_stonecutter.json",
        "io/github/beykusy/hopperwright/Hopperwright.class",
    ):
        assert path in names, f"missing {path}"
    assert not any(n.startswith(("net/minecraft/", "com/mojang/")) or "GameTests" in n for n in names)
print("JAR metadata, original assets, recipe, license and production classes verified")
