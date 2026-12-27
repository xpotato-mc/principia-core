package dev.xpotato.mc.neoforge;

import com.mojang.authlib.GameProfile;
import dev.xpotato.mc.cultivation.CultivationMod;
import dev.xpotato.mc.paper.*;
import dev.xpotato.mc.weather.WeatherMod;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class WindGameTests {
    @GameTest(templateNamespace="minecraft",template="bastion/mobs/empty")
    public static void windShaft(GameTestHelper h) {
        var initial=WindWork.NEW;
        h.assertTrue(initial.step(1.99,0).mode()==WindWork.Mode.CALM,"cut-in");
        h.assertTrue(initial.step(16,0).mode()==WindWork.Mode.BRAKE,"storm");
        h.assertTrue(initial.step(3,4).stroke(),"rated wind");
        var turn=initial.step(5,0).next().step(-5,0);
        h.assertTrue(!turn.stroke() && Math.abs(Math.abs(turn.next().yaw())-Math.PI/12)<1e-8,"turn limit");
        var shaft=initial;
        int count=0;
        for (int i=0;i<16;i++) {
            var step=shaft.step(2,0);
            if (step.stroke()) count++;
            shaft=step.next();
        }
        h.assertTrue(count==1 && shaft.remainder()==24,"fractional work");

        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(0,6,0));
        var hub=pos.east();
        var mill=PaperMod.MILL.get().defaultBlockState();
        level.setBlock(pos,mill,2);
        level.setBlock(hub,PaperMod.WINDMILL.get().defaultBlockState().setValue(Windmill.OUTPUT,Direction.WEST),2);
        h.assertTrue(level.getBlockEntity(hub) instanceof WindRotor,"passive rotor");
        h.assertTrue(level.getRecipeManager().byKey(ResourceLocation.parse("xpotato_paper:windmill")).isPresent(),"craftable");
        // Place a wall two cells upwind for the actual world seed. It must
        // prevent hand milling as well as stopping a previously loaded batch.
        var air=WeatherMod.sample(level,hub).orElseThrow();
        double scale=Math.max(Math.abs(air.eastMps()),Math.abs(air.southMps()));
        var wall=scale==0 ? hub.east(2) : hub.offset((int)Math.round(-2*air.eastMps()/scale),
                0,(int)Math.round(-2*air.southMps()/scale));
        level.setBlock(wall,Blocks.STONE.defaultBlockState(),2);
        var player=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"WindTest"));
        player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+1.5);
        var grain=CultivationMod.PADDY.get().asItem();
        var hand=InteractionHand.MAIN_HAND;
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        player.setItemInHand(hand,new ItemStack(grain,6));
        mill.useItemOn(player.getMainHandItem(),level,player,hand,hit);
        h.assertTrue(player.getMainHandItem().getCount()==6 && level.getBlockState(pos)==mill,"blocked insertion");
        // A functioning water wheel can still run the mill.
        var wheel=pos.west();
        level.setBlock(wheel,PaperMod.WHEEL.get().defaultBlockState().setValue(WaterWheel.OUTPUT,Direction.EAST),2);
        var water=Blocks.WATER.defaultBlockState();
        level.setBlock(wheel.below().north(),water,2);
        level.setBlock(wheel.below(),water.setValue(LiquidBlock.LEVEL,1),2);
        level.setBlock(wheel.below().south(),water.setValue(LiquidBlock.LEVEL,2),2);
        mill.useItemOn(player.getMainHandItem(),level,player,hand,hit);
        h.assertTrue(player.getMainHandItem().isEmpty(),"water power fallback");
        level.getBlockState(pos).tick(level,pos,level.getRandom());
        h.assertTrue(level.getBlockState(pos).getValue(HandMill.STROKES)==1,"one source only");
        level.setBlock(wheel,Blocks.AIR.defaultBlockState(),2);
        level.setBlock(wall,Blocks.STONE.defaultBlockState(),2);
        level.getBlockState(pos).tick(level,pos,level.getRandom());
        h.assertTrue(level.getBlockState(pos).getValue(HandMill.STROKES)==1,"wall stops shaft");
        player.setShiftKeyDown(true);
        level.getBlockState(pos).useWithoutItem(level,player,hit);
        h.assertTrue(player.getInventory().countItem(grain)==6,"interrupted batch returned");
        com.mojang.logging.LogUtils.getLogger().info("XP_WIND_OK");
        h.succeed();
    }
}
