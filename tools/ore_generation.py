"""Generate the pilot data and optional per-resource opt-out packs."""
from pathlib import Path
import json, sys, zipfile

root = Path(__file__).resolve().parents[1]
base = root / 'neoforge/src/main/resources/data/xpotato_core'
def write(path, obj):
    path = base / (path + '.json')
    content = json.dumps(obj, ensure_ascii=False, indent=2) + '\n'
    if '--check' in sys.argv:
        assert path.read_text() == content, path
    else:
        path.parent.mkdir(parents=True,exist_ok=True)
        path.write_text(content)

write('tags/worldgen/biome/no_geology', {'values': []})
profiles = {'lead':(-48,48,5,['#minecraft:is_mountain','minecraft:windswept_hills']),
            'tin':(-16,96,6,['#minecraft:is_mountain','minecraft:windswept_hills']),
            'phosphate':(24,80,7,['#minecraft:is_beach','#minecraft:is_ocean','#minecraft:is_river'])}
for ore,(lo,hi,size,biomes) in profiles.items():
    targets = [{'target':{'predicate_type':'minecraft:tag_match','tag':'minecraft:'+rock+'_ore_replaceables'},
                'state':{'Name':'xpotato_core:'+prefix+ore+'_ore'}}
               for rock,prefix in [('stone',''),('deepslate','deepslate_')]]
    write('worldgen/configured_feature/'+ore, {'type':'minecraft:ore','config':{
          'size':size,'discard_chance_on_air_exposure':0.0,'targets':targets}})
    for zone,count in [('base',1),('regional',2)]:
        key = ore+'_'+zone
        write('tags/worldgen/biome/'+key,{'values':['#minecraft:is_overworld'] if zone=='base' else biomes,
              'remove':['#xpotato_core:no_geology']})
        write('worldgen/placed_feature/'+key,{'feature':'xpotato_core:'+ore,'placement':[
              {'type':'xpotato_core:ore_attempts','resource':ore,'count':count},{'type':'minecraft:in_square'},
              {'type':'minecraft:height_range','height':{'type':'minecraft:uniform',
              'min_inclusive':{'absolute':lo},'max_inclusive':{'absolute':hi}}},{'type':'minecraft:biome'}]})
        write('neoforge/biome_modifier/'+key,{'type':'neoforge:add_features','biomes':'#xpotato_core:'+key,
              'features':'xpotato_core:'+key,'step':'underground_ores'})
    if '--packs' in sys.argv:
        out = root/'build/geology'
        out.mkdir(parents=True,exist_ok=True)
        with zipfile.ZipFile(out/('disable-core-'+ore+'.zip'),'w') as pack:
            pack.writestr('pack.mcmeta',json.dumps({'pack':{'pack_format':48,'description':'Disable Core '+ore+' generation'}}))
            for zone in ['base','regional']:
                pack.writestr('data/xpotato_core/neoforge/biome_modifier/'+ore+'_'+zone+'.json',
                              '{"type":"neoforge:none"}')
