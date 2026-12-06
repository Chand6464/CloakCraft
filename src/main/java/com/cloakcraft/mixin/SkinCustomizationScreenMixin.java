package com.cloakcraft.mixin;

import com.cloakcraft.CloakCraftClient;
import com.cloakcraft.compat.PlatformCompat;
import com.cloakcraft.gui.CloakCraftScreen;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a compact shortcut button inside vanilla's Skin Customization screen to open
 * the CloakCraft wardrobe directly without needing Mod Menu.
 */
@Mixin(SkinCustomizationScreen.class)
public abstract class SkinCustomizationScreenMixin extends OptionsSubScreen {
    protected SkinCustomizationScreenMixin(Screen lastScreen, Options options, Component title) {
        super(lastScreen, options, title);
    }

    @Inject(method = "addOptions", at = @At("TAIL"))
    private void cloakcraft$addWardrobeShortcut(CallbackInfo ci) {
        if (!CloakCraftClient.config().showSkinMenuButton || this.list == null) {
            return;
        }
        Button openButton = Button.builder(
            Component.translatable("screen.cloakcraft.skin_button"),
            btn -> {
                if (this.minecraft != null) {
                    PlatformCompat.setScreen(this.minecraft, new CloakCraftScreen(this));
                }
            }
        ).width(310).build();
        this.list.addSmall(openButton, null);
    }
}
