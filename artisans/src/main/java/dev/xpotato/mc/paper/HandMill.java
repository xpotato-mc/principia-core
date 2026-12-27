package dev.xpotato.mc.paper;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Existing mills start empty. No block entity, per-frame scan or offline catch-up. */
public final class HandMill extends Block {
    private static final MapCodec<HandMill> CODEC=simpleCodec(HandMill::new);
    private static final ResourceLocation PADDY=ResourceLocation.fromNamespaceAndPath("principia_cultivation","paddy");
    public static final IntegerProperty LOADS=IntegerProperty.create("loads",0,MillRun.CAPACITY);
    public static final IntegerProperty STROKES=IntegerProperty.create("strokes",0,MillRun.CAPACITY*MillRun.PER_LOAD);

    HandMill(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LOADS,0).setValue(STROKES,0));
    }
    @Override protected MapCodec<HandMill> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        b.add(LOADS,STROKES);
    }

    private static MillRun read(BlockState state) {
        int loads=state.getValue(LOADS), strokes=state.getValue(STROKES);
        return strokes>loads*MillRun.PER_LOAD ? null : new MillRun(loads,strokes);
    }
    private static boolean write(ServerLevel level,BlockPos pos,BlockState state,MillRun run) {
        return level.getBlockState(pos)==state && level.setBlock(pos,
                state.setValue(LOADS,run.loads()).setValue(STROKES,run.strokes()),Block.UPDATE_CLIENTS);
    }

    @Override protected void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {
        var run=read(state);
        if (run==null || !run.pending() || level.getBlockState(pos)!=state) return;
        var next=run.advance(WorkshopDrive.sample(level,pos,true)==WorkshopDrive.RUNNING);
        if (next!=run && !write(level,pos,state,next)) return;
        if (next.pending()) level.scheduleTick(pos,this,MillRun.INTERVAL);
    }

    private static void give(Player player,MillRun run) {
        var inventory=player.getInventory();
        if (run.rice()>0) {
            inventory.placeItemBackInInventory(new ItemStack(PaperMod.WHITE_RICE.get(),run.rice()));
            inventory.placeItemBackInInventory(new ItemStack(PaperMod.BRAN.get(),run.bran()));
        }
        if (run.paddy()>0) inventory.placeItemBackInInventory(
                new ItemStack(BuiltInRegistries.ITEM.get(PADDY),run.paddy()));
    }
    private static void status(Player player,MillRun run,WorkshopDrive drive) {
        String key=!run.pending() ? "ready" : switch (drive) {
            case RUNNING -> "working";
            case WIND -> "wind";
            case UNKNOWN -> "unknown";
            case MANUAL -> "detached";
            case STOPPED -> "stopped";
            case BLOCKED -> "blocked";
            case ALIGNING -> "aligning";
            case CALM -> "calm";
            case BRAKE -> "brake";
            case UNAVAILABLE -> "unavailable";
        };
        player.displayClientMessage(Component.translatable("mill.xpotato_paper."+key,run.completed(),run.loads()),true);
    }
    private static boolean valid(ServerLevel level,BlockPos pos,BlockState state,Player player) {
        return level.getServer().isSameThread() && !player.isSpectator() && level.isLoaded(pos)
                && level.shouldTickBlocksAt(pos) && level.getBlockState(pos)==state && level.mayInteract(player,pos);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,
            Player player,BlockHitResult hit) {
        if (level instanceof ServerLevel server && valid(server,pos,state,player)) {
            var run=read(state);
            if (run==null || run.loads()==0) player.displayClientMessage(Component.translatable("mill.xpotato_paper.help"),true);
            else if (!player.getMainHandItem().isEmpty() || (run.pending() && !player.isShiftKeyDown()))
                status(player,run,WorkshopDrive.sample(server,pos));
            else if (run.pending() && !BuiltInRegistries.ITEM.containsKey(PADDY))
                player.displayClientMessage(Component.translatable("mill.xpotato_paper.missing"),true);
            else if (write(server,pos,state,MillRun.EMPTY)) {
                WorkshopDrive.reset(server,pos);
                give(player,run);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack held,BlockState state,Level level,
            BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit) {
        if (hand!=InteractionHand.MAIN_HAND || !PADDY.equals(BuiltInRegistries.ITEM.getKey(held.getItem())))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel server && valid(server,pos,state,player) && player.getMainHandItem()==held) {
            var existing=read(state);
            var drive=WorkshopDrive.sample(server,pos);
            if (existing==null || held.getCount()<3 || !held.getComponentsPatch().isEmpty()) {
                player.displayClientMessage(Component.translatable("mill.xpotato_paper.help"),true);
            } else if (existing.loads()>0) {
                status(player,existing,drive);
            } else if (drive==WorkshopDrive.MANUAL) {
                if (!player.isCreative()) held.shrink(3);
                give(player,new MillRun(1,MillRun.PER_LOAD));
            } else if (drive!=WorkshopDrive.RUNNING && drive!=WorkshopDrive.WIND) {
                status(player,MillRun.load(held.getCount()),drive);
            } else {
                var run=MillRun.load(held.getCount());
                if (write(server,pos,state,run)) {
                    WorkshopDrive.reset(server,pos);
                    if (!player.isCreative()) held.shrink(run.paddy());
                    server.scheduleTick(pos,this,MillRun.INTERVAL);
                    status(player,run,drive);
                }
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
        if (level instanceof ServerLevel server && !next.is(this)) {
            WorkshopDrive.reset(server,pos);
            var run=read(state);
            if (run!=null && run.completed()>0) {
                popResource(level,pos,new ItemStack(PaperMod.WHITE_RICE.get(),run.rice()));
                popResource(level,pos,new ItemStack(PaperMod.BRAN.get(),run.bran()));
            }
            if (run!=null && run.paddy()>0 && BuiltInRegistries.ITEM.containsKey(PADDY))
                popResource(level,pos,new ItemStack(BuiltInRegistries.ITEM.get(PADDY),run.paddy()));
        }
        super.onRemove(state,level,pos,next,moving);
    }
}
