package dev.xpotato.mc.ferment;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class CaskBlock extends Block {
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, CaskCycle.READY);
    private static final MapCodec<CaskBlock> CODEC = simpleCodec(CaskBlock::new);

    CaskBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(STAGE, 0));
    }
    @Override protected MapCodec<CaskBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int current = state.getValue(STAGE);
        int next = CaskCycle.step(current, level.shouldTickBlocksAt(pos));
        if (current == 0 || current == CaskCycle.READY || level.getBlockState(pos) != state) return;
        if (next != current && !level.setBlock(pos, state.setValue(STAGE,next), Block.UPDATE_CLIENTS)) return;
        if (next < CaskCycle.READY) level.scheduleTick(pos, this, CaskCycle.INTERVAL);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || held.isEmpty())
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (held == player.getMainHandItem()) interact(state,level,pos,player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        interact(state,level,pos,player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void interact(BlockState state, Level level, BlockPos pos, Player player) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread() || player.isSpectator()
                || !server.isLoaded(pos) || !server.shouldTickBlocksAt(pos) || server.getBlockState(pos) != state) return;
        int stage = state.getValue(STAGE);
        var held = player.getMainHandItem();
        if (stage == 0 && held.is(FermentMod.MASH.get()) && held.getComponentsPatch().isEmpty()) {
            // A just-broken predecessor may still have a scheduled tick at this position.
            if (server.getBlockTicks().hasScheduledTick(pos,this)) {
                player.displayClientMessage(Component.translatable("cask.principia_ferment.wait"),true);
                return;
            }
            if (!server.setBlock(pos,state.setValue(STAGE,1),Block.UPDATE_CLIENTS)) return;
            if (!player.isCreative()) held.shrink(1);
            server.scheduleTick(pos,this,CaskCycle.INTERVAL);
            stage = 1;
        } else if (stage == CaskCycle.READY && held.isEmpty()) {
            if (!server.setBlock(pos,defaultBlockState(),Block.UPDATE_CLIENTS)) return;
            player.setItemInHand(InteractionHand.MAIN_HAND,FermentMod.BASE.get().getDefaultInstance());
            return;
        }
        String key = stage == 0 ? "empty" : stage == CaskCycle.READY ? "ready" : "working";
        player.displayClientMessage(Component.translatable("cask.principia_ferment."+key,
                CaskCycle.READY-stage), true);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        int stage = state.getValue(STAGE);
        if (!level.isClientSide && !next.is(this) && stage != 0) {
            var item = stage == CaskCycle.READY ? FermentMod.BASE : FermentMod.MASH;
            popResource(level,pos,item.get().getDefaultInstance());
        }
        super.onRemove(state,level,pos,next,moving);
    }
}
