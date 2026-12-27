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
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class OreGameTests {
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
