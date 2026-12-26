package dev.xpotato.mc.neoforge;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class InsightGameTests {
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void utilities(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(0, 1, 0));
        var p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "InsightTest"));
        p.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+0.5);
        p.setShiftKeyDown(true);
        var pick = new ItemStack(Items.DIAMOND_PICKAXE);
        p.setItemInHand(InteractionHand.MAIN_HAND,pick);
        Runnable tick = () -> NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(p));
        java.util.function.Consumer<String> command = option -> level.getServer().getCommands()
                .performPrefixedCommand(p.createCommandSourceStack(), "insight " + option);
        level.setBlockAndUpdate(pos,Blocks.IRON_ORE.defaultBlockState());
        level.setBlockAndUpdate(pos.above(),Blocks.IRON_ORE.defaultBlockState());
        p.gameMode.destroyBlock(pos);
        tick.run();
        h.assertTrue(level.getBlockState(pos.above()).is(Blocks.IRON_ORE), "default opt-out");
        command.accept("ore true");
        level.setBlockAndUpdate(pos,Blocks.IRON_ORE.defaultBlockState());
        level.setBlockAndUpdate(pos.above(2),Blocks.GOLD_ORE.defaultBlockState());
        p.gameMode.destroyBlock(pos);
        tick.run();
        h.assertTrue(level.isEmptyBlock(pos.above()) && pick.getDamageValue()==3, "chain and normal durability");
        h.assertTrue(level.getBlockState(pos.above(2)).is(Blocks.GOLD_ORE), "mixed ore");
        tick.run();
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_AXE));
        command.accept("tree true");
        level.setBlockAndUpdate(pos,Blocks.OAK_LOG.defaultBlockState());
        level.setBlockAndUpdate(pos.above(),Blocks.OAK_LOG.defaultBlockState());
        p.gameMode.destroyBlock(pos);
        p.setShiftKeyDown(false);
        tick.run();
        h.assertTrue(level.getBlockState(pos.above()).is(Blocks.OAK_LOG), "release cancels");
        p.setShiftKeyDown(true);
        level.setBlockAndUpdate(pos,Blocks.OAK_LOG.defaultBlockState());
        p.gameMode.destroyBlock(pos);
        tick.run();
        h.assertTrue(level.isEmptyBlock(pos.above()), "log chain");
        level.removeBlock(pos.above(2),false);
        var item = new ItemEntity(level,p.getX(),p.getY()+2.4,p.getZ(),new ItemStack(Items.APPLE));
        item.setNoPickUpDelay();
        level.addFreshEntity(item);
        p.tickCount = Math.floorMod(-p.getId(),5);
        tick.run();
        h.assertTrue(item.isAlive(), "pickup default off");
        command.accept("pickup true");
        item.setPickUpDelay(5);
        tick.run();
        h.assertTrue(item.isAlive(), "delay");
        item.setNoPickUpDelay();
        item.setTarget(UUID.randomUUID());
        tick.run();
        h.assertTrue(item.isAlive(), "other owner");
        item.setTarget(null);
        level.setBlockAndUpdate(pos.above(2),Blocks.STONE.defaultBlockState());
        tick.run();
        h.assertTrue(item.isAlive(), "wall");
        level.removeBlock(pos.above(2),false);
        tick.run();
        h.assertTrue(item.isRemoved() && p.getInventory().countItem(Items.APPLE)==1, "pickup alive="+item.isAlive()+" count="+p.getInventory().countItem(Items.APPLE)+" loc="+level.isLoaded(pos));
        command.accept("ore false");
        p.setItemInHand(InteractionHand.MAIN_HAND,pick);
        p.setShiftKeyDown(true);
        for (int i=0;i<2;i++) {
            level.setBlockAndUpdate(pos,Blocks.BRICKS.defaultBlockState());
            level.setBlockAndUpdate(pos.above(),Blocks.BRICKS.defaultBlockState());
            if (i==1) command.accept("ore true");
            p.gameMode.destroyBlock(pos);
            tick.run();
            h.assertTrue(level.isEmptyBlock(pos.above()) == (i==1), "data pack tag opt in");
            tick.run();
        }
        com.mojang.logging.LogUtils.getLogger().info("XP_INSIGHT_OK");
        h.succeed();
    }
}
