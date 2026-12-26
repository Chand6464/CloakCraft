package com.cloakcraft.mixin;

import com.cloakcraft.CloakCraftClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Overrides the local player's cape texture on Minecraft 1.8.9.
 * <p>
 * Note: In Legacy Yarn 1.8.9+build.604, {@code getSkinId()} (method_5726) maps to Mojang's
 * {@code getLocationCape()}, which {@code CapeFeatureRenderer} binds when rendering capes.
 * {@code canRenderCapeTexture()} (method_6867) enables cape rendering even if the server
 * player list entry provides no default cape texture.
 */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class AbstractClientPlayerEntityMixin {
    @Inject(method = "getSkinId()Lnet/minecraft/util/Identifier;", at = @At("HEAD"), cancellable = true)
    private void cloakcraft$overrideLocalCapeTexture(CallbackInfoReturnable<Identifier> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || (Object) this != client.player) {
            return;
        }
        Identifier active = CloakCraftClient.getActiveCapeTexture();
        if (active != null) {
            cir.setReturnValue(active);
        }
    }

    @Inject(method = "canRenderCapeTexture()Z", at = @At("HEAD"), cancellable = true)
    private void cloakcraft$allowCustomCapeRender(CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || (Object) this != client.player) {
            return;
        }
        if (CloakCraftClient.hasActiveCustomCape()) {
            cir.setReturnValue(true);
        }
    }
}
