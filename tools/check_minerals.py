"""Check packaged IDs, textures, models, storage recipes and worldgen."""
from pathlib import Path
from zipfile import ZipFile
import json, struct

jar, = Path('neoforge/build/libs').glob('principia-core-*.jar')
assets = 'assets/xpotato_core/'
data = 'data/xpotato_core/'
ns = 'xpotato_core:'
images = set()
with ZipFile(jar) as z:
    def read(path):
        return json.loads(z.read(path+'.json'))
    translations = [read(assets+'lang/'+lang) for lang in ('ja_jp','en_us')]
    for line in Path('tools/minerals.txt').read_text().splitlines():
        ore = line.split()[0].replace('phosphate_rock','phosphate')
        raw = 'raw_'+ore
        storage = raw+'_block'
        for name in (ore+'_ore','deepslate_'+ore+'_ore',raw,storage):
            kind = 'item' if name==raw else 'block'
            prefix = kind+'/'+name
            png = z.read(assets+'textures/'+prefix+'.png')
            assert struct.unpack('>II',png[16:24])==(16,16)
            images.add(png)
            assert all(lang[kind+'.xpotato_core.'+name] for lang in translations)
            model = read(assets+'models/item/'+name)
            if kind=='block':
                assert read(assets+'blockstates/'+name)['variants']['']['model']==model['parent']==ns+prefix
                assert read(assets+'models/'+prefix)['textures']['all']==ns+prefix
                read(data+'loot_table/blocks/'+name)
            else:
                assert model['textures']['layer0']==ns+prefix
        pack = read(data+'recipe/'+storage)
        unpack = read(data+'recipe/'+raw+'_from_block')
        assert pack['pattern']==['###']*3 and pack['key']['#']==dict(item=ns+raw)
        assert pack['result']==dict(id=ns+storage) and unpack['ingredients']==[dict(item=ns+storage)]
        assert unpack['result']==dict(id=ns+raw,count=9)
        tags = set(read("data/c/tags/block/ores/"+ore)["values"])
        assert tags=={ns+ore+"_ore",ns+"deepslate_"+ore+"_ore"}
        if ore in ("zinc","lead","potash","saltpeter","sphalerite","galena"):
            assert read("data/c/tags/item/raw_materials/"+ore)["values"]==[ns+raw]
        for zone in ['_base','_regional']:
            cfg = read(data+'worldgen/placed_feature/'+ore+zone)
            assert cfg['feature']==ns+ore and cfg['placement'][0]['resource']==ore
    assert len(images)==168
print('Checked 168 distinct mineral sprites and models, 84 recipes and 84 placements')
