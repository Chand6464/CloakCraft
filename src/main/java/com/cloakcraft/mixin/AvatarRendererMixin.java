package com.cloakcraft.mixin;

import com.cloakcraft.CloakCraftClient;
import com.cloakcraft.render.LocalRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tags the extracted {@link AvatarRenderState} when it belongs to the local player so
 * {@link CapeLayerMixin} and {@link WingsLayerMixin} only adjust the local player's wear mode.
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin<AvatarlikeEntity extends Avatar & ClientAvatarEntity> {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void cloakcraft$tagLocalAvatarState(
        AvatarlikeEntity entity,
        AvatarRenderState state,
        float partialTicks,
        CallbackInfo ci
    ) {
        Minecraft mc = Minecraft.getInstance();
        boolean isLocal = mc != null && entity == mc.player;
        LocalRenderContext.setLocalPlayer(state, isLocal);

        // If the user equipped a custom cape via CloakCraft, ensure showCape reflects availability
        if (isLocal && CloakCraftClient.config().enabled && CloakCraftClient.textures().activeCape() != null) {
            state.showCape = true;
        }
    }
}
