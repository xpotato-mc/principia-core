package dev.xpotato.mc.cultivation;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** One pre-planting dose, with no block entity, timer or effect on vanilla crops. */
public final class PaddySoil extends Block {
    private static final MapCodec<PaddySoil> CODEC=simpleCodec(PaddySoil::new);
    public static final BooleanProperty COMPOSTED=BooleanProperty.create("composted");

    PaddySoil(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(COMPOSTED,false));
    }

    @Override protected MapCodec<PaddySoil> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(COMPOSTED);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack held,BlockState state,Level level,
            BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit) {
        if (!held.is(CultivationMod.COMPOST.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel server && server.getServer().isSameThread()
                && !player.isSpectator() && player.mayBuild() && player.getItemInHand(hand)==held
                && server.isLoaded(pos) && server.shouldTickBlocksAt(pos) && server.getBlockState(pos)==state) {
            String key;
            if (state.getValue(COMPOSTED)) key="already";
            else if (!server.isEmptyBlock(pos.above())) key="before";
            else {
                if (!server.setBlock(pos,state.setValue(COMPOSTED,true),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE))
                    return ItemInteractionResult.FAIL;
                if (!player.isCreative()) held.shrink(1);
                key="applied";
            }
            player.displayClientMessage(Component.translatable("cultivation.compost."+key),true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
