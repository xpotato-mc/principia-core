package dev.xpotato.mc.vitalis;

import dev.xpotato.mc.materials.FoodPortion;
import dev.xpotato.mc.weather.WeatherMod;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@Mod("principia_vitalis")
public final class VitalisMod {
    private static final String KEY = "preview.principia_vitalis.";
    // Trial servings are game tuning only. No modification of food, effects or inventory.
    private static final FoodPortion CARROT = FoodPortion.rawCarrot(.1);
    private static final FoodPortion WATER = new FoodPortion(.25, .25, 0, 0, 0, 0, 0);
    private static final Map<UUID, Session> active = new HashMap<>();

    private static final class Session {
        Exposure state = Exposure.RESTED;
        long next;
        boolean paused;

        Session(long now) { next = now + 20; }

        Component message() {
            if (paused) return Component.translatable(KEY + "paused");
            String band = state.heatJ() < -3000 ? "cold" : state.heatJ() > 3000 ? "warm" : "neutral";
            return Component.translatable(KEY + "status", Component.translatable(KEY + band),
                    Math.round(state.waterKg()*50), Math.round(state.wetness()*100));
        }
    }

    public VitalisMod() {
        NeoForge.EVENT_BUS.addListener(VitalisMod::commands);
        NeoForge.EVENT_BUS.addListener(VitalisMod::tick);
        NeoForge.EVENT_BUS.addListener(VitalisMod::finished);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) active.remove(player.getUUID());
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> active.clear());
    }

    /** Read-only snapshot for server-side integrations. Never starts or advances a preview. */
    public static Optional<Exposure> preview(ServerPlayer player) {
        if (!player.serverLevel().getServer().isSameThread()) throw new IllegalStateException("Server thread required");
        var session = active.get(player.getUUID());
        return session == null ? Optional.empty() : Optional.of(session.state);
    }

    private static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vitalis")
                .executes(ctx -> {
                    var player = ctx.getSource().getPlayerOrException();
                    var session = active.get(player.getUUID());
                    player.sendSystemMessage(session == null ? Component.translatable(KEY + "help") : session.message());
                    return 1;
                })
                .then(Commands.literal("on").executes(ctx -> {
                    var player = ctx.getSource().getPlayerOrException();
                    active.computeIfAbsent(player.getUUID(), id -> new Session(player.serverLevel().getGameTime()));
                    player.sendSystemMessage(Component.translatable(KEY + "on"));
                    return 1;
                }))
                .then(Commands.literal("off").executes(ctx -> {
                    var player = ctx.getSource().getPlayerOrException();
                    active.remove(player.getUUID());
                    player.sendSystemMessage(Component.translatable(KEY + "off"));
                    return 1;
                })));
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || active.isEmpty()) return;
        var session = active.get(player.getUUID());
        if (session == null) return;
        var level = player.serverLevel();
        long now = level.getGameTime();
        if (now < session.next) return;
        session.next = now + 20;
        var pos = player.blockPosition();
        var air = player.isAlive() && !player.isSpectator() ? WeatherMod.sample(level, pos).orElse(null) : null;
        if (air == null) {
            if (!session.paused) player.displayClientMessage(Component.translatable(KEY + "paused"), true);
            session.paused = true;
            return;
        }
        session.paused = false;
        double immersion = player.isUnderWater() ? 1 : player.isInWater() ? .4 : 0;
        double waterK = Math.clamp(air.kelvin()-3, 274.15, 303.15);
        double activity = player.isSprinting() ? 1 : player.isSwimming() ? .6 : 0;
        session.state = session.state.step(air, immersion, waterK, rain(level, pos),
                activity, player.isOnFire() ? 300 : 0);
        player.displayClientMessage(session.message(), true);
    }

    private static boolean rain(ServerLevel level, BlockPos pos) {
        if (!level.isRaining()) return false;
        // Keep the weather query in the loaded column even on a chunk boundary.
        // Level height is the first free Y. Check availability before the lookup.
        int x = pos.getX(), z = pos.getZ();
        var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        return chunk != null && level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) <= pos.getY()
                && chunk.getNoiseBiome(x >> 2, pos.getY() >> 2, z >> 2).value()
                        .getPrecipitationAt(pos) == Biome.Precipitation.RAIN;
    }

    private static void finished(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || active.isEmpty()) return;
        var session = active.get(player.getUUID());
        if (session == null || !player.isAlive() || player.isSpectator()) return;
        var stack = event.getItem();
        FoodPortion portion;
        if (stack.is(Items.CARROT)) portion = CARROT;
        else if (stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS,
                PotionContents.EMPTY).is(Potions.WATER)) portion = WATER;
        else return;
        if (WeatherMod.sample(player.serverLevel(), player.blockPosition()).isPresent())
            session.state = session.state.eat(portion, 0);
    }
}
