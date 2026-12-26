package dev.xpotato.mc.insight;

import com.mojang.brigadier.arguments.BoolArgumentType;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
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
import net.minecraft.world.level.*;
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
    private static final TagKey<Block> STONES = tag("stones"), ORES = tag("ores"), LOGS = tag("logs"), DENY = tag("excluded");
    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ID, path));
    }
    private final ModConfigSpec.BooleanValue names;
    private final ModConfigSpec.IntValue limit, radius;
    private final Map<String, ModConfigSpec.BooleanValue> allowed = new LinkedHashMap<>();
    private final Map<ServerPlayer, Batch> work = new WeakHashMap<>();

    private static final Map<ServerPlayer,Integer> held = new WeakHashMap<>();

    public static void hold(ServerPlayer p, boolean down) {
        if (down) held.put(p,p.tickCount);
        else held.remove(p);
    }

    private static boolean active(ServerPlayer p) {
        var start = held.get(p);
        return start != null && p.tickCount-start < 12 && !p.isShiftKeyDown() && survival(p);
    }

    public Insight(ModContainer container, net.neoforged.bus.api.IEventBus bus) {
        Placed.register(bus);
        bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional()
                .playToServer(Action.TYPE, Action.CODEC, (a,c) -> hold((ServerPlayer)c.player(),a.held()))
                .playToClient(Action.Fall.TYPE, Action.Fall.CODEC, (f,c) -> Action.Fall.display.accept(f)));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.EntityPlaceEvent e) -> {
            if (!(e.getLevel() instanceof ServerLevel l) || !(e.getEntity() instanceof Player)) return;
            if (e instanceof BlockEvent.EntityMultiPlaceEvent multi) {
                for (var snap : multi.getReplacedBlockSnapshots())
                    Placed.mark(l,snap.getPos(),!kind(snap.getCurrentState()).isEmpty());
            } else Placed.mark(l,e.getPos(),!kind(e.getPlacedBlock()).isEmpty());
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent e) -> {
            if (e.getLevel() instanceof ServerLevel l && e.getPlayer().isCreative()) Placed.mark(l,e.getPos(),false);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) { stop(p); held.remove(p); }
        });
        var config = new ModConfigSpec.Builder();
        for (String name : List.of("ore", "stone", "tree", "pickup")) allowed.put(name, config.define(name, true));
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
                if (!on && !key.equals("pickup")) stop(p);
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
        if (state.is(STONES) || state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE)
                || state.is(Blocks.ANDESITE) || state.is(Blocks.DIORITE) || state.is(Blocks.GRANITE)
                || state.is(Blocks.TUFF)) return "stone";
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
        return !tool.isEmpty() && tool.canPerformAction(key.equals("tree") ? ItemAbilities.AXE_DIG : ItemAbilities.PICKAXE_DIG)
                && (!tool.isDamageableItem() || tool.getMaxDamage() - tool.getDamageValue() > 1);
    }

    private void drops(BlockDropsEvent event) {
        if (event.isCanceled()) return;
        var l = event.getLevel();
        if (Placed.has(l,event.getPos())) {
            Placed.mark(l,event.getPos(),false);
            return;
        }
        if (!(event.getBreaker() instanceof ServerPlayer p) || !active(p)
                || l != p.level() || work.containsKey(p) || limit.get() <= 1) return;
        var key = kind(event.getState());
        var tool = p.getMainHandItem();
        if (key.isEmpty() || !enabled(p,key) || !suitable(tool,key) || !tool.is(event.getTool().getItem())
                || !p.canInteractWithBlock(event.getPos(), 1)) return;
        var root = event.getPos().immutable();
        if (underfoot(p,root)) return;
        var batch = new Batch(p,key,root,event.getState());
        if (!batch.tree || batch.trunk(p)) work.put(p,batch);
    }

    private static boolean underfoot(ServerPlayer p, BlockPos pos) {
        return pos.getY() < p.getY() && p.getBoundingBox().move(0,pos.getY()-p.getY(),0)
                .intersects(new net.minecraft.world.phys.AABB(pos));
    }

    private void stop(ServerPlayer p) {
        var batch = work.remove(p);
        if (batch != null) batch.clear(p);
    }

    private void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var batch = work.get(p);
        if (batch != null && !batch.step(p)) stop(p);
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

    private static int grade(ItemStack tool) {
        if (!(tool.getItem() instanceof TieredItem t)) return 1;
        var tier = t.getTier();
        if (tier == Tiers.NETHERITE) return 4;
        if (tier == Tiers.DIAMOND) return 3;
        if (tier == Tiers.IRON) return 2;
        if (tier == Tiers.WOOD || tier == Tiers.GOLD) return 0;
        return tier.getUses() >= 1500 ? 3 : tier.getUses() >= 250 ? 2 : 1;
    }

    private static boolean foliage(BlockState state) {
        return state.is(BlockTags.LEAVES) && !state.is(DENY) && !state.hasBlockEntity()
                && state.hasProperty(LeavesBlock.PERSISTENT) && !state.getValue(LeavesBlock.PERSISTENT)
                && state.hasProperty(LeavesBlock.DISTANCE);
    }

    private final class Batch {
        final String key;
        final boolean tree;
        final BlockState original;
        final BlockPos root;
        final ItemStack tool;
        final net.minecraft.resources.ResourceKey<Level> dimension;
        final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        final Set<BlockPos> seen = new HashSet<>();
        final int cap, reach;
        int broken = 1, stage, height;
        BlockPos pending;

        Batch(ServerPlayer p, String key, BlockPos root, BlockState state) {
            this.key = key;
            tree = key.equals("tree");
            original = state;
            this.root = root;
            tool = p.getMainHandItem();
            dimension = p.level().dimension();
            int g = grade(tool);
            reach = tree ? 6+2*g : 3+g;
            cap = Math.min(limit.get(),tree ? 5+2*g : key.equals("stone") ? 3+2*g : 4<<g);
            seen.add(root);
            if (!tree) expand(root);
        }

        // Reject uncertain shapes before removing any extra logs. Never follow a beam or a second trunk.
        boolean trunk(ServerPlayer p) {
            var l = p.serverLevel();
            if (!l.isLoaded(root.below()) || !l.getBlockState(root.below()).is(BlockTags.DIRT)
                    || original.hasProperty(BlockStateProperties.AXIS)
                    && original.getValue(BlockStateProperties.AXIS)!=Direction.Axis.Y) return false;
            int crown = 0;
            for (int i=0;i<=cap;i++) {
                var pos = root.above(i);
                if (!l.isLoaded(pos)) return false;
                if (i>0) {
                    var state = l.getBlockState(pos);
                    if (foliage(state)) {
                        height = i;
                        return i>=3 && crown>=3;
                    }
                    if (i==cap || state!=original || !safe(p,pos)) return false;
                    queue.add(pos);
                }
                crown = 0;
                for (var d : Direction.Plane.HORIZONTAL) {
                    var next = pos.relative(d);
                    if (!l.isLoaded(next)) return false;
                    var side = l.getBlockState(next);
                    if (kind(side).equals("tree") || side.is(BlockTags.PLANKS)) return false;
                    if (foliage(side)) crown++;
                }
            }
            return false;
        }

        boolean safe(ServerPlayer p, BlockPos pos) {
            var l = p.serverLevel();
            return !underfoot(p,pos) && pos.closerToCenterThan(p.position(),reach)
                    && l.isLoaded(pos) && l.shouldTickBlocksAt(pos) && !Placed.has(l,pos) && l.mayInteract(p,pos);
        }

        void expand(BlockPos pos) {
            if (key.equals("ore")) {
                for (int dy=-1;dy<=1;dy++)
                    for (int dx=-1;dx<=1;dx++)
                        for (int dz=-1;dz<=1;dz++) offer(pos.offset(dx,dy,dz));
            } else for (var d : Direction.values()) offer(pos.relative(d));
        }

        void offer(BlockPos next) {
            if (seen.add(next)) queue.add(next);
        }

        void clear(ServerPlayer p) {
            if (pending == null) return;
            var level = p.serverLevel().getServer().getLevel(dimension);
            if (level!=null) level.destroyBlockProgress(~p.getId(),pending,-1);
            pending = null;
        }

        boolean mine(ServerPlayer p) {
            var l = p.serverLevel();
            for (int i=0;i<64;i++) {
                if (pending == null) {
                    if (queue.isEmpty()) return false;
                    var next = queue.remove();
                    if (!l.isLoaded(next) || !l.getBlockState(next).is(original.getBlock())) continue;
                    pending = next;
                    stage = 0;
                }
                var pos = pending;
                if (!safe(p,pos)) { clear(p); continue; }
                var s = l.getBlockState(pos);
                if (!s.is(original.getBlock()) || !kind(s).equals(key) || s.getDestroySpeed(l,pos)<0
                        || !s.canHarvestBlock(l,pos,p)) { clear(p); continue; }
                if (stage<3) {
                    l.destroyBlockProgress(~p.getId(),pos,1+4*stage);
                    if (stage++==0) {
                        l.playSound(null,pos,s.getSoundType(l,pos,p).getHitSound(),SoundSource.BLOCKS,0.55f,1.1f);
                        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,s),
                                pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5,6,0.35,0.35,0.35,0.03);
                    }
                    return true;
                }
                clear(p);
                if (p.gameMode.destroyBlock(pos) && !l.getBlockState(pos).is(s.getBlock())) {
                    if (++broken>=Math.min(cap,limit.get())) return false;
                    expand(pos);
                }
                break;
            }
            return !queue.isEmpty();
        }

        boolean dropLeaf(ServerPlayer p, BlockPos pos, BlockState state) {
            var l = p.serverLevel();
            var silk = l.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH);
            if (tool.getEnchantmentLevel(silk)>0) return p.gameMode.destroyBlock(pos);
            // Ordinary decay uses empty-tool loot, only after NeoForge and area protection agree.
            return !CommonHooks.fireBlockBreak(l,p.gameMode.getGameModeForPlayer(),p,pos,state).isCanceled()
                    && valid(p) && l.getBlockState(pos)==state && l.destroyBlock(pos,true,p);
        }

        boolean fell(ServerPlayer p) {
            var l = p.serverLevel();
            if (broken<height) {
                if (height>limit.get()) return false;
                for (int n=0;n<4 && broken<height;n++) {
                    var pos = queue.remove();
                    if (!valid(p) || !safe(p,pos) || l.getBlockState(pos)!=original || !key.equals(kind(original))
                            || original.getDestroySpeed(l,pos)<0 || !original.canHarvestBlock(l,pos,p)
                            || !p.gameMode.destroyBlock(pos) || l.getBlockState(pos).is(original.getBlock())) return false;
                    broken++;
                }
                if (broken<height) return true;
                var fall = new Action.Fall(root,original,height,p.getDirection());
                for (var viewer : l.players())
                    if (root.closerToCenterThan(viewer.position(),48) && viewer.connection.hasChannel(Action.Fall.TYPE))
                        PacketDistributor.sendToPlayer(viewer,fall);
                for (int i=1;i<height;i++) expand(root.above(i));
                return true;
            }
            // Wait for vanilla support distances to propagate and for the visual trunk to land.
            if (++stage<14) return true;
            int attempts = 0;
            for (int i=0;i<64 && !queue.isEmpty() && attempts<6;i++) {
                var pos = queue.remove();
                if (!l.isLoaded(pos)) continue;
                var s = l.getBlockState(pos);
                if (!foliage(s) || s.getValue(LeavesBlock.DISTANCE)!=LeavesBlock.DECAY_DISTANCE
                        || !safe(p,pos) || !s.canHarvestBlock(l,pos,p) || s.getDestroySpeed(l,pos)<0) continue;
                if (!valid(p)) return false;
                attempts++;
                if (dropLeaf(p,pos,s) && !l.getBlockState(pos).is(s.getBlock())) {
                    if (++broken>=height+128) return false;
                    expand(pos);
                }
            }
            return !queue.isEmpty();
        }

        boolean valid(ServerPlayer p) {
            var l = p.serverLevel();
            return active(p) && l.dimension()==dimension && enabled(p,key) && p.getMainHandItem()==tool
                    && suitable(tool,key) && l.isLoaded(root) && !l.getBlockState(root).is(original.getBlock());
        }

        boolean step(ServerPlayer p) {
            return valid(p) && (tree ? fell(p) : broken<limit.get() && mine(p));
        }
    }
}
