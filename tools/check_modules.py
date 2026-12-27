"""Check actual NeoForge descriptors and ownership in the assembled mod set."""
from pathlib import Path
import tomllib
from zipfile import ZipFile

modules = {
    "neoforge": ("xpotato_core", set()),
    "weather": ("principia_weather", {"xpotato_core"}),
    "artisans": ("xpotato_paper", {"xpotato_core", "principia_weather"}),
    "vitalis": ("principia_vitalis", {"xpotato_core", "principia_weather"}),
    "ferment": ("principia_ferment", {"xpotato_core", "principia_weather", "xpotato_paper"}),
    "cultivation": ("principia_cultivation", set()),
}
versions = {}
dependencies = {}
owners = {}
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
        assert d["versionRange"] == "[" + versions[d["modId"]] + "]", name
print("Verified mod dependencies", versions)
