package com.cloakcraft.mixin;

import com.cloakcraft.CloakCraftClient;
import com.cloakcraft.gui.CloakCraftScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.menu.options.SkinCustomizationScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.resource.language.I18n;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a quick "Custom Capes..." shortcut button to Minecraft 1.8.9's Skin Customization screen.
 */
@Mixin(SkinCustomizationScreen.class)
public abstract class SkinCustomizationScreenMixin extends Screen {
    private static final int CLOAKCRAFT_BUTTON_ID = 9821;

    @SuppressWarnings("unchecked")
    @Inject(method = "init", at = @At("RETURN"))
    private void cloakcraft$addSkinMenuButton(CallbackInfo ci) {
        if (!CloakCraftClient.config().showSkinMenuButton) {
            return;
        }
        int btnX = this.width / 2 + 5;
        int btnY = this.height / 6 + 72;
        int btnW = 150;
        int btnH = 20;

        // Avoid overlap if another mod already placed a widget in the empty 8th slot
        for (Object obj : this.buttons) {
            if (obj instanceof ButtonWidget) {
                ButtonWidget existing = (ButtonWidget) obj;
                if (existing.x < btnX + btnW && existing.x + existing.getWidth() > btnX
                    && existing.y < btnY + btnH && existing.y + 20 > btnY) {
                    btnX = this.width / 2 - 100;
                    btnY = this.height / 6 + 120;
                    btnW = 200;
                    break;
                }
            }
        }

        this.buttons.add(new ButtonWidget(
            CLOAKCRAFT_BUTTON_ID,
            btnX,
            btnY,
            btnW,
            btnH,
            I18n.translate("screen.cloakcraft.skin_button")
        ));
    }

    @Inject(method = "buttonClicked", at = @At("HEAD"), cancellable = true)
    private void cloakcraft$handleSkinMenuButton(ButtonWidget button, CallbackInfo ci) {
        if (button != null && button.id == CLOAKCRAFT_BUTTON_ID && button.active) {
            this.minecraft.openScreen(new CloakCraftScreen(this));
            ci.cancel();
        }
    }
}
