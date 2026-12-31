"""Check actual NeoForge descriptors and ownership in the assembled mod set."""
from pathlib import Path
import tomllib
import hashlib
from zipfile import ZipFile

modules = {
    "neoforge": ("xpotato_core", {"material_lib"}),
    "weather": ("principia_weather", {"xpotato_core"}),
    "artisans": ("xpotato_paper", {"xpotato_core", "principia_weather"}),
    "vitalis": ("principia_vitalis", {"xpotato_core", "principia_weather"}),
    "ferment": ("principia_ferment", {"xpotato_core", "principia_weather", "xpotato_paper"}),
    "cultivation": ("principia_cultivation", set()),
}
versions = {}
dependencies = {}
props = dict(row.split("=", 1) for row in Path("gradle.properties").read_text().splitlines() if "=" in row)
lib = Path(".gradle/material-lib") / f"material-lib-neoforge-{props['minecraft_version']}-{props['lib_version']}.jar"
assert hashlib.sha256(lib.read_bytes()).hexdigest() == props["lib_sha256"], lib
with ZipFile(lib) as archive:
    info = tomllib.loads(archive.read("META-INF/neoforge.mods.toml").decode())
    mod, = info["mods"]
    assert mod["modId"] == "material_lib" and mod["version"] == props["lib_version"]
    versions["material_lib"] = mod["version"]
    core_rule, = [d for d in info["dependencies"]["material_lib"] if d["modId"] == "xpotato_core"]
    assert core_rule["type"] == "incompatible" and core_rule["versionRange"] == "(,0.1.13)"
    owners = {path: "material_lib" for path in archive.namelist() if path.endswith(".class")}
    assert "dev/xpotato/mc/materials/Catalog.class" in owners
for folder, (name, expected) in modules.items():
    jar, = Path(folder, "build/libs").glob("principia-*.jar")
    with ZipFile(jar) as archive:
        info = tomllib.loads(archive.read("META-INF/neoforge.mods.toml").decode())
        mod, = info["mods"]
        assert mod["modId"] == name and "$" not in mod["version"], name
        versions[name] = mod["version"]
        deps = [d for d in info["dependencies"][name] if d["modId"] not in {"minecraft", "neoforge"}]
        assert {d["modId"] for d in deps} == expected and len(deps) == len(expected), name
        dependencies[name] = deps
        for path in archive.namelist():
            if path.endswith(".class"):
                assert path not in owners, (path, owners.get(path), name)
                owners[path] = name

for name, deps in dependencies.items():
    for d in deps:
        assert d["type"] == "required" and d["side"] == "BOTH" and d["ordering"] == "AFTER", name
        ranges = {"xpotato_core": "[0.1.13,0.2.0)", "principia_weather": "[0.1.6,0.2.0)",
                  "material_lib": "[0.2.0,0.4.0)"}
        required = ranges.get(d["modId"], "[" + versions[d["modId"]] + "]")
        assert d["versionRange"] == required, (name, d, required)

import json
fabric, = Path("fabric/build/libs").glob("principia-core-fabric-*.jar")
with ZipFile(fabric) as archive:
    assert json.loads(archive.read("fabric.mod.json"))["depends"]["material_lib"] == ">=0.2.0 <0.4.0"
print("Verified mod dependencies", versions)
