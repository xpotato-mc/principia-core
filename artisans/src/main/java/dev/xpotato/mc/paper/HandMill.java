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

/** One manual turn. No ticker or stock to duplicate across chunk boundaries. */
public final class HandMill extends Block {
    private static final MapCodec<HandMill> CODEC=simpleCodec(HandMill::new);
    private static final ResourceLocation PADDY=ResourceLocation.fromNamespaceAndPath("principia_cultivation","paddy");

    HandMill(Properties properties) { super(properties); }
    @Override protected MapCodec<HandMill> codec() { return CODEC; }

    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,
            Player player,BlockHitResult hit) {
        if (!level.isClientSide) player.displayClientMessage(Component.translatable("mill.xpotato_paper.help"),true);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack held,BlockState state,Level level,
            BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit) {
        if (hand!=InteractionHand.MAIN_HAND || !PADDY.equals(BuiltInRegistries.ITEM.getKey(held.getItem())))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel server && server.getServer().isSameThread() && !player.isSpectator()
                && server.isLoaded(pos) && server.shouldTickBlocksAt(pos) && server.getBlockState(pos)==state
                && server.mayInteract(player,pos) && player.getMainHandItem()==held) {
            if (held.getCount()<3 || !held.getComponentsPatch().isEmpty()) {
                player.displayClientMessage(Component.translatable("mill.xpotato_paper.help"),true);
            } else {
                if (!player.isCreative()) held.shrink(3);
                player.getInventory().placeItemBackInInventory(new ItemStack(PaperMod.WHITE_RICE.get(),2));
                player.getInventory().placeItemBackInInventory(new ItemStack(PaperMod.BRAN.get()));
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
