package dev.xpotato.mc.paper;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/** Passive shaft, with no inventory or independent tick. */
public final class Windmill extends net.minecraft.world.level.block.BaseEntityBlock {
    public static final DirectionProperty OUTPUT=BlockStateProperties.HORIZONTAL_FACING;
    private static final MapCodec<Windmill> CODEC=simpleCodec(Windmill::new);
    Windmill(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(OUTPUT,Direction.NORTH));
    }
    @Override protected MapCodec<Windmill> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(OUTPUT); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var face=ctx.getClickedFace();
        return defaultBlockState().setValue(OUTPUT,face.getAxis().isHorizontal()
                ? face.getOpposite() : ctx.getHorizontalDirection());
    }
    @Override protected BlockState rotate(BlockState state,Rotation rotation) {
        return state.setValue(OUTPUT,rotation.rotate(state.getValue(OUTPUT)));
    }
    @Override protected BlockState mirror(BlockState state,Mirror mirror) {
        return rotate(state,mirror.getRotation(state.getValue(OUTPUT)));
    }

    @Override protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return net.minecraft.world.level.block.RenderShape.MODEL;
    }
    @Override public WindRotor newBlockEntity(BlockPos pos, BlockState state) {
        return new WindRotor(pos,state);
    }
}
