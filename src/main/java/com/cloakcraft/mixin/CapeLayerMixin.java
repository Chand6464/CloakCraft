package com.cloakcraft.mixin;

import com.cloakcraft.CloakCraftClient;
import com.cloakcraft.render.LocalRenderContext;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Allows the local player's cape to render simultaneously with an equipped elytra
 * (based on the configured {@link com.cloakcraft.config.WearMode}) and applies a subtle
 * configurable depth offset when both are visible to prevent Z-fighting.
 */
@Mixin(CapeLayer.class)
public abstract class CapeLayerMixin {
    @Unique
    private static final ThreadLocal<AvatarRenderState> CLOAKCRAFT_STATE = new ThreadLocal<>();
    @Unique
    private static final ThreadLocal<Boolean> CLOAKCRAFT_PUSHED = ThreadLocal.withInitial(() -> Boolean.FALSE);
    @Unique
    private static final ThreadLocal<Boolean> CLOAKCRAFT_CHECKING_WINGS = ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Shadow
    private boolean hasLayer(ItemStack itemStack, EquipmentClientInfo.LayerType layerType) {
        throw new AssertionError();
    }

    @Inject(method = "submit", at = @At("HEAD"))
    private void cloakcraft$beforeSubmitCape(
        PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector,
        int packedLight,
        AvatarRenderState renderState,
        float yRot,
        float xRot,
        CallbackInfo ci
    ) {
        CLOAKCRAFT_STATE.set(renderState);
        CLOAKCRAFT_PUSHED.set(Boolean.FALSE);

        if (!LocalRenderContext.shouldAllowCapeWithElytra(renderState)) {
            return;
        }
        // Only offset depth when the elytra is BOTH equipped AND actually visible alongside the cape
        if (LocalRenderContext.shouldHideElytra(renderState)) {
            return;
        }

        boolean wearingWings;
        CLOAKCRAFT_CHECKING_WINGS.set(Boolean.TRUE);
        try {
            wearingWings = this.hasLayer(renderState.chestEquipment, EquipmentClientInfo.LayerType.WINGS);
        } finally {
            CLOAKCRAFT_CHECKING_WINGS.set(Boolean.FALSE);
        }

        float offset = CloakCraftClient.config().capeOffsetWithElytra;
        if (wearingWings && offset > 0.0001F) {
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.0F, offset);
            CLOAKCRAFT_PUSHED.set(Boolean.TRUE);
        }
    }

    @Inject(method = "submit", at = @At("RETURN"))
    private void cloakcraft$afterSubmitCape(
        PoseStack poseStack,
        SubmitNodeCollector submitNodeCollector,
        int packedLight,
        AvatarRenderState renderState,
        float yRot,
        float xRot,
        CallbackInfo ci
    ) {
        if (Boolean.TRUE.equals(CLOAKCRAFT_PUSHED.get())) {
            poseStack.popPose();
            CLOAKCRAFT_PUSHED.set(Boolean.FALSE);
        }
        CLOAKCRAFT_STATE.remove();
    }

    @Inject(method = "hasLayer", at = @At("HEAD"), cancellable = true)
    private void cloakcraft$allowCapeAlongsideElytra(
        ItemStack itemStack,
        EquipmentClientInfo.LayerType layerType,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (layerType != EquipmentClientInfo.LayerType.WINGS) {
            return;
        }
        if (Boolean.TRUE.equals(CLOAKCRAFT_CHECKING_WINGS.get())) {
            return;
        }
        AvatarRenderState state = CLOAKCRAFT_STATE.get();
        if (LocalRenderContext.shouldAllowCapeWithElytra(state)) {
            cir.setReturnValue(false);
        }
    }
}
