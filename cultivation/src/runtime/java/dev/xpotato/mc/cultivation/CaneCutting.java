package dev.xpotato.mc.cultivation;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.CommonHooks;

/** A temporary ground crop. Vanilla handles the entire life of the resulting stalk. */
public final class CaneCutting extends Block {
    private static final MapCodec<CaneCutting> CODEC = simpleCodec(CaneCutting::new);
    static final BooleanProperty ROOTED = BooleanProperty.create("rooted");
    static final IntegerProperty PROGRESS = IntegerProperty.create("progress", 0, 7);
    private static final VoxelShape BUD = Block.box(2, 0, 2, 14, 6, 14);
    private static final VoxelShape SHOOT = Block.box(2, 0, 2, 14, 12, 14);

    CaneCutting(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ROOTED, false).setValue(PROGRESS, 0));
    }

    @Override public MapCodec<CaneCutting> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ROOTED, PROGRESS);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(ROOTED) ? SHOOT : BUD;
    }

    private static Crop.Site site(LevelReader level, BlockPos pos) {
        // Vanilla probes the four neighbours of the soil. Do not query it across an unloaded edge.
        int x = pos.getX(), z = pos.getZ();
        if ((x & 15) == 0 && !level.hasChunkAt(x - 1, z)
                || (x & 15) == 15 && !level.hasChunkAt(x + 1, z)
                || (z & 15) == 0 && !level.hasChunkAt(x, z - 1)
                || (z & 15) == 15 && !level.hasChunkAt(x, z + 1)) return Crop.Site.UNKNOWN;
        if (level.getBlockState(pos.below()).is(Blocks.SUGAR_CANE)) return Crop.Site.INVALID;
        return Blocks.SUGAR_CANE.defaultBlockState().canSurvive(level, pos)
                ? Crop.Site.CANE_GROUND : Crop.Site.INVALID;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (!level.isLoaded(pos) || !level.isEmptyBlock(pos)) return null;
        return Crop.plant(Crop.Seed.BUD_CUTTING, site(level, pos), true).isPresent() ? defaultBlockState() : null;
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return site(level, pos) != Crop.Site.INVALID;
    }

    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour,
            LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (direction == Direction.DOWN && !state.canSurvive(level, pos)) level.scheduleTick(pos, this, 1);
        return state;
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockState(pos) == state && !state.canSurvive(level, pos)) level.destroyBlock(pos, true);
    }

    @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockState(pos) != state) return;
        var ground = site(level, pos);
        if (ground == Crop.Site.UNKNOWN) return;
        if (ground == Crop.Site.INVALID) {
            level.destroyBlock(pos, true); // Only the block loot table returns the cutting.
            return;
        }
        if (!CommonHooks.canCropGrow(level, pos, state, true) || level.getBlockState(pos) != state) return;
        var crop = Crop.restore(state.getValue(ROOTED) ? Crop.Stage.ROOTED : Crop.Stage.PLANTED, state.getValue(PROGRESS));
        var effect = crop.apply(ground, Crop.Event.GROWTH_SUCCESS);
        boolean mature = effect == Crop.Effect.REPLACE_WITH_VANILLA_CANE_AGE_0;
        var next = mature ? Blocks.SUGAR_CANE.defaultBlockState()
                : state.setValue(ROOTED, crop.stage() == Crop.Stage.ROOTED).setValue(PROGRESS, crop.progress());
        // Only the new shoot and mature stalk need client packets. Internal progress is server-owned.
        int flags = mature ? Block.UPDATE_ALL : Block.UPDATE_KNOWN_SHAPE
                | (state.getValue(ROOTED) != next.getValue(ROOTED) ? Block.UPDATE_CLIENTS : Block.UPDATE_NONE);
        if (level.setBlock(pos, next, flags))
            CommonHooks.fireCropGrowPost(level, pos, state);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            var key = switch (site(level, pos)) {
                case UNKNOWN -> "cultivation.cane.wait";
                case INVALID -> "cultivation.cane.invalid";
                default -> state.getValue(ROOTED) ? "cultivation.cane.rooted" : "cultivation.cane.planted";
            };
            player.displayClientMessage(Component.translatable(key), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
