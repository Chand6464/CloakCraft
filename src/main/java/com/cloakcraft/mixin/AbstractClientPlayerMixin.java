package com.cloakcraft.mixin;

import com.cloakcraft.CloakCraftClient;
import com.cloakcraft.render.LocalRenderContext;
import com.cloakcraft.texture.CosmeticTextureManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Overrides {@link AbstractClientPlayer#getSkin()} strictly for the local client player
 * so custom static/animated capes and elytras work everywhere (including vanilla servers
 * and physics mods like Wavey Capes) without altering other players' appearances.
 */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void cloakcraft$overrideLocalPlayerSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || (Object) this != mc.player) {
            return;
        }
        if (!CloakCraftClient.config().enabled) {
            return;
        }
        CosmeticTextureManager manager = CloakCraftClient.textures();
        if (!manager.isInitialized()) {
            return;
        }

        boolean forPreview = LocalRenderContext.isPreviewExtract();
        ClientAsset.Texture customCape = manager.resolveActiveCapeAsset(forPreview);
        ClientAsset.Texture customElytra = manager.resolveActiveElytraAsset(forPreview);
        if (customCape == null && customElytra == null) {
            return;
        }

        PlayerSkin original = cir.getReturnValue();
        if (original == null) {
            return;
        }

        ClientAsset.Texture finalCape = customCape != null ? customCape : original.cape();
        ClientAsset.Texture finalElytra = customElytra != null ? customElytra : original.elytra();

        cir.setReturnValue(new PlayerSkin(
            original.body(),
            finalCape,
            finalElytra,
            original.model(),
            original.secure()
        ));
    }
}
