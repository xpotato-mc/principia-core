package dev.xpotato.mc.neoforge.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value = "xpotato_core", dist = Dist.CLIENT)
public final class PrincipiaClient {
    // Keep the original translation key so existing options.txt mappings still work.
    private static KeyMapping guide;
    static ModConfigSpec.BooleanValue mobHud;
    static int revision;
    static final List<Supplier<Process>> processes = new ArrayList<>();
    public record Process(RecipeHolder<?> preview, Component name, Supplier<Screen> guide) {}
    private static final List<Supplier<Screen>> targets = new ArrayList<>();

    /** Client registration event only. Suppliers must not retain a world or player. */
    public static void register(Supplier<Screen> target, Supplier<Process> process) {
        targets.add(target);
        processes.add(process);
    }

    public static KeyMapping guideKey() { return guide; }
    public static void browse() { Minecraft.getInstance().setScreen(new RecipeBrowser()); }

    public PrincipiaClient(IEventBus bus, ModContainer container) {
        var config = new ModConfigSpec.Builder();
        mobHud = config.define("showMobHud", true);
        container.registerConfig(ModConfig.Type.CLIENT, config.build());
        bus.addListener((RegisterKeyMappingsEvent e) -> {
            guide = new KeyMapping("key.xpotato_paper.guide", KeyConflictContext.IN_GAME,
                    InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.principia");
            e.register(guide);
        });
        bus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath("xpotato_core", "mob"), (g, dt) -> render(g)));
        NeoForge.EVENT_BUS.addListener(PrincipiaClient::tick);
        NeoForge.EVENT_BUS.addListener((RecipesUpdatedEvent e) -> revision++);
    }

    private static int targetId = -1;
    private static Component name;
    private static String label;
    private static String health;
    private static float hp, max, absorption;

    private static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (guide == null) return;
        while (guide.consumeClick()) {
            if (mc.screen != null || mc.player == null) continue;
            for (var provider : targets) {
                var screen = provider.get();
                if (screen != null) { mc.setScreen(screen); break; }
            }
            if (mc.screen == null) browse();
        }
        if (mc.player == null || mc.screen != null || mc.options.hideGui || !mobHud.get()
                || !(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Mob mob)
                || !mob.isAlive() || mob.isInvisibleTo(mc.player)) {
            name = null;
            return;
        }
        float current = mob.getHealth(), limit = mob.getMaxHealth(), extra = mob.getAbsorptionAmount();
        if (name == null || targetId != mob.getId() || current != hp || limit != max || extra != absorption) {
            hp = current;
            max = limit;
            absorption = extra;
            health = (int) Math.ceil(hp) + " / " + (int) Math.ceil(max)
                    + (extra > 0 ? "  +" + (int) Math.ceil(extra) : "");
        }
        var currentName = mob.getName();
        if (targetId != mob.getId() || !currentName.equals(name)) {
            name = currentName;
            targetId = mob.getId();
            label = mc.font.plainSubstrByWidth(name.getString(), 172);
        }
    }

    private static void render(GuiGraphics g) {
        if (name == null) return;
        var mc = Minecraft.getInstance();
        if (mc.screen != null || mc.options.hideGui || !(mc.hitResult instanceof EntityHitResult hit)
                || hit.getEntity().getId() != targetId) return;
        int x = g.guiWidth() / 2;
        g.fill(x - 90, 6, x + 90, 37, 0xc0101419);
        g.drawCenteredString(mc.font, label, x, 10, 0xffffff);
        g.fill(x - 84, 21, x + 84, 24, 0xff493239);
        int bar = max > 0 ? (int) (168 * Math.clamp(hp / max, 0f, 1f)) : 0;
        g.fill(x - 84, 21, x - 84 + bar, 24, 0xffef7777);
        g.drawCenteredString(mc.font, health, x, 26, 0xffffff);
    }
}
