package com.cloakcraft.mixin;

import com.cloakcraft.render.LocalRenderContext;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Supports {@link com.cloakcraft.config.WearMode#HIDE_ELYTRA_ON_GROUND} by hiding
 * the local player's elytra wings while walking and revealing them the moment they glide.
 */
@Mixin(WingsLayer.class)
public abstract class WingsLayerMixin {
    @Inject(method = "submit", at = @At("HEAD"), cancellable = true)
    private void cloakcraft$smartHideElytraOnGround(
        PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector,
        int packedLight,
        HumanoidRenderState renderState,
        float yRot,
        float xRot,
        CallbackInfo ci
    ) {
        if (renderState instanceof AvatarRenderState avatarState
            && LocalRenderContext.shouldHideElytra(avatarState)) {
            ci.cancel();
        }
    }
}
