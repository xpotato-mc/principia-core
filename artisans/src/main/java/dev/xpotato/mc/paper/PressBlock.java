package dev.xpotato.mc.paper;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class PressBlock extends Block {
    private static final IntegerProperty PENDING = IntegerProperty.create("pending", 0, 4);
    private static final MapCodec<PressBlock> CODEC = simpleCodec(PressBlock::new);

    PressBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PENDING, 0));
    }

    @Override protected MapCodec<PressBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PENDING);
    }

    public static Component status(BlockState state) {
        return Component.translatable("press.xpotato_paper." + state.getValue(PENDING));
    }

    private static ItemStack output(PressBatch batch) {
        return new ItemStack(switch (batch.product) {
            case JUICE -> PaperMod.CANE_JUICE.get();
            case BAGASSE -> PaperMod.BAGASSE.get();
            case SUGAR -> Items.SUGAR;
            case MOLASSES -> PaperMod.MOLASSES.get();
        }, batch.count);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || held.isEmpty())
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        interact(state, level, pos, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        interact(state, level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void interact(BlockState state, Level level, BlockPos pos, Player player) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread() || player.isSpectator()
                || !server.isLoaded(pos) || !server.shouldTickBlocksAt(pos) || server.getBlockState(pos) != state) return;
        var batch = PressBatch.read(state.getValue(PENDING));
        var held = player.getMainHandItem();
        var input = held.is(Items.SUGAR_CANE) ? PressBatch.Input.CANE
                : held.is(PaperMod.CANE_JUICE.get()) ? PressBatch.Input.JUICE : null;
        boolean take = held.isEmpty() && batch != PressBatch.EMPTY;
        var next = take ? batch.rest : batch.start(held.getComponentsPatch().isEmpty() ? input : null, held.getCount());
        if (next != batch) {
            var updated = state.setValue(PENDING, next.id);
            if (!server.setBlock(pos, updated, Block.UPDATE_CLIENTS)) return;
            if (take) player.setItemInHand(InteractionHand.MAIN_HAND, output(batch));
            else if (!player.isCreative()) held.shrink(input.cost);
            state = updated;
        }
        player.displayClientMessage(status(state), true);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!level.isClientSide && !next.is(this)) {
            for (var batch = PressBatch.read(state.getValue(PENDING)); batch != PressBatch.EMPTY; batch = batch.rest)
                popResource(level, pos, output(batch));
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
