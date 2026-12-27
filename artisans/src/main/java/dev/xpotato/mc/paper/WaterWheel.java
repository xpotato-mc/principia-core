package dev.xpotato.mc.paper;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluids;

/** Passive, single-output shaft. Only the working machine samples it. */
public final class WaterWheel extends Block {
    public static final DirectionProperty OUTPUT=BlockStateProperties.HORIZONTAL_FACING;
    private static final MapCodec<WaterWheel> CODEC=simpleCodec(WaterWheel::new);
    WaterWheel(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(OUTPUT,Direction.NORTH));
    }
    @Override protected MapCodec<WaterWheel> codec() { return CODEC; }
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

    private static boolean active(ServerLevel level,BlockPos pos) {
        return level.isLoaded(pos) && level.shouldTickBlocksAt(pos);
    }
    private static int depth(ServerLevel level,BlockPos pos) {
        var water=level.getFluidState(pos);
        return water.is(Fluids.WATER) ? 8 : water.is(Fluids.FLOWING_WATER)
                && !water.getValue(FlowingFluid.FALLING) ? water.getAmount() : 0;
    }
    // A three-cell race must slope across the axle. Never ask a fluid for a
    // neighbour-derived flow vector outside the explicitly checked footprint.
    static boolean turns(ServerLevel level,BlockPos wheel,Direction axle) {
        var below=wheel.below();
        var left=below.relative(axle.getClockWise());
        var right=below.relative(axle.getCounterClockWise());
        if (!active(level,below) || !active(level,left) || !active(level,right)) return false;
        int mid=depth(level,below);
        if (mid==0 || mid==8) return false;
        int a=depth(level,left), b=depth(level,right);
        return a>0 && b>0 && Math.min(a,b)<mid && mid<Math.max(a,b);
    }
}
