package dev.xpotato.mc.neoforge;

import com.mojang.authlib.GameProfile;
import dev.xpotato.mc.ferment.CaskBlock;
import dev.xpotato.mc.ferment.CaskCycle;
import dev.xpotato.mc.ferment.FermentMod;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class FermentGameTests {
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void caskLifecycle(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(0,3,0));
        var hand = InteractionHand.MAIN_HAND;
        var player = new FakePlayer(level,new GameProfile(UUID.randomUUID(),"FermentTest"));
        player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+1.5);
        var empty = FermentMod.CASK.get().defaultBlockState();
        for (String name : new String[]{"cask","yeast","molasses_mash"}) {
            var id = ResourceLocation.parse("principia_ferment:"+name);
            h.assertTrue(level.getRecipeManager().byKey(id).isPresent(),"ferment recipe "+name);
        }
        var hit = new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        level.setBlock(pos,empty,2);
        player.setItemInHand(hand,new ItemStack(FermentMod.MASH.get(),2));
        for (int i=0;i<2;i++)
            level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,hand,hit);
        h.assertTrue(player.getMainHandItem().getCount()==1,"busy barrel consumed an extra mash");
        h.assertTrue(level.getBlockTicks().hasScheduledTick(pos,FermentMod.CASK.get()),"scheduled work");
        player.setItemInHand(hand,ItemStack.EMPTY);
        for (int i=1;i<CaskCycle.READY-1;i++)
            level.getBlockState(pos).tick(level,pos,level.getRandom());
        level.getBlockState(pos).useWithoutItem(level,player,hit);
        h.assertTrue(player.getMainHandItem().isEmpty(),"premature collection");
        level.getBlockState(pos).tick(level,pos,level.getRandom());
        h.assertTrue(level.getBlockState(pos).getValue(CaskBlock.STAGE)==CaskCycle.READY,"finished");
        level.getBlockState(pos).useWithoutItem(level,player,hit);
        h.assertTrue(player.getMainHandItem().is(FermentMod.BASE.get()) && level.getBlockState(pos)==empty,
                "one base and an empty barrel");
        player.setItemInHand(hand,ItemStack.EMPTY);
        level.getBlockState(pos).useWithoutItem(level,player,hit);
        h.assertTrue(player.getMainHandItem().isEmpty(),"duplicate payout");

        for (int stage : new int[]{12, CaskCycle.READY}) {
            // A serialized block state alone reconstructs the reserved or finished batch.
            var at = stage==12 ? pos.above() : pos.below();
            level.setBlock(at,empty.setValue(CaskBlock.STAGE,stage),2);
            level.setBlock(at,Blocks.AIR.defaultBlockState(),2);
            var drops = level.getEntitiesOfClass(ItemEntity.class,new AABB(at));
            var expected = stage==12 ? FermentMod.MASH.get() : FermentMod.BASE.get();
            h.assertTrue(drops.size()==1 && drops.getFirst().getItem().is(expected)
                    && drops.getFirst().getItem().getCount()==1,"dismantle payout");
        }
        com.mojang.logging.LogUtils.getLogger().info("XP_FERMENT_OK");
        h.succeed();
    }
}
