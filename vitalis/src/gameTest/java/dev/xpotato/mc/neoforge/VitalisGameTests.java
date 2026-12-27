package dev.xpotato.mc.neoforge;

import com.mojang.authlib.GameProfile;
import dev.xpotato.mc.vitalis.Exposure;
import dev.xpotato.mc.vitalis.VitalisMod;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("xpotato_core")
@PrefixGameTestTemplate(false)
public final class VitalisGameTests {
    @GameTest(templateNamespace="minecraft", template="bastion/mobs/empty")
    public static void optInPreview(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(0,1,0));
        var p = new FakePlayer(level,new GameProfile(UUID.randomUUID(),"VitalisTest"));
        var other = new FakePlayer(level,new GameProfile(UUID.randomUUID(),"OtherTest"));
        p.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        float health = p.getHealth();
        int food = p.getFoodData().getFoodLevel();
        java.util.function.Consumer<String> run = cmd -> level.getServer().getCommands()
                .performPrefixedCommand(p.createCommandSourceStack(),cmd);
        run.accept("vitalis");
        h.assertTrue(VitalisMod.preview(p).isEmpty(),"disabled by default");
        run.accept("vitalis on");
        h.assertTrue(VitalisMod.preview(p).orElseThrow().equals(Exposure.RESTED)
                && VitalisMod.preview(other).isEmpty(),"per-player opt-in");
        h.runAfterDelay(21, () -> {
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(p));
            var sample = VitalisMod.preview(p).orElseThrow();
            h.assertTrue(sample.waterKg() < Exposure.RESTED.waterKg(),"active preview");
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(p));
            run.accept("vitalis on");
            h.assertTrue(VitalisMod.preview(p).orElseThrow().equals(sample),"no extra step or reset");
            var water = PotionContents.createItemStack(Items.POTION,Potions.WATER);
            NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(p,water,0,new ItemStack(Items.GLASS_BOTTLE)));
            h.assertTrue(VitalisMod.preview(p).orElseThrow().waterKg()==2,"water bottle");
            NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(p,new ItemStack(Items.CARROT),0,ItemStack.EMPTY));
            h.assertTrue(VitalisMod.preview(p).orElseThrow().mealJ()==7450,"food heat");
            h.assertTrue(p.getHealth()==health && p.getFoodData().getFoodLevel()==food
                    && p.getActiveEffects().isEmpty() && p.getInventory().isEmpty(),"no gameplay effect");
            run.accept("vitalis off");
            h.assertTrue(VitalisMod.preview(p).isEmpty(),"off clears state");
            run.accept("vitalis on");
            h.assertTrue(VitalisMod.preview(p).orElseThrow().equals(Exposure.RESTED),"new preview");
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(p));
            h.assertTrue(VitalisMod.preview(p).isEmpty(),"logout clears state");
            com.mojang.logging.LogUtils.getLogger().info("XP_VITALIS_OK");
            h.succeed();
        });
    }
}
