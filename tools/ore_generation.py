"""Build the registry, worldgen, models, loot, tags and optional disable packs."""
from collections import defaultdict
from pathlib import Path
import json, sys, zipfile

root = Path(__file__).resolve().parents[1]
res = root/'neoforge/src/main/resources'
base = res/'data/xpotato_core'
assets = res/'assets/xpotato_core'
ns = 'xpotato_core:'

def emit(path, content):
    if '--check' in sys.argv:
        assert path.read_text() == content, path
    else:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content)

def write(path, obj):
    emit(base/(str(path)+'.json'), json.dumps(obj, ensure_ascii=False, indent=2)+'\n')

mountains = ['#minecraft:is_mountain','minecraft:windswept_hills']
coast = ['#minecraft:is_beach','#minecraft:is_ocean','#minecraft:is_river']
igneous = mountains + [dict(id='#xpotato_core:volcanic', required=False)]
regions = dict(granite=mountains, metamorphic=mountains, crystal=mountains,
               hydrothermal=igneous, mafic=igneous, sediment=coast, placer=coast,
               carbonate=['#minecraft:is_beach','minecraft:desert','minecraft:plains'],
               evaporite=['#minecraft:is_badlands','minecraft:desert'], weathered=['#minecraft:is_jungle'])
write('tags/worldgen/biome/no_geology', {'values': []})
write('tags/worldgen/biome/volcanic', {'values': []})
tags = defaultdict(list)
lang = {}
for code in ['ja_jp','en_us']:
    old = json.loads((assets/f'lang/{code}.json').read_text())
    lang[code] = {k:v for k,v in old.items() if k.startswith('ore.')}
    assert len(lang[code]) == 2

def label(k, jp, en):
    lang['ja_jp'][k] = jp
    lang['en_us'][k] = en

def common(kind, group, key, ids):
    tags[f'c/tags/{kind}/{group}/{key}'].extend(ids)
    tags[f'c/tags/{kind}/{group}'].extend(ids)

loot = (root/'tools/ore_loot.json').read_text()
entries = []
weights = defaultdict(int)
rows = ['# 地下資源35種', '', '高度は配置の起点。規模は標準鉱脈の size 値で、採取数は地形と母岩によって変わる。広域欄は設定100%で100チャンクあたりの平均試行数。適地では広域のほかに同じ基準の2倍を試行する。', '',
        '山地は山岳と吹きさらしの丘、火山は追加用タグ xpotato_core:volcanic、水辺は海岸・海洋・河川を指す。広域はオーバーワールドのバイオームが対象。', '',
        '|資源|設定キー|系統|Y|規模|広域|適地|','|---|---|---|---:|---:|---:|---|']
for line in (root/'tools/minerals.txt').read_text().splitlines():
    key,jp,shape,color,family,low,high,vein,rate = line.split()
    ore = 'phosphate' if key=='phosphate_rock' else key
    lo,hi,size,weight = map(int,(low,high,vein,rate))
    assert -64 <= lo <= hi < 320 and 0 < size <= 64 and 0 < weight <= 100
    biomes = regions[family]
    offset = weights[family] % 100
    weights[family] += weight
    entries.append(f'        new Entry("{ore}", "{family}", {offset}, {weight})')
    area = {id(mountains):'山地', id(coast):'水辺', id(igneous):'山地・火山'}.get(id(biomes),
            dict(carbonate='海岸・砂漠・平原',evaporite='荒野・砂漠',weathered='ジャングル').get(family))
    rows.append(f'|{jp}|{ore}|{family}|{lo}〜{hi}|{size}|{weight}|{area}|')
    stone,deep,raw,storage = ore+'_ore','deepslate_'+ore+'_ore','raw_'+ore,'raw_'+ore+'_block'
    en = ore.replace('_',' ').title()
    name = jp.removesuffix('鉱石')
    label('item.xpotato_core.'+raw,name+'の原鉱','Raw '+en)
    label('block.xpotato_core.'+storage,name+'の原鉱ブロック','Block of Raw '+en)
    label('block.xpotato_core.'+stone,jp,en+' Ore')
    label('block.xpotato_core.'+deep,'深層'+jp,'Deepslate '+en+' Ore')
    for block in [stone,deep,storage]:
        model = ns+'block/'+block
        write(assets/'blockstates'/block,{'variants':{'':{'model':model}}})
        write(assets/'models/block'/block,{'parent':'minecraft:block/cube_all','textures':{'all':model}})
        write(assets/'models/item'/block,{'parent':model})
        for tag in ['mineable/pickaxe','needs_stone_tool']:
            tags['minecraft/tags/block/'+tag].append(ns+block)
    write(assets/'models/item'/raw,{'parent':'minecraft:item/generated','textures':{'layer0':ns+'item/'+raw}})
    for kind in ['block','item']:
        common(kind,'ores',ore,[ns+stone,ns+deep])
        common(kind,'storage_blocks',raw,[ns+storage])
    common('item','raw_materials',ore,[ns+raw])
    for block in [stone,deep]:
        write('loot_table/blocks/'+block,json.loads(loot.replace(ns+'tin_ore',ns+block).replace(ns+'raw_tin',ns+raw)))
    write('loot_table/blocks/'+storage,dict(type='minecraft:block',pools=[dict(rolls=1,
          entries=[dict(type='minecraft:item',name=ns+storage)],conditions=[dict(condition='minecraft:survives_explosion')])]))
    write('recipe/'+storage, dict(type='minecraft:crafting_shaped',pattern=['###']*3,
          key={'#':dict(item=ns+raw)},result=dict(id=ns+storage)))
    write('recipe/'+raw+'_from_block',dict(type='minecraft:crafting_shapeless',
          ingredients=[dict(item=ns+storage)], result=dict(id=ns+raw,count=9)))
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

assert len(entries)==35 and set(weights)==set(regions)
assert sum(weights.values())<=900 and max(weights.values())<=200, weights
for k,v in tags.items():
    assert len(v)==len(set(v))
    write(res/'data'/k,dict(replace=False,values=v))
for code,data in lang.items():
    write(assets/'lang'/code,data)
emit(root/'docs/minerals.md','\n'.join(rows)+'\n')
emit(res.parent/'java/dev/xpotato/mc/neoforge/MineralIndex.java','''package dev.xpotato.mc.neoforge;

// Generated from tools/minerals.txt by tools/ore_generation.py.
final class MineralIndex {
    record Entry(String id, String family, int offset, int weight) {}
    static final java.util.List<Entry> ALL = java.util.List.of(
'''+',\n'.join(entries)+''');
}
''')
print('Base attempts per 100 chunks:',sum(weights.values()),dict(weights))
