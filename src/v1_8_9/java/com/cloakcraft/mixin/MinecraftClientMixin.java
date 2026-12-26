package com.cloakcraft.mixin;

import com.cloakcraft.CloakCraftClient;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks end of client tick on 1.8.9 to handle CloakCraft keybindings and async import callbacks.
 */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Inject(method = "tick", at = @At("RETURN"))
    private void cloakcraft$onEndTick(CallbackInfo ci) {
        CloakCraftClient.onClientTick((MinecraftClient) (Object) this);
    }
}
