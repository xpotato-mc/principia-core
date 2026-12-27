package dev.xpotato.mc.paper.client;

import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import dev.xpotato.mc.paper.PressBlock;
import dev.xpotato.mc.paper.Vat;
import dev.xpotato.mc.paper.VatView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.ModConfigSpec;

@Mod(value = "xpotato_paper", dist = Dist.CLIENT)
public final class ArtisansClient {
    private static final ModConfigSpec.BooleanValue HUD;
    private static final ModConfigSpec CONFIG;
    static {
        var builder = new ModConfigSpec.Builder();
        HUD = builder.define("showVatHud", true);
        CONFIG = builder.build();
    }

    public ArtisansClient(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, CONFIG);
        bus.addListener(InsightLink::send);
        if (!ModList.get().isLoaded("principia_insight")) {
            bus.addListener((RegisterKeyMappingsEvent event) -> {
                key = new KeyMapping("key.xpotato_paper.guide", KeyConflictContext.IN_GAME,
                        InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.principia");
                event.register(key);
            });
            NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
                var mc = Minecraft.getInstance();
                while (key != null && key.consumeClick()) {
                    if (mc.player != null && mc.screen == null) mc.setScreen(new Guide(target(mc)));
                }
            });
        }
        bus.addListener((RegisterGuiLayersEvent event) -> event.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath("xpotato_paper", "vat"),
                (graphics, delta) -> renderHud(graphics)));
    }

    private static KeyMapping key;
    private static Runnable browse;
    public static void connect(KeyMapping mapping, Runnable openBrowser) {
        key = mapping;
        browse = openBrowser;
    }
    public static Screen guide(boolean targeted) {
        var vat = targeted ? target(Minecraft.getInstance()) : null;
        return targeted && vat == null ? null : new Guide(vat);
    }

    private static Vat target(Minecraft mc) {
        if (mc.level != null && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && mc.level.isLoaded(hit.getBlockPos()) && mc.level.getBlockEntity(hit.getBlockPos()) instanceof Vat vat
                && !vat.isRemoved()) return vat;
        return null;
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("vat.xpotato_paper." + key, args);
    }

    private static Component status(VatView v) {
        if (v == VatView.WAITING) return text("waiting");
        if (v.stage() < 0) return text("locked");
        var phase = text("stage." + v.stage());
        if (v.stage() != 2 && v.stage() != 3) return phase;
        return text(v.paused() ? "stopped" : "running", phase, v.seconds());
    }

    private static void progress(GuiGraphics g, VatView v, int x, int y, int w) {
        g.fill(x, y, x + w, y + 3, 0xff485054);
        g.fill(x, y, x + w * v.elapsed() / v.duration(), y + 3, v.paused() ? 0xffffcc66 : 0xff77d9ba);
    }

    private static void renderHud(GuiGraphics g) {
        var mc = Minecraft.getInstance();
        var guide = key;
        if (mc.screen != null || mc.options.hideGui || !HUD.get()) return;
        if (mc.level != null && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && mc.level.isLoaded(hit.getBlockPos())) {
            var state = mc.level.getBlockState(hit.getBlockPos());
            if (state.getBlock() instanceof PressBlock) {
                var line = PressBlock.status(state);
                int x = g.guiWidth() / 2, half = mc.font.width(line) / 2 + 6;
                g.fill(x - half, 6, x + half, 23, 0xc0101419);
                g.drawCenteredString(mc.font, line, x, 10, 0xffffff);
                return;
            }
        }
        if (guide == null) return;
        var vat = target(mc);
        if (vat == null) return;
        var v = vat.display();
        var line = status(v);
        var hint = guide.isUnbound() ? text("unbound") : text("more", guide.getTranslatedKeyMessage());
        int w = Math.min(g.guiWidth() - 20, Math.max(144, Math.max(mc.font.width(line), mc.font.width(hint))));
        int x = (g.guiWidth() - w) / 2;
        g.fill(x - 5, 6, x + w + 5, 38, 0xc0101419);
        g.drawCenteredString(mc.font, line, g.guiWidth() / 2, 10, 0xffffff);
        progress(g, v, x, 21, w);
        g.drawCenteredString(mc.font, mc.font.plainSubstrByWidth(hint.getString(), w), g.guiWidth() / 2, 27, 0xc7d4d9);
    }

    private static final class Guide extends Screen {
        private final Vat vat;
        Guide(Vat vat) {
            super(Component.translatable("block.xpotato_paper.vat"));
            this.vat = vat;
        }

        @Override public boolean isPauseScreen() { return false; }

        @Override public void tick() {
            if (vat != null && (vat.isRemoved() || minecraft.level != vat.getLevel() || minecraft.player == null
                    || !minecraft.player.canInteractWithBlock(vat.getBlockPos(), 0))) onClose();
        }

        private Component toggleLabel() { return text(HUD.get() ? "hud.on" : "hud.off"); }

        @Override protected void init() {
            int x = width / 2, y = height / 2 + 54;
            addRenderableWidget(Button.builder(toggleLabel(), button -> {
                HUD.set(!HUD.get());
                HUD.save();
                button.setMessage(toggleLabel());
            }).bounds(x - 126, y, 150, 20).build());
            if (browse != null) addRenderableWidget(Button.builder(text("browse"), button -> browse.run())
                    .bounds(x + 30, y, 96, 20).build());
            addRenderableWidget(Button.builder(Component.literal("×"), button -> onClose())
                    .bounds(x + 111, height / 2 - 80, 20, 18).build());
        }

        @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = width / 2, y = height / 2;
            g.fill(0, 0, width, height, 0x88000000);
            g.fill(x - 138, y - 84, x + 138, y + 84, 0xf0171e24);
            g.drawCenteredString(font, title, x, y - 73, 0xffdc98);
            if (vat != null) {
                var v = vat.display();
                g.drawCenteredString(font, status(v), x, y - 56, 0xffffff);
                progress(g, v, x - 126, y - 42, 252);
            } else g.drawCenteredString(font, text("aim"), x, y - 56, 0xc7d4d9);
            g.drawWordWrap(font, text(vat != null && vat.display() == VatView.INVALID ? "invalid" : "instructions"), x - 126, y - 30, 252, 0xffffff);
        }
    }
}
