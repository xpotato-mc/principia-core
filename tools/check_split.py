"""Validate a staged build or the complete Core release asset set."""
from pathlib import Path
from zipfile import ZipFile
import hashlib
import sys
import tomllib

from check_jar import validate

props = dict(line.split('=', 1) for line in Path('gradle.properties').read_text().splitlines() if '=' in line)
meta = 'META-INF/neoforge.mods.toml'
prefix = 'dev/xpotato/mc/materials/'
release = len(sys.argv) > 1
if release:
    root, tag = Path(sys.argv[1]), sys.argv[2]
    assets = set(root.iterdir())
    if len(assets) == 1 and tag != 'v' + props['core_version'] and not any('material_lib' in ZipFile(path).read(meta).decode() for path in assets):
        validate(assets, tag=tag)
        sys.exit(0)
    core, = root.glob('principia-core-*.jar')
    weather, = root.glob('principia-weather-*.jar')
    lib, = root.glob('material-lib-neoforge-*.jar')
    fabric, = root.glob('material-lib-fabric-*.jar')
    if assets != {core, weather, lib, fabric}:
        raise ValueError('Unexpected release assets')
    validate([lib, fabric], 'material-lib')
    with ZipFile(lib) as neo, ZipFile(fabric) as fab:
        def classes(jar):
            return {n: jar.read(n) for n in jar.namelist() if n.endswith('.class')}
        if classes(neo) != classes(fab):
            raise ValueError('Different Material Lib classes')
else:
    core, = Path('neoforge/build/libs').glob('*.jar')
    weather, = Path('weather/build/libs').glob('*.jar')
    lib, = Path('vendor').glob('material-lib-neoforge-*.jar')
    tag = 'v' + props['core_version']
    validate([lib], 'material-lib', loader='neoforge')
validate([core], tag=tag)
validate([weather], 'principia-weather')
if not release or tag == 'v' + props['core_version']:
    if hashlib.sha256(lib.read_bytes()).hexdigest() != props['lib_sha256']:
        raise ValueError('Unexpected Material Lib binary')
with ZipFile(lib) as jar:
    lib_version = tomllib.loads(jar.read(meta).decode())['mods'][0]['version']
    for name in ('Catalog', 'ThermalProperties'):
        jar.getinfo(prefix + name + '.class')
for path, target, version in ((core, 'material_lib', lib_version), (weather, 'xpotato_core', tag[1:])):
    with ZipFile(path) as jar:
        if any(n.startswith(prefix) for n in jar.namelist()):
            raise ValueError(f'{path} bundles Material Lib')
        data = tomllib.loads(jar.read(meta).decode())
        deps = data['dependencies'][data['mods'][0]['modId']]
        dep, = [d for d in deps if d['modId'] == target]
        if (dep['type'], dep['side'], dep['versionRange']) != ('required', 'BOTH', f'[{version}]'):
            raise ValueError(f'Incorrect dependency on {target}')
print('Verified Weather -> Core -> Material Lib', tag, lib_version)
