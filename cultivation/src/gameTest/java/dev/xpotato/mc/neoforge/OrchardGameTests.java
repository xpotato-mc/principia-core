package dev.xpotato.mc.neoforge;

import com.mojang.authlib.GameProfile;
import dev.xpotato.mc.cultivation.CultivationMod;
import dev.xpotato.mc.cultivation.DwarfAppleTree;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class OrchardGameTests {
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void appleRegrowth(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(0,3,0));
        var tree=CultivationMod.APPLE_TREE.get().defaultBlockState();
        var key=ResourceLocation.parse("principia_cultivation:wild_apple");
        var wild=level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.CONFIGURED_FEATURE).get(key);
        var placed=level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.PLACED_FEATURE).get(key);
        h.assertTrue(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME)
                .get(net.minecraft.world.level.biome.Biomes.PLAINS).getGenerationSettings().hasFeature(placed),"wild apple in plains");
        level.setBlockAndUpdate(pos.below(),Blocks.GRASS_BLOCK.defaultBlockState());
        h.assertTrue(wild.place(level,level.getChunkSource().getGenerator(),level.getRandom(),pos)
                && level.getBlockState(pos).is(tree.getBlock()) && level.getBlockState(pos).getValue(DwarfAppleTree.AGE)==8,"wild bloom");
        level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
        var sapling=tree.getBlock().asItem();
        var result=level.getRecipeManager().byKey(ResourceLocation.parse("principia_cultivation:dwarf_apple_tree"))
                .orElseThrow().value().getResultItem(level.registryAccess());
        h.assertTrue(result.is(sapling) && result.getCount()==1,"grafting recipe");
        h.assertTrue(!(tree.getBlock() instanceof BonemealableBlock),"no bone meal");
        level.setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
        h.assertTrue(!tree.canSurvive(level,pos),"needs dirt");
        level.setBlockAndUpdate(pos.below(),Blocks.GRASS_BLOCK.defaultBlockState());
        h.assertTrue(tree.canSurvive(level,pos),"grass supports a tree");
        level.setBlockAndUpdate(pos.above(2),Blocks.GLOWSTONE.defaultBlockState());
        level.setBlockAndUpdate(pos.above(),Blocks.GLASS.defaultBlockState());
        level.setBlockAndUpdate(pos,tree);
        h.runAfterDelay(5,()->{
            tree.randomTick(level,pos,level.getRandom());
            h.assertTrue(level.getBlockState(pos)==tree,"no growth under obstruction");
            level.setBlockAndUpdate(pos.above(),Blocks.AIR.defaultBlockState());
            var player=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"OrchardTest"));
            player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+1.5);
            var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
            tree.useWithoutItem(level,player,hit);
            h.assertTrue(player.getInventory().countItem(Items.APPLE)==0,"early harvest");
            for (int start:new int[]{0,4}) {
                for (int i=start;i<12;i++) {
                    var state=level.getBlockState(pos);
                    h.assertTrue(state.getValue(DwarfAppleTree.AGE)==i && state.isRandomlyTicking(),"growth "+i);
                    state.randomTick(level,pos,level.getRandom());
                }
                var ripe=level.getBlockState(pos);
                h.assertTrue(ripe.getValue(DwarfAppleTree.AGE)==12 && !ripe.isRandomlyTicking(),"ripe");
                var drops=Block.getDrops(ripe,level,pos,null);
                h.assertTrue(drops.size()==1 && drops.getFirst().is(sapling)
                        && drops.getFirst().getCount()==1,"breaking gives only the sapling");
                ripe.useWithoutItem(level,player,hit);
                h.assertTrue(player.getInventory().countItem(Items.APPLE)==1,"one apple");
                h.assertTrue(level.getBlockState(pos).getValue(DwarfAppleTree.AGE)==4,"tree remains");
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                ripe.useWithoutItem(level,player,hit);
                h.assertTrue(player.getInventory().countItem(Items.APPLE)==0,"stale harvest ignored");
            }
            com.mojang.logging.LogUtils.getLogger().info("XP_ORCHARD_OK");
            h.succeed();
        });
    }
}
