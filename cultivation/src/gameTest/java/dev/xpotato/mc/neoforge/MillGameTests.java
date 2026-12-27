package dev.xpotato.mc.neoforge;

import com.mojang.authlib.GameProfile;
import dev.xpotato.mc.cultivation.CultivationMod;
import dev.xpotato.mc.paper.*;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class MillGameTests {
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void millWater(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(0,4,0));
        var wheel=pos.east();
        var water=wheel.below();
        var player=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"WheelTest"));
        player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+1.5);
        var hand=InteractionHand.MAIN_HAND;
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        var grain=CultivationMod.PADDY.get().asItem();
        var mill=PaperMod.MILL.get().defaultBlockState();
        var drive=PaperMod.WHEEL.get().defaultBlockState().setValue(WaterWheel.OUTPUT,Direction.WEST);
        var source=Blocks.WATER.defaultBlockState();
        var flow=source.setValue(LiquidBlock.LEVEL,1);
        level.setBlock(pos,mill,2);
        level.setBlock(wheel,drive,2);
        level.setBlock(water.north(),source,2);
        level.setBlock(water,source,2);
        level.setBlock(water.south(),source.setValue(LiquidBlock.LEVEL,2),2);
        h.assertTrue(level.getRecipeManager().byKey(ResourceLocation.parse("xpotato_paper:water_wheel")).isPresent(),"wheel recipe");
        class Test {
            void insert() {
                level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,hand,hit);
            }
            void work(int n) {
                for (int i=0;i<n;i++) {
                    var state=level.getBlockState(pos);
                    state.tick(level,pos,level.getRandom());
                }
            }
            void check(int n) {
                h.assertTrue(level.getBlockState(pos).getValue(HandMill.STROKES)==n,"strokes "+n);
            }
        }
        var test=new Test();
        player.setItemInHand(hand,new ItemStack(grain,15));
        test.insert();
        h.assertTrue(player.getMainHandItem().getCount()==15,"no source power");
        level.setBlock(water,flow,2);
        test.insert();
        test.insert();
        h.assertTrue(player.getMainHandItem().getCount()==3,"load cap and busy guard");
        test.work(6);
        test.check(6);
        level.setBlock(water,source,2);
        test.work(4);
        level.setBlock(water,flow,2);
        level.setBlock(wheel,drive.setValue(WaterWheel.OUTPUT,Direction.EAST),2);
        test.work(2);
        test.check(6);
        level.setBlock(wheel,drive,2);
        test.work(14);
        test.check(20);
        player.setItemInHand(hand,ItemStack.EMPTY);
        for(int i=0;i<2;i++) level.getBlockState(pos).useWithoutItem(level,player,hit);
        var inventory=player.getInventory();
        h.assertTrue(inventory.countItem(PaperMod.WHITE_RICE.get())==8
                && inventory.countItem(PaperMod.BRAN.get())==4,"single collection");
        inventory.clearContent();
        player.setItemInHand(hand,new ItemStack(grain,6));
        test.insert();
        test.work(7);
        level.removeBlock(pos,false);
        var drops=level.getEntitiesOfClass(ItemEntity.class,new AABB(pos));
        java.util.function.ToIntFunction<net.minecraft.world.item.Item> count=item->drops.stream()
                .map(ItemEntity::getItem).filter(s->s.is(item)).mapToInt(ItemStack::getCount).sum();
        h.assertTrue(count.applyAsInt(grain)==3 && count.applyAsInt(PaperMod.WHITE_RICE.get())==2
                && count.applyAsInt(PaperMod.BRAN.get())==1,"partial payout on dismantle");
        com.mojang.logging.LogUtils.getLogger().info("XP_MILL_OK");
        h.succeed();
    }

    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty", timeoutTicks=240)
    public static void millScheduled(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(0,5,0));
        var wheel=pos.east();
        var water=wheel.below();
        var hand=InteractionHand.MAIN_HAND;
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        var player=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"CanalTest"));
        player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+1.5);
        for (int z=-2;z<=3;z++) {
            var cell=water.offset(0,0,z);
            for (var wall:java.util.List.of(cell.west(),cell.east(),cell.below()))
                level.setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(cell,(z==-2 || z==3 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
        }
        level.setBlockAndUpdate(pos,PaperMod.MILL.get().defaultBlockState());
        level.setBlockAndUpdate(wheel,PaperMod.WHEEL.get().defaultBlockState().setValue(WaterWheel.OUTPUT,Direction.WEST));
        // Vanilla must produce the flow. No synthetic strokes or pre-set fluid levels.
        level.setBlockAndUpdate(water.north(),Blocks.WATER.defaultBlockState());
        h.runAfterDelay(35,()->{
            player.setItemInHand(hand,new ItemStack(CultivationMod.PADDY.get(),6));
            level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,hand,hit);
            h.assertTrue(player.getMainHandItem().isEmpty(),"vanilla channel powers wheel");
        });
        h.runAfterDelay(145,()->{
            var state=level.getBlockState(pos);
            h.assertTrue(state.getValue(HandMill.STROKES)==5,"one load after 100 active ticks");
            player.setShiftKeyDown(true);
            state.useWithoutItem(level,player,hit);
            var inventory=player.getInventory();
            h.assertTrue(inventory.countItem(CultivationMod.PADDY.get().asItem())==3
                    && inventory.countItem(PaperMod.WHITE_RICE.get())==2
                    && inventory.countItem(PaperMod.BRAN.get())==1,"interrupt and unload");
        });
        h.runAfterDelay(175,()->{
            var state=level.getBlockState(pos);
            h.assertTrue(state.getValue(HandMill.STROKES)==0 && state.getValue(HandMill.LOADS)==0,"stale tick ignored");
            com.mojang.logging.LogUtils.getLogger().info("XP_CANAL_OK");
            h.succeed();
        });
    }
}
