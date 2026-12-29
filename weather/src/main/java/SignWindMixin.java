package net.xpotato.ambience.mixin;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HangingSignBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.xpotato.ambience.Suspension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntityRenderDispatcher.class)
abstract class SignWindMixin {
    @Inject(method="render",at=@At("HEAD"))
    private void ambience$start(BlockEntity tile,float f,PoseStack pose,MultiBufferSource buffers,CallbackInfo ci){
        if(tile instanceof HangingSignBlockEntity){
            pose.pushPose();
            Suspension.sign(tile.getBlockPos(),pose,f);
        }
    }
    @Inject(method="render",at=@At("RETURN"))
    private void ambience$end(BlockEntity tile,float f,PoseStack pose,MultiBufferSource buffers,CallbackInfo ci){
        if(tile instanceof HangingSignBlockEntity)pose.popPose();
    }
}
