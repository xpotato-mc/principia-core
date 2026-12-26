package dev.xpotato.mc.insight;

import com.mojang.brigadier.arguments.BoolArgumentType;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@Mod("principia_insight")
public final class Insight {
    public static final String ID = "principia_insight";
    private static final String FLAGS = ID + "_settings";
    private static final TagKey<Block> ORES = tag("ores"), LOGS = tag("logs"), DENY = tag("excluded");
    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ID, path));
    }
    private final ModConfigSpec.BooleanValue names;
    private final ModConfigSpec.IntValue limit, radius;
    private final Map<String, ModConfigSpec.BooleanValue> allowed = new LinkedHashMap<>();
    private final Map<ServerPlayer, Batch> work = new WeakHashMap<>();

    public Insight(ModContainer container) {
        var config = new ModConfigSpec.Builder();
        for (String name : List.of("ore", "tree", "pickup")) allowed.put(name, config.define(name, true));
        names = config.define("moddedNameFallback", true);
        limit = config.defineInRange("blocksIncludingFirst", 32, 1, 64);
        radius = config.defineInRange("pickupRadius", 4, 1, 8);
        container.registerConfig(ModConfig.Type.SERVER, config.build());
        NeoForge.EVENT_BUS.addListener(this::commands);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::drops);
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    private boolean enabled(ServerPlayer p, String key) {
        var data = p.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG)) return false;
        var saved = data.getCompound(Player.PERSISTED_NBT_TAG);
        return saved.contains(FLAGS) && saved.getCompound(FLAGS).getBoolean(key)
                && allowed.get(key).get();
    }

    private void commands(RegisterCommandsEvent event) {
        var root = Commands.literal("insight");
        for (var key : allowed.keySet()) {
            root.then(Commands.literal(key).executes(c -> {
                var p = c.getSource().getPlayerOrException();
                p.sendSystemMessage(Component.literal("Insight " + key + " = " + enabled(p,key)));
                return 1;
            }).then(Commands.argument("enabled", BoolArgumentType.bool()).executes(c -> {
                var p = c.getSource().getPlayerOrException();
                boolean on = BoolArgumentType.getBool(c,"enabled");
                if (on && !allowed.get(key).get()) {
                    p.sendSystemMessage(Component.literal("Insight " + key + " disabled by server"));
                    return 0;
                }
                var data = p.getPersistentData();
                var saved = data.getCompound(Player.PERSISTED_NBT_TAG);
                CompoundTag flags = saved.getCompound(FLAGS);
                flags.putBoolean(key, on);
                saved.put(FLAGS, flags);
                data.put(Player.PERSISTED_NBT_TAG, saved);
                if (!on && !key.equals("pickup")) work.remove(p);
                p.sendSystemMessage(Component.literal("Insight " + key + " = " + on));
                return 1;
            })));
        }
        if (net.neoforged.fml.ModList.get().isLoaded("xpotato_core")) MetalCommands.add(root);
        event.getDispatcher().register(root);
    }

    private String kind(BlockState state) {
        if (state.is(DENY) || state.hasBlockEntity()) return "";
        if (state.is(Tags.Blocks.ORES) || state.is(ORES)) return "ore";
        if (state.is(BlockTags.LOGS) || state.is(LOGS)) return "tree";
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!names.get() || id.getNamespace().equals("minecraft")) return "";
        String path = id.getPath();
        if (path.endsWith("_ore") && state.is(BlockTags.MINEABLE_WITH_PICKAXE)) return "ore";
        if ((path.endsWith("_log") || path.endsWith("_stem")) && state.is(BlockTags.MINEABLE_WITH_AXE)) return "tree";
        return "";
    }

    private static boolean survival(ServerPlayer p) {
        return p.isAlive() && !p.isRemoved() && p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL;
    }

    private static boolean suitable(ItemStack tool, String key) {
        return !tool.isEmpty() && tool.canPerformAction(key.equals("ore") ? ItemAbilities.PICKAXE_DIG : ItemAbilities.AXE_DIG)
                && (!tool.isDamageableItem() || tool.getMaxDamage() - tool.getDamageValue() > 1);
    }

    private void drops(BlockDropsEvent event) {
        if (event.isCanceled() || !(event.getBreaker() instanceof ServerPlayer p) || !survival(p) || !p.isShiftKeyDown()
                || event.getLevel() != p.level() || work.containsKey(p) || limit.get() <= 1) return;
        var key = kind(event.getState());
        var tool = p.getMainHandItem();
        if (key.isEmpty() || !enabled(p,key) || !suitable(tool,key) || !tool.is(event.getTool().getItem())
                || !p.canInteractWithBlock(event.getPos(), 1)) return;
        work.put(p, new Batch(p, key, event.getPos().immutable(), event.getState().getBlock()));
    }

    private void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var batch = work.get(p);
        if (batch != null && !batch.step(p)) work.remove(p);
        if (survival(p) && (p.tickCount + p.getId()) % 5 == 0 && enabled(p,"pickup")) pickup(p);
    }

    private void pickup(ServerPlayer p) {
        var level = p.serverLevel();
        int r = radius.get();
        var items = new ArrayList<ItemEntity>(16);
        level.getEntities(EntityType.ITEM, p.getBoundingBox().inflate(r),
                it -> it.isAlive() && !it.hasPickUpDelay() && it.distanceToSqr(p) <= r*r, items, 16);
        for (var it : items) {
            if (!it.isAlive() || !level.hasChunksAt(BlockPos.min(p.blockPosition(),it.blockPosition()), BlockPos.max(p.blockPosition(),it.blockPosition()))) continue;
            var ray = new ClipContext(p.getEyePosition(), it.getBoundingBox().getCenter(),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p);
            if (level.clip(ray).getType() == HitResult.Type.MISS) it.playerTouch(p);
        }
    }

    private final class Batch {
        final String key;
        final Block block;
        final BlockPos root;
        final ItemStack tool;
        final net.minecraft.resources.ResourceKey<Level> dimension;
        final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        final Set<BlockPos> seen = new HashSet<>();
        int broken = 1;

        Batch(ServerPlayer p, String key, BlockPos root, Block block) {
            this.key = key;
            this.block = block;
            this.root = root;
            tool = p.getMainHandItem();
            dimension = p.level().dimension();
            seen.add(root);
            expand(root);
        }

        void expand(BlockPos pos) {
            for (int dy = key.equals("tree") ? 0 : -1; dy <= 1; dy++)
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++) {
                        if (key.equals("tree") && dy == 0 && Math.abs(dx) + Math.abs(dz) != 1) continue;
                        var next = pos.offset(dx,dy,dz);
                        if (seen.add(next)) queue.add(next);
                    }
        }

        boolean step(ServerPlayer p) {
            var level = p.serverLevel();
            if (!survival(p) || level.dimension() != dimension || !p.isShiftKeyDown() || !enabled(p,key)
                    || !level.isLoaded(root) || level.getBlockState(root).is(block)) return false;
            int attempts = 0;
            for (int checked = 0; checked < 64 && !queue.isEmpty() && attempts < 4 && broken < limit.get(); checked++) {
                if (p.getMainHandItem() != tool || !suitable(tool,key)) return false;
                var pos = queue.remove();
                if (!pos.closerToCenterThan(p.position(), 9) || !level.isLoaded(pos)
                        || !level.shouldTickBlocksAt(pos) || !level.mayInteract(p,pos)) continue;
                var state = level.getBlockState(pos);
                if (!state.is(block) || !kind(state).equals(key) || state.getDestroySpeed(level,pos) < 0
                        || !state.canHarvestBlock(level,pos,p)) continue;
                attempts++;
                // The live batch suppresses recursive drop events. Never generate drops ourselves.
                if (p.gameMode.destroyBlock(pos) && !level.getBlockState(pos).is(block)) {
                    broken++;
                    expand(pos);
                }
            }
            return !queue.isEmpty() && broken < limit.get();
        }
    }
}
