package dev.xpotato.mc.cultivation;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.CommonHooks;

public final class RicePlant extends Block {
    private static final MapCodec<RicePlant> CODEC = simpleCodec(RicePlant::new);
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 12);
    private static final Crop.Stage[] STAGES = {
        Crop.Stage.SEEDLING, Crop.Stage.TILLERING, Crop.Stage.HEADING, Crop.Stage.RIPE
    };
    private static final VoxelShape[] SHAPES = {
        box(5,0,5,11,5,11), box(3,0,3,13,9,13), box(2,0,2,14,14,14), box(1,0,1,15,16,15)
    };

    RicePlant(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(AGE,0));
    }

    @Override protected MapCodec<RicePlant> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(AGE);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(AGE)/4];
    }
    @Override protected boolean isRandomlyTicking(BlockState state) { return state.getValue(AGE)<12; }

    public static Crop.Site site(LevelReader level, BlockPos pos) {
        var bed=pos.below();
        if (!level.hasChunkAt(bed)) return Crop.Site.UNKNOWN;
        if (!level.getBlockState(bed).is(CultivationMod.FIELD.get())) return Crop.Site.INVALID;
        boolean unknown=false;
        for (var side:Direction.Plane.HORIZONTAL) {
            var water=bed.relative(side);
            if (!level.hasChunkAt(water)) unknown=true;
            else if (level.getFluidState(water).is(FluidTags.WATER)) return Crop.Site.WET_PADDY;
        }
        return unknown ? Crop.Site.UNKNOWN : Crop.Site.DRY_PADDY;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var level=context.getLevel();
        var pos=context.getClickedPos();
        if (!level.isLoaded(pos) || !level.isEmptyBlock(pos)) return null;
        return Crop.plant(Crop.Seed.PADDY,site(level,pos),true).isPresent() ? defaultBlockState() : null;
    }

    @Override protected boolean canSurvive(BlockState state,LevelReader level,BlockPos pos) {
        return level.getBlockState(pos.below()).is(CultivationMod.FIELD.get());
    }
    @Override protected BlockState updateShape(BlockState state,Direction side,BlockState neighbour,
            LevelAccessor level,BlockPos pos,BlockPos other) {
        if (side==Direction.DOWN && !state.canSurvive(level,pos)) level.scheduleTick(pos,this,1);
        return state;
    }
    @Override protected void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {
        if (level.getBlockState(pos)==state && !state.canSurvive(level,pos)) level.destroyBlock(pos,true);
    }
    @Override protected void randomTick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {
        int age=state.getValue(AGE);
        if (age==12 || level.getBlockState(pos)!=state || site(level,pos)!=Crop.Site.WET_PADDY
                || level.getRawBrightness(pos,0)<9 || !CommonHooks.canCropGrow(level,pos,state,true)
                || level.getBlockState(pos)!=state) return;
        var crop=Crop.restore(STAGES[age/4],age%4);
        // Read the soil again only on establishment. A vetoed, stale or dry tick uses no dose.
        var bed=pos.below();
        var soil=age==0 ? level.getBlockState(bed) : null;
        boolean fed=soil!=null && soil.is(CultivationMod.FIELD.get()) && soil.getValue(PaddySoil.COMPOSTED);
        int steps=crop.growIrrigatedRice(fed);
        boolean transition=crop.stage()!=STAGES[age/4];
        int flags=transition ? Block.UPDATE_ALL : Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_NONE;
        if (!level.setBlock(pos,state.setValue(AGE,age+steps),flags)) return;
        if (fed && level.getBlockState(bed)==soil)
            level.setBlock(bed,soil.setValue(PaddySoil.COMPOSTED,false),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        CommonHooks.fireCropGrowPost(level,pos,state);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,
            Player player,BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            int stage=state.getValue(AGE)/4;
            String hint=stage==3 ? "ripe" : switch(site(level,pos)) {
                case WET_PADDY -> level.getRawBrightness(pos,0)<9 ? "dark" : "stage"+stage;
                case UNKNOWN -> "wait";
                default -> "dry";
            };
            player.displayClientMessage(Component.translatable("cultivation.rice."+hint),true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
