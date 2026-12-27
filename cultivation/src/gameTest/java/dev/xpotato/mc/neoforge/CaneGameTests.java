package dev.xpotato.mc.neoforge;

import dev.xpotato.mc.cultivation.Crop;
import dev.xpotato.mc.cultivation.RicePlant;
import dev.xpotato.mc.cultivation.PaddySoil;
import dev.xpotato.mc.paper.PaperMod;
import dev.xpotato.mc.cultivation.CultivationMod;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.BonemealableBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class CaneGameTests {
    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
    public static void xpotatoCane(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(0, 2, 0));
        var soil = pos.below();
        var cutting = CultivationMod.CUTTING.get().defaultBlockState();
        var recipe = level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(
                CultivationMod.ID, "cane_cutting")).orElseThrow().value();
        var output = recipe.getResultItem(level.registryAccess());
        h.assertTrue(recipe instanceof StonecutterRecipe saw &&
                saw.matches(new SingleRecipeInput(new ItemStack(Items.SUGAR_CANE)), level)
                && output.is(cutting.getBlock().asItem()) && output.getCount() == Crop.cuttingsFromCane(1), "cutting recipe");
        h.assertTrue(!(cutting.getBlock() instanceof BonemealableBlock), "no vanilla bone meal shortcut");
        level.setBlockAndUpdate(soil, Blocks.SUGAR_CANE.defaultBlockState());
        h.assertTrue(!cutting.canSurvive(level, pos), "no planting on cane");
        level.setBlockAndUpdate(soil, Blocks.SAND.defaultBlockState());
        h.assertTrue(!cutting.canSurvive(level, pos), "dry sand");
        level.setBlockAndUpdate(soil.east(), Blocks.WATER.defaultBlockState());
        h.assertTrue(cutting.canSurvive(level, pos), "wet sand");
        level.setBlockAndUpdate(pos, cutting);
        for (int i = 0; i < 16; i++) {
            var state = level.getBlockState(pos);
            h.assertTrue(state.is(cutting.getBlock()) && state.isRandomlyTicking(), "cutting step " + i);
            h.assertTrue((state.getShape(level, pos).max(net.minecraft.core.Direction.Axis.Y) > 0.5) == (i >= 8),
                    "shoot appears after eight growth ticks");
            var drops = Block.getDrops(state, level, pos, null);
            h.assertTrue(drops.size() == 1 && drops.getFirst().is(cutting.getBlock().asItem())
                    && drops.getFirst().getCount() == 1, "only one cutting before maturity");
            state.randomTick(level, pos, level.getRandom());
        }
        cutting.randomTick(level, pos, level.getRandom());
        var mature = level.getBlockState(pos);
        h.assertTrue(mature.is(Blocks.SUGAR_CANE) && mature.getValue(SugarCaneBlock.AGE) == 0,
                "single conversion to vanilla cane");
        com.mojang.logging.LogUtils.getLogger().info("XP_CANE_OK");
        h.succeed();
    }

    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void riceAndMill(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(0,4,0));
        var bed=pos.below();
        var water=bed.east();
        var plant=CultivationMod.PADDY.get().defaultBlockState();
        var grain=plant.getBlock().asItem();
        h.assertTrue(!(plant.getBlock() instanceof BonemealableBlock),"no bone meal shortcut");
        level.setBlockAndUpdate(bed,Blocks.DIRT.defaultBlockState());
        h.assertTrue(!plant.canSurvive(level,pos),"requires paddy soil");
        level.setBlockAndUpdate(bed,CultivationMod.FIELD.get().defaultBlockState());
        for (var side:net.minecraft.core.Direction.Plane.HORIZONTAL)
            level.setBlockAndUpdate(bed.relative(side),Blocks.STONE.defaultBlockState());
        h.assertTrue(RicePlant.site(level,pos)==Crop.Site.DRY_PADDY,"unirrigated");
        level.setBlockAndUpdate(water,Blocks.WATER.defaultBlockState());
        h.assertTrue(RicePlant.site(level,pos)==Crop.Site.WET_PADDY,"irrigated");
        level.setBlockAndUpdate(pos,plant);
        level.setBlockAndUpdate(pos.above(),Blocks.GLOWSTONE.defaultBlockState());
        h.runAfterDelay(4,()->{
            // randomTick is also enabled in the test world. Start from a known state.
            level.setBlockAndUpdate(pos,plant);
            for (int step=0;step<=12;step++) {
                var state=level.getBlockState(pos);
                h.assertTrue(state.getValue(RicePlant.AGE)==step && state.isRandomlyTicking()==(step<12),"age "+step);
                var drops=Block.getDrops(state,level,pos,null);
                h.assertTrue(drops.size()==1 && drops.getFirst().is(grain)
                        && drops.getFirst().getCount()==(step<12?1:3),"harvest "+step);
                if (step==6) {
                    level.setBlockAndUpdate(water,Blocks.STONE.defaultBlockState());
                    state.randomTick(level,pos,level.getRandom());
                    h.assertTrue(level.getBlockState(pos)==state,"dry preserves progress");
                    level.setBlockAndUpdate(water,Blocks.WATER.defaultBlockState());
                }
                state.randomTick(level,pos,level.getRandom());
            }
            plant.randomTick(level,pos,level.getRandom());
            h.assertTrue(level.getBlockState(pos).getValue(RicePlant.AGE)==12,"stale tick");
            var mill=PaperMod.MILL.get().defaultBlockState();
            level.setBlockAndUpdate(pos,mill);
            var player=new net.neoforged.neoforge.common.util.FakePlayer(level,
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"RiceTest"));
            player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+1.5);
            var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
            var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),
                    net.minecraft.core.Direction.UP,pos,false);
            for (var stack:java.util.List.of(new ItemStack(grain,2),new ItemStack(Items.WHEAT,3),
                    new ItemStack(grain,3))) {
                player.setItemInHand(hand,stack);
                mill.useItemOn(stack,level,player,hand,hit);
                if (!stack.isEmpty()) h.assertTrue(stack.getCount()==(stack.is(grain)?2:3),"invalid inputs stay");
            }
            var inventory=player.getInventory();
            h.assertTrue(inventory.countItem(PaperMod.WHITE_RICE.get())==2
                    && inventory.countItem(PaperMod.BRAN.get())==1 && inventory.countItem(grain)==0,"milling balance");
            // Use the already lit and irrigated fixture for a second planting.
            level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
            var compost=new ItemStack(CultivationMod.COMPOST.get(),3);
            player.setItemInHand(hand,compost);
            var soil=level.getBlockState(bed);
            var bedHit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(bed),
                    net.minecraft.core.Direction.UP,bed,false);
            h.assertTrue(!soil.getValue(PaddySoil.COMPOSTED) && !(soil.getBlock() instanceof BonemealableBlock),
                    "ordinary soil");
            soil.useItemOn(compost,level,player,hand,bedHit);
            var enriched=level.getBlockState(bed);
            h.assertTrue(enriched.getValue(PaddySoil.COMPOSTED) && compost.getCount()==2,"one dose");
            enriched.useItemOn(compost,level,player,hand,bedHit);
            soil.useItemOn(compost,level,player,hand,bedHit);
            h.assertTrue(compost.getCount()==2,"no stacking or stale application");
            level.setBlockAndUpdate(pos,plant);
            level.setBlockAndUpdate(water,Blocks.STONE.defaultBlockState());
            plant.randomTick(level,pos,level.getRandom());
            h.assertTrue(level.getBlockState(bed)==enriched && level.getBlockState(pos)==plant,"dry retains compost");
            level.setBlockAndUpdate(water,Blocks.WATER.defaultBlockState());
            plant.randomTick(level,pos,level.getRandom());
            h.assertTrue(level.getBlockState(bed)==soil && level.getBlockState(pos).getValue(RicePlant.AGE)==3,
                    "one seedling boost on first natural growth");
            soil.useItemOn(compost,level,player,hand,bedHit);
            h.assertTrue(compost.getCount()==2 && level.getBlockState(bed)==soil,"no dose during growth");
            for (int i=0;i<9;i++) level.getBlockState(pos).randomTick(level,pos,level.getRandom());
            var harvest=Block.getDrops(level.getBlockState(pos),level,pos,null);
            h.assertTrue(harvest.size()==1 && harvest.getFirst().is(grain) && harvest.getFirst().getCount()==3,
                    "compost does not change yield");
            var recipe=level.getRecipeManager().byKey(ResourceLocation.parse("principia_cultivation:compost"))
                    .orElseThrow().value().getResultItem(level.registryAccess());
            h.assertTrue(recipe.is(CultivationMod.COMPOST.get()) && recipe.getCount()==4,"compost recipe");
            for (String id:java.util.List.of("principia_cultivation:paddy_soil","xpotato_paper:hand_mill","xpotato_paper:toasted_rice"))
                h.assertTrue(level.getRecipeManager().byKey(ResourceLocation.parse(id)).isPresent(),id);
            com.mojang.logging.LogUtils.getLogger().info("XP_RICE_OK");
            h.succeed();
        });
    }
}
