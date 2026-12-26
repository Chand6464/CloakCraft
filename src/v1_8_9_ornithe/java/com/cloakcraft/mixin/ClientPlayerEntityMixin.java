package com.cloakcraft.mixin;

import com.cloakcraft.CloakCraftClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.ClientPlayerEntity;
import net.minecraft.resource.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Overrides the local player's cape texture on Minecraft 1.8.9 (Ornithe).
 */
@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {
    @Inject(method = "getCapeTextureLocation()Lnet/minecraft/resource/Identifier;", at = @At("HEAD"), cancellable = true)
    private void cloakcraft$overrideLocalCapeTexture(CallbackInfoReturnable<Identifier> cir) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || (Object) this != client.player) {
            return;
        }
        Identifier active = CloakCraftClient.getActiveCapeTexture();
        if (active != null) {
            cir.setReturnValue(active);
        }
    }
}
