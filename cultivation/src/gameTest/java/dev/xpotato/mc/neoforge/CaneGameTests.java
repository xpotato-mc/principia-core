package dev.xpotato.mc.neoforge;

import dev.xpotato.mc.cultivation.Crop;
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
}
