package dev.xpotato.mc.insight.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value="principia_insight", dist=Dist.CLIENT)
public class Smoke {
    private int state;
    private net.minecraft.world.entity.animal.Cow cow;
    private int sample;
    private void target(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (state!=1 || mc.screen!=null || mc.player==null) return;
        if (cow==null) {
            cow=new net.minecraft.world.entity.animal.Cow(net.minecraft.world.entity.EntityType.COW,mc.level);
            cow.setCustomName(net.minecraft.network.chat.Component.literal("Sample"));
        }
        if (sample==1) cow.setHealth(4);
        mc.hitResult=sample<2?new net.minecraft.world.phys.EntityHitResult(cow):null;
    }
    private Object read(String name) {
        try {
            var f=PrincipiaClient.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(null);
        } catch (Exception e) {throw new AssertionError(e);}
    }
    private int ticks;
    public Smoke() { NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,this::target); NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,this::tick); }
    void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (++ticks % 20 != 0 || mc.getOverlay() != null) return;
        System.out.println("XP_CLIENT "+state+" "+mc.screen);
        if (state == 0 && mc.screen instanceof TitleScreen title) {
            state++;
            mc.createWorldOpenFlows().createFreshLevel("Test", MinecraftServer.DEMO_SETTINGS,
                    WorldOptions.DEMO_OPTIONS, WorldPresets::createNormalWorldDimensions, title);
        } else if (state == 1 && mc.player != null && mc.screen == null) {
            if (sample==0) {
                var server=mc.getSingleplayerServer();
                server.execute(() -> {
                    var p=server.getPlayerList().getPlayers().getFirst();
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new dev.xpotato.mc.insight.Action.Fall(p.blockPosition().north(3),net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState(),4,net.minecraft.core.Direction.EAST));
                });
            }
            System.out.println("XP_CLIENT mob "+sample+" "+read("name")+" "+read("health"));
            if (sample<2 && (!"Sample".equals(read("label")) || !(sample==0?"10 / 10":"4 / 10").equals(read("health")))) throw new AssertionError("mob value");
            if (sample==2 && read("name")!=null) throw new AssertionError("stale");
            if (++sample<3) return;
            state++;
            KeyMapping.click(PrincipiaClient.guideKey().getKey());
        } else if (state == 2 && mc.screen instanceof RecipeBrowser browser) {
            for (var widget : browser.children()) if (widget instanceof EditBox box) {
                if (PrincipiaClient.PAPER != PrincipiaClient.CORE) throw new AssertionError("partial test");
                box.setValue(PrincipiaClient.PAPER ? "#mat:paper_washed" : "=minecraft:stick");
                state++;
                break;
            }
        } else if (state == 3 && mc.screen instanceof RecipeBrowser browser) {
            if (!PrincipiaClient.PAPER) {
                if (browser.children().stream().noneMatch(w -> w instanceof Button b && b.visible && b.getMessage().getString().equals("Stick"))) throw new AssertionError("no sticks");
                for (var w : browser.children()) if (w instanceof Button b && b.visible && b.getMessage().getString().equals("Settings")) {
                    b.onPress();
                    state=5;
                    return;
                }
            }
            for (var widget : browser.children()) if (widget instanceof Button b && b.visible && b.getMessage().getString().equals("Instructions")) {
                b.onPress();
                state++;
                break;
            }
        } else if ((state == 5 && mc.screen instanceof InsightSettings) || (state == 4 && mc.screen != null && mc.screen.getClass().getName().endsWith("ArtisansClient$Guide"))) {
            System.out.println("XP_CLIENT_OK");
            mc.stop();
        }
    }
}
