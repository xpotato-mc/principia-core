package dev.xpotato.mc.neoforge.client;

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

@Mod(value="xpotato_core", dist=Dist.CLIENT)
public class Smoke {
    private int state;
    private int ticks;
    public Smoke() { NeoForge.EVENT_BUS.addListener(this::tick); }
    void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (++ticks % 20 != 0 || mc.getOverlay() != null) return;
        System.out.println("XP_CLIENT "+state+" "+mc.screen);
        if (state == 0 && mc.screen instanceof TitleScreen title) {
            state++;
            mc.createWorldOpenFlows().createFreshLevel("Test", MinecraftServer.DEMO_SETTINGS,
                    WorldOptions.DEMO_OPTIONS, WorldPresets::createNormalWorldDimensions, title);
        } else if (state == 1 && mc.player != null && mc.screen == null) {
            state++;
            KeyMapping.click(PrincipiaClient.guideKey().getKey());
        } else if (state == 2 && mc.screen instanceof RecipeBrowser browser) {
            for (var widget : browser.children()) if (widget instanceof EditBox box) {
                box.setValue("mat:paper_washed");
                state++;
                break;
            }
        } else if (state == 3 && mc.screen instanceof RecipeBrowser browser) {
            for (var widget : browser.children()) if (widget instanceof Button b && b.visible && b.getMessage().getString().equals("Instructions")) {
                b.onPress();
                state++;
                break;
            }
        } else if (state == 4 && mc.screen != null && mc.screen.getClass().getName().endsWith("ArtisansClient$Guide")) {
            System.out.println("XP_CLIENT_OK");
            mc.stop();
        }
    }
}
