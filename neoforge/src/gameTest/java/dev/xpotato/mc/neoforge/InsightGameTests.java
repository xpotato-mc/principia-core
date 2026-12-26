package dev.xpotato.mc.neoforge;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import dev.xpotato.mc.insight.Insight;
import net.minecraft.world.level.block.LeavesBlock;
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
        java.util.function.IntConsumer advance = n -> { for (int i=0;i<n;i++) tick.run(); };
        Insight.hold(p,true);
        level.setBlockAndUpdate(pos,Blocks.IRON_ORE.defaultBlockState());
        p.gameMode.destroyBlock(pos);
        advance.accept(6);
        h.assertTrue(level.getBlockState(pos.above()).is(Blocks.IRON_ORE),"sneaking veto");
        p.setShiftKeyDown(false);
        level.setBlockAndUpdate(pos,Blocks.IRON_ORE.defaultBlockState());
        p.gameMode.destroyBlock(pos);
        advance.accept(2);
        Insight.hold(p,false);
        advance.accept(5);
        h.assertTrue(level.getBlockState(pos.above()).is(Blocks.IRON_ORE),"release cancels cracking");
        Insight.hold(p,true);
        level.setBlockAndUpdate(pos,Blocks.IRON_ORE.defaultBlockState());
        level.setBlockAndUpdate(pos.above(2),Blocks.GOLD_ORE.defaultBlockState());
        p.gameMode.destroyBlock(pos);
        tick.run();
        h.assertTrue(!level.isEmptyBlock(pos.above()),"delayed crack");
        advance.accept(4);
        h.assertTrue(level.isEmptyBlock(pos.above()) && pick.getDamageValue()==5, "chain and normal durability");
        h.assertTrue(level.getBlockState(pos.above(2)).is(Blocks.GOLD_ORE), "mixed ore");
        tick.run();
        command.accept("stone true");
        level.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.below(),Blocks.STONE.defaultBlockState());
        p.gameMode.destroyBlock(pos);
        advance.accept(8);
        h.assertTrue(level.getBlockState(pos.below()).is(Blocks.STONE),"never chain into footing");
        p.tickCount += 12;
        level.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.above(),Blocks.STONE.defaultBlockState());
        p.gameMode.destroyBlock(pos);
        advance.accept(8);
        h.assertTrue(level.getBlockState(pos.above()).is(Blocks.STONE),"expired hold cannot start batch");
        Insight.hold(p,true);
        for (var material : new Item[]{Items.WOODEN_PICKAXE,Items.DIAMOND_PICKAXE}) {
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(material));
            for (int i=0;i<4;i++) level.setBlockAndUpdate(pos.above(i),Blocks.STONE.defaultBlockState());
            p.gameMode.destroyBlock(pos);
            advance.accept(20);
            h.assertTrue(level.isEmptyBlock(pos.above(3))==(material==Items.DIAMOND_PICKAXE),"pick range");
        }
        var axe = new ItemStack(Items.DIAMOND_AXE);
        axe.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH),1);
        p.setItemInHand(InteractionHand.MAIN_HAND,axe);
        command.accept("tree true");
        level.setBlockAndUpdate(pos.below(),Blocks.DIRT.defaultBlockState());
        for (int i=0;i<3;i++) level.setBlockAndUpdate(pos.above(i),Blocks.OAK_LOG.defaultBlockState());
        p.gameMode.destroyBlock(pos);
        advance.accept(6);
        h.assertTrue(level.getBlockState(pos.above()).is(Blocks.OAK_LOG), "bare post");
        var top = pos.above(2);
        var leaf = Blocks.OAK_LEAVES.defaultBlockState();
        for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) level.setBlock(top.relative(d),leaf,2);
        level.setBlock(top.above(),leaf,2);
        level.setBlock(top.east(),leaf.setValue(LeavesBlock.PERSISTENT,true),2);
        var snapshot = net.neoforged.neoforge.common.util.BlockSnapshot.create(level.dimension(),level,pos);
        level.setBlockAndUpdate(pos,Blocks.OAK_LOG.defaultBlockState());
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent(
                snapshot,Blocks.DIRT.defaultBlockState(),p));
        p.gameMode.destroyBlock(pos);
        advance.accept(25);
        h.assertTrue(level.getBlockState(top).is(Blocks.OAK_LOG),"placed trunk with canopy");
        int beforeSilk = axe.getDamageValue();
        level.setBlockAndUpdate(pos,Blocks.OAK_LOG.defaultBlockState());
        p.gameMode.destroyBlock(pos);
        advance.accept(25);
        h.assertTrue(level.isEmptyBlock(pos.above()) && level.isEmptyBlock(top.above()),"natural trunk and crown");
        h.assertTrue(axe.getDamageValue()-beforeSilk==7,"silk touch pays for three logs and four leaves");
        h.assertTrue(level.getBlockState(top.east()).is(Blocks.OAK_LEAVES),"persistent foliage");
        h.assertTrue(!level.getEntitiesOfClass(ItemEntity.class,new net.minecraft.world.phys.AABB(top).inflate(2),
                it -> it.getItem().is(Items.OAK_LEAVES)).isEmpty(),"silk touch leaves");
        level.removeBlock(top.east(),false);
        for (var type : new Item[]{Items.WOODEN_AXE,Items.DIAMOND_AXE}) {
            var plain = new ItemStack(type);
            p.setItemInHand(InteractionHand.MAIN_HAND,plain);
            for (int i=0;i<6;i++) level.setBlock(pos.above(i),Blocks.OAK_LOG.defaultBlockState(),2);
            var tip = pos.above(5);
            for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) level.setBlock(tip.relative(d),leaf,2);
            level.setBlock(tip.above(),leaf,2);
            p.gameMode.destroyBlock(pos);
            advance.accept(30);
            if (type==Items.WOODEN_AXE) h.assertTrue(level.getBlockState(tip).is(Blocks.OAK_LOG),"axe height cap");
            else h.assertTrue(level.isEmptyBlock(tip.above()) && plain.getDamageValue()==6,"decay costs no durability");
        }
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
        p.setShiftKeyDown(false);
        Insight.hold(p,true);
        for (int i=0;i<2;i++) {
            level.setBlockAndUpdate(pos,Blocks.BRICKS.defaultBlockState());
            level.setBlockAndUpdate(pos.above(),Blocks.BRICKS.defaultBlockState());
            if (i==1) command.accept("ore true");
            p.gameMode.destroyBlock(pos);
            advance.accept(6);
            h.assertTrue(level.isEmptyBlock(pos.above()) == (i==1), "data pack tag opt in");
            tick.run();
        }
        if ("1".equals(System.getenv("INSIGHT_BENCH"))) {
            command.accept("pickup false");
            measure(h,p,pos,tick);
        }
        com.mojang.logging.LogUtils.getLogger().info("XP_INSIGHT_OK");
        h.succeed();
    }
    // The same event path runs in both profiles. Setup, cleanup and JVM warmup are excluded.
    private static void measure(GameTestHelper h, FakePlayer p, BlockPos pos, Runnable tick) {
        var level = h.getLevel();
        var bean = (com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();
        long id = Thread.currentThread().threadId();
        long[] times = new long[100], alloc = new long[100];
        for (int i=-40;i<times.length;i++) {
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_PICKAXE));
            for (int n=0;n<4;n++) level.setBlock(pos.above(n),Blocks.STONE.defaultBlockState(),2);
            Insight.hold(p,true);
            long before = bean.getThreadAllocatedBytes(id);
            long start = System.nanoTime();
            p.gameMode.destroyBlock(pos);
            for (int n=0;n<16;n++) tick.run();
            long elapsed = System.nanoTime()-start;
            long bytes = bean.getThreadAllocatedBytes(id)-before;
            if (i>=0) { times[i]=elapsed; alloc[i]=bytes; }
            h.assertTrue(level.isEmptyBlock(pos.above(3)) && p.getMainHandItem().getDamageValue()==4,"benchmark chain");
            for (var item : level.getEntitiesOfClass(ItemEntity.class,new net.minecraft.world.phys.AABB(pos).inflate(5)))
                if (item.getItem().is(Items.COBBLESTONE)) item.discard();
        }
        java.util.Arrays.sort(times);
        java.util.Arrays.sort(alloc);
        com.mojang.logging.LogUtils.getLogger().info("XP_PERF mods={} n=100 p50_ns={} p95_ns={} alloc50_bytes={} alloc95_bytes={}",
                net.neoforged.fml.ModList.get().getMods().size(),times[49],times[94],alloc[49],alloc[94]);
    }
}
