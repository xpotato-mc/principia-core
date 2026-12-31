package dev.xpotato.mc.neoforge;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class OreGameTests {
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void hostRocks(GameTestHelper h) {
        var strata=ResourceLocation.parse("strata:continents");
        var tuff=Blocks.TUFF.defaultBlockState();
        var granite=Blocks.GRANITE.defaultBlockState();
        var lower=Blocks.ANDESITE.defaultBlockState();
        h.assertTrue(OreAttempts.contact(strata,"sulfide",-18,32,true,tuff,lower)==-25
                && OreAttempts.contact(strata,"polymetal",151,-3,false,granite,lower)==137,"contacts");
        h.assertTrue(OreAttempts.contact(null,"sulfide",-18,32,true,tuff,lower)==32
                && OreAttempts.contact(strata,"sulfide",-18,32,false,tuff,lower)==32
                && OreAttempts.contact(strata,"sulfide",24,32,true,tuff,lower)==32
                && OreAttempts.contact(strata,"sulfide",-18,32,true,tuff,granite)==32
                && OreAttempts.contact(strata,"polymetal",151,32,true,granite,lower)==32
                && OreAttempts.contact(strata,"hydrothermal",-18,32,true,tuff,lower)==32,"contact isolation");
        for(var obstacle:java.util.List.of(Blocks.WATER,Blocks.AIR,Blocks.IRON_ORE,Blocks.OAK_PLANKS)) {
            h.assertTrue(OreAttempts.destination(false,true,obstacle.defaultBlockState(),22,90)==Integer.MIN_VALUE
                    && OreAttempts.destination(true,false,obstacle.defaultBlockState(),22,90)==22
                    && OreAttempts.destination(true,true,obstacle.defaultBlockState(),22,90)==22,"blocked horizon "+obstacle);
        }
        int[] uniqueBefore=new int[3],uniqueAfter=new int[3];
        int[] before=new int[3],after=new int[3],rich=new int[3],lean=new int[3];
        for(int sx=-4;sx<4;sx++) for(int sz=-4;sz<4;sz++) {
            int lanes=0;
            for(int i=0;i<8;i++) for(int j=0;j<8;j++) if(DepositPattern.rich(42L,8*sx+i,8*sz+j)) lanes++;
            h.assertTrue(lanes==16,"lane area");
        }
        for(var e:MineralIndex.ALL) if(OreAttempts.regional(e.id())) {
            var host=ResourceLocation.parse("strata:"+switch(e.id()) {
                case "dolomite","limestone" -> "bedded_limestone";
                case "sulfur","cinnabar","fluorite" -> "volcanic_breccia";
                default -> "skarn";
            });
            for(int n=0;n<3;n++) {
                int index=n,rate=n*100;
                for(int x=-32;x<32;x++) for(int z=-32;z<32;z++) {
                    var original=new java.util.HashSet<Long>();
                    var relocated=new java.util.HashSet<Long>();
                    boolean hot=DepositPattern.rich(42L,x,z);
                    DepositPattern.regional(e,42L,x,z,1,rate,true,(a,y,b,normal,local)->{
                        if(normal) { before[index]++; original.add(BlockPos.asLong(a,y,b)); }
                        if(!local) return;
                        int target=OreAttempts.horizon(e.id(),host,101,y);
                        h.assertTrue(target>=84 && target<=94,"horizon bounds");
                        relocated.add(BlockPos.asLong(a,target,b));
                        after[index]++;
                        if(hot) rich[index]++; else lean[index]++;
                    });
                    uniqueBefore[index]+=original.size();
                    uniqueAfter[index]+=relocated.size();
                }
            }
        }
        for(int i=1;i<3;i++) h.assertTrue(Math.abs(uniqueAfter[i]-uniqueBefore[i])<uniqueBefore[i]*.10,"unique yield");
        com.mojang.logging.LogUtils.getLogger().info("GEO_COMPARE uniqueBefore={} uniqueAfter={}",
                java.util.Arrays.toString(uniqueBefore),java.util.Arrays.toString(uniqueAfter));
        h.assertTrue(before[0]==0 && after[0]==0 && after[2]>after[1],"disabled and scaled rates");
        for(int i=1;i<3;i++) h.assertTrue(Math.abs(after[i]-before[i])<before[i]*.10 && rich[i]>lean[i],"regional mean and contrast");
        com.mojang.logging.LogUtils.getLogger().info("GEO_COMPARE before={} after={} rich={} lean={}",
                java.util.Arrays.toString(before),java.util.Arrays.toString(after),java.util.Arrays.toString(rich),java.util.Arrays.toString(lean));
        h.assertTrue(OreAttempts.horizon("sulfur",ResourceLocation.parse("other:volcanic_breccia"),101,0)==0
                && OreAttempts.horizon("tungsten",ResourceLocation.parse("strata:skarn"),101,1)==86
                && OreAttempts.horizon("limestone",ResourceLocation.parse("strata:bedded_limestone"),101,1)==92
                && OreAttempts.horizon("sulfur",ResourceLocation.parse("strata:volcanic_breccia"),101,1)==93,"host selection");
        var bar=MineralIndex.Form.BAR;
        h.assertTrue(OreAttempts.followsWater(bar,strata,-40,true)
                && OreAttempts.followsWater(bar,strata,90,true),"submerged placers");
        h.assertTrue(!OreAttempts.followsWater(bar,strata,90,false)
                && !OreAttempts.followsWater(bar,strata,-55,true)
                && !OreAttempts.followsWater(bar,strata,105,true)
                && !OreAttempts.followsWater(MineralIndex.Form.CAP,strata,90,true)
                && !OreAttempts.followsWater(bar,ResourceLocation.parse("minecraft:noise"),90,true)
                && !OreAttempts.followsWater(bar,null,90,true),"placer isolation");
        var world=h.getLevel();
        var pos=h.absolutePos(new BlockPos(0,1,0));
        var old=world.getBlockState(pos);
        var registry=world.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        var random=net.minecraft.util.RandomSource.create(42L);
        try {
            for (var resource:Ores.ALL) {
                var name=resource.id();
                var f=registry.get(ResourceLocation.parse("xpotato_core:"+name));
                if (name.equals("zinc") || name.equals("lead")) {
                    h.assertTrue(f.feature()==net.minecraft.world.level.levelgen.feature.Feature.ORE,"keep standard "+name);
                    continue;
                }
                for (var host:java.util.List.of(Blocks.STONE,Blocks.DEEPSLATE,Blocks.IRON_ORE,Blocks.COPPER_ORE,
                        Blocks.DEEPSLATE_IRON_ORE,Blocks.DEEPSLATE_COPPER_ORE,Blocks.OAK_PLANKS)) {
                    world.setBlock(pos,host.defaultBlockState(),2);
                    f.place(world,world.getChunkSource().getGenerator(),random,pos);
                    var expected=host==Blocks.STONE ? resource.stone().get()
                            : host==Blocks.DEEPSLATE ? resource.deep().get() : host;
                    h.assertTrue(world.getBlockState(pos).is(expected),"host "+host+" for "+name);
                }
            }
        } finally {
            world.setBlock(pos,old,2);
        }
        com.mojang.logging.LogUtils.getLogger().info("XP_DEPOSIT_OK");
        h.succeed();
    }

    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void pilotOres(GameTestHelper h) {
        var world=h.getLevel();
        var registry=world.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        for (String id : java.util.List.of("tin_base","tin_regional","lead_base","lead_regional","phosphate_base","phosphate_regional")) {
            var key=ResourceLocation.parse("xpotato_core:"+id);
            var feature=registry.get(key);
            h.assertTrue(feature!=null,"placed feature "+id);
            var biomes=world.registryAccess().registryOrThrow(Registries.BIOME);
            var hills=biomes.get(net.minecraft.world.level.biome.Biomes.WINDSWEPT_HILLS);
            var coast=biomes.get(net.minecraft.world.level.biome.Biomes.BEACH);
            if (id.startsWith("phosphate_") && System.getenv("PRINCIPIA_TEST_ZERO")!=null) {
                h.assertTrue(OreOverlap.percent("phosphate").getAsInt()==0
                        && !hills.getGenerationSettings().hasFeature(feature)
                        && !coast.getGenerationSettings().hasFeature(feature),"disabled "+id);
                continue;
            }
            h.assertTrue(hills.getGenerationSettings().hasFeature(feature)!=id.equals("phosphate_regional"),"hill "+id);
            h.assertTrue(coast.getGenerationSettings().hasFeature(feature)!=java.util.Set.of("tin_regional","lead_regional").contains(id),"coast "+id);
        }
        var pos=h.absolutePos(new BlockPos(0,1,0));
        var tool=new ItemStack(Items.STONE_PICKAXE);
        var silk=new ItemStack(Items.DIAMOND_PICKAXE);
        silk.enchant(world.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.SILK_TOUCH),1);
        for(var resource:Ores.ALL) {
            String name=resource.id();
            for (String zone:java.util.List.of("_base","_regional")) {
                var feature=registry.get(ResourceLocation.parse("xpotato_core:"+name+zone));
                h.assertTrue(feature!=null && feature.placement().getFirst() instanceof OreAttempts rate
                        && rate.resource.equals(name),"placement "+name+zone);
                boolean enabled=OreOverlap.percent(name).getAsInt()>0;
                boolean present=world.registryAccess().registryOrThrow(Registries.BIOME).stream()
                        .anyMatch(b -> b.getGenerationSettings().hasFeature(feature));
                h.assertTrue(present==enabled,"biomes "+name+zone);
            }
            var stored=resource.storage().get();
            for (var item : java.util.List.of(stored.asItem(), resource.stone().get().asItem(),
                    resource.deep().get().asItem(), resource.raw().get())) {
                var itemKey = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
                var description = dev.xpotato.mc.domain.Binding.describe(itemKey, StackBinding.resolve(new ItemStack(item)));
                h.assertTrue(description.contains("ore grade unknown") && description.contains("kg/m3"),
                        "missing mineral example for " + itemKey);
            }
            var drops=Block.getDrops(stored.defaultBlockState(),world,pos,null,null,tool);
            h.assertTrue(drops.size()==1 && drops.getFirst().is(stored.asItem()) && tool.isCorrectToolForDrops(stored.defaultBlockState()),"storage "+name);
            for(var block:java.util.List.of(resource.stone().get(),resource.deep().get())) {
                var state=block.defaultBlockState();
                h.assertTrue(state.is(TagKey.create(Registries.BLOCK,ResourceLocation.parse("c:ores")))
                        && tool.isCorrectToolForDrops(state) && !new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state),"ore tags");
                var normal=Block.getDrops(state,world,pos,null,null,tool);
                var intact=Block.getDrops(state,world,pos,null,null,silk);
                h.assertTrue(normal.size()==1 && normal.getFirst().is(resource.raw().get())
                        && normal.getFirst().getCount()==1 && intact.size()==1 && intact.getFirst().is(block.asItem()),"ore drops");
            }
        }
        com.mojang.logging.LogUtils.getLogger().info("XP_ORE_OK");
        h.succeed();
    }
}
