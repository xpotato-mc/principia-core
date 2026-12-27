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
               polymetal=igneous, sulfide=igneous, hydrothermal=igneous, mafic=igneous, sediment=coast, placer=coast,
               carbonate=['#minecraft:is_beach','minecraft:desert','minecraft:plains'],
               evaporite=['#minecraft:is_badlands','minecraft:desert'], weathered=['#minecraft:is_jungle'])
write('tags/worldgen/biome/no_geology', {'values': []})
write('tags/worldgen/biome/volcanic', {'values': []})
tags = defaultdict(list)
lang = {}
for code in ['ja_jp','en_us']:
    old = json.loads((assets/f'lang/{code}.json').read_text())
    lang[code] = {k:v for k,v in old.items() if not k.startswith(('block.xpotato_core.', 'item.xpotato_core.')) or not (k.endswith(('_ore','_block')) or k.startswith('item.xpotato_core.raw_'))}
    assert 'ore.xpotato_core.zero' in lang[code]

def label(k, jp, en):
    lang['ja_jp'][k] = jp
    lang['en_us'][k] = en

def common(kind, group, key, ids):
    tags[f'c/tags/{kind}/{group}/{key}'].extend(ids)
    tags[f'c/tags/{kind}/{group}'].extend(ids)

loot = (root/'tools/ore_loot.json').read_text()
entries = []
weights = defaultdict(int)
forms = dict(granite='VEIN',hydrothermal='VEIN',metamorphic='LENS',mafic='LENS',
             crystal='POCKET',sediment='BED',carbonate='BED',evaporite='BED',
             placer='BAR',weathered='CAP',polymetal='RIM',sulfide='RIM')
names = dict(VEIN='脈状',LENS='レンズ状',POCKET='結晶塊',BED='層状',BAR='砂鉱帯',
             CAP='風化帯',RIM='周縁',STOCK='鉱染状')
rows = ['# 地下資源42種', '', '高度は鉱体中心の範囲（砂鉱帯・風化帯は配置点の範囲）。規模は標準配置の size または独自鉱体の候補点数で、採取数は地形と母岩によって変わる。広域欄は設定100%で100チャンクあたりの平均試行数。適地では広域のほかに同じ基準の2倍を試行する。', '',
        '山地は山岳と吹きさらしの丘、火山は追加用タグ xpotato_core:volcanic、水辺は海岸・海洋・河川を指す。広域はオーバーワールドのバイオームが対象。', '',
        '|資源|設定キー|系統|形状|Y|規模|広域|適地|','|---|---|---|---|---:|---:|---:|---|']
for line in (root/'tools/minerals.txt').read_text().splitlines():
    key,jp,shape,color,family,low,high,vein,rate = line.split()
    ore = 'phosphate' if key=='phosphate_rock' else key
    lo,hi,size,weight = map(int,(low,high,vein,rate))
    assert -64 <= lo <= hi < 320 and 0 < size <= 64 and 0 < weight <= 100
    biomes = regions[family]
    offset = weights[family] % 100
    form = dict(sphalerite='STOCK',uranium='LENS',chalcopyrite='STOCK',molybdenum='STOCK').get(ore,forms[family])
    regular = ore in {'zinc','lead'}
    if family=='polymetal':
        assert (lo,hi,weight)==(-32,52,5)
        offset = 0
    if family=='sulfide':
        assert (lo,hi,weight)==(-36,64,6)
        offset = 0
    weights[family] += weight
    entries.append(f'        new Entry("{ore}", "{family}", {offset}, {weight}, {lo}, {hi}, {size}, Form.{form})')
    area = {id(mountains):'山地', id(coast):'水辺', id(igneous):'山地・火山'}.get(id(biomes),
            dict(carbonate='海岸・砂漠・平原',evaporite='荒野・砂漠',weathered='ジャングル').get(family))
    rows.append(f'|{jp}|{ore}|{family}|{names[form] if not regular else "標準"}|{lo}〜{hi}|{size}|{weight}|{area}|')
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
    if form=='BAR':
        for rock in ['gravel','sand','red_sand']:
            targets.append(dict(target=dict(predicate_type='minecraft:block_match',block='minecraft:'+rock),
                                state=dict(Name=ns+stone)))
    write('worldgen/configured_feature/'+ore, {'type':'minecraft:ore' if regular else 'xpotato_core:deposit','config':{
          'size':size,'discard_chance_on_air_exposure':0.0,'targets':targets}})
    for zone,count in [('base',1),('regional',2)]:
        key = ore+'_'+zone
        write('tags/worldgen/biome/'+key,{'values':['#minecraft:is_overworld'] if zone=='base' else biomes,
              'remove':['#xpotato_core:no_geology']})
        first = dict(type=ns+'ore_attempts',resource=ore,count=count)
        steps = [first]
        if regular:
            steps.extend([{'type':'minecraft:in_square'},
                          {'type':'minecraft:height_range','height':{'type':'minecraft:uniform',
                           'min_inclusive':{'absolute':lo},'max_inclusive':{'absolute':hi}}}])
        else:
            first['shaped'] = True
        steps.append(dict(type='minecraft:biome'))
        write('worldgen/placed_feature/'+key,dict(feature=ns+ore,placement=steps))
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

assert len(entries)==42 and set(weights)==set(regions)
assert sum(weights.values())<=918 and max(weights.values())<=200, weights
for k,v in tags.items():
    assert len(v)==len(set(v))
    write(res/'data'/k,dict(replace=False,values=v))
for code,data in lang.items():
    write(assets/'lang'/code,data)
emit(root/'docs/minerals.md','\n'.join(rows)+'\n')
emit(res.parent/'java/dev/xpotato/mc/neoforge/MineralIndex.java','''package dev.xpotato.mc.neoforge;

// Generated from tools/minerals.txt by tools/ore_generation.py.
final class MineralIndex {
    enum Form { VEIN, LENS, POCKET, BED, BAR, CAP, RIM, STOCK }
    record Entry(String id, String family, int offset, int weight, int low, int high, int size, Form form) {}
    static final java.util.List<Entry> ALL = java.util.List.of(
'''+',\n'.join(entries)+''');
}
''')
print('Base attempts per 100 chunks:',sum(weights.values()),dict(weights))
