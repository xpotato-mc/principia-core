package dev.xpotato.mc.cultivation;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

/** A grafted, self-contained orchard tree. Growth never writes to neighbouring blocks. */
public final class DwarfAppleTree extends Block {
    private static final MapCodec<DwarfAppleTree> CODEC = simpleCodec(DwarfAppleTree::new);
    private static final int ESTABLISHED=4, BLOOM=8, RIPE=12;
    public static final IntegerProperty AGE=IntegerProperty.create("age",0,RIPE);
    private static final VoxelShape SAPLING=box(3,0,3,13,12,13);
    private static final VoxelShape TREE=box(1,0,1,15,16,15);

    DwarfAppleTree(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AGE,0));
    }

    @Override protected MapCodec<DwarfAppleTree> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(AGE);
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        return state.getValue(AGE)<ESTABLISHED ? SAPLING : TREE;
    }
    @Override protected boolean canSurvive(BlockState state,LevelReader level,BlockPos pos) {
        return level.getBlockState(pos.below()).is(BlockTags.DIRT);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var pos=context.getClickedPos();
        var level=context.getLevel();
        return level.isLoaded(pos) && level.isEmptyBlock(pos) && defaultBlockState().canSurvive(level,pos)
                ? defaultBlockState() : null;
    }
    @Override protected BlockState updateShape(BlockState state,Direction side,BlockState neighbour,
            LevelAccessor level,BlockPos pos,BlockPos other) {
        if (side==Direction.DOWN && !state.canSurvive(level,pos)) level.scheduleTick(pos,this,1);
        return state;
    }
    @Override protected void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {
        if (level.getBlockState(pos)==state && !state.canSurvive(level,pos)) level.destroyBlock(pos,true);
    }

    @Override protected boolean isRandomlyTicking(BlockState state) { return state.getValue(AGE)<RIPE; }
    @Override protected void randomTick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {
        int age=state.getValue(AGE);
        if (age>=RIPE || level.getBlockState(pos)!=state || !state.canSurvive(level,pos)
                || !level.isEmptyBlock(pos.above()) || level.getRawBrightness(pos,0)<9
                || !CommonHooks.canCropGrow(level,pos,state,true) || level.getBlockState(pos)!=state) return;
        int flags=(age+1)%4==0 ? Block.UPDATE_ALL : Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_NONE;
        if (level.setBlock(pos,state.setValue(AGE,age+1),flags)) CommonHooks.fireCropGrowPost(level,pos,state);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,
            Player player,BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || player.isSpectator()) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && server.getServer().isSameThread() && server.isLoaded(pos)
                && server.getBlockState(pos)==state && state.canSurvive(server,pos)) {
            int age=state.getValue(AGE);
            if (age==RIPE) {
                if (!player.mayBuild()) return InteractionResult.PASS;
                if (server.setBlock(pos,state.setValue(AGE,ESTABLISHED),Block.UPDATE_ALL))
                    player.getInventory().placeItemBackInInventory(new ItemStack(Items.APPLE));
            } else {
                String status=!server.isEmptyBlock(pos.above()) ? "space"
                        : server.getRawBrightness(pos,0)<9 ? "dark"
                        : age<BLOOM ? "growing" : "bloom";
                player.displayClientMessage(Component.translatable("cultivation.apple."+status),true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
