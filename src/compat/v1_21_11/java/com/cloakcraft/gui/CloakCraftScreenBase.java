package com.cloakcraft.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Base {@link Screen} hook for Minecraft 1.21.11 using {@link Screen#render}.
 */
public abstract class CloakCraftScreenBase extends Screen {
    protected CloakCraftScreenBase(Component title) {
        super(title);
    }

    protected abstract void renderBackdropAndContent(UiCanvas canvas, int mouseX, int mouseY, float partialTick);

    protected abstract void renderOverlay(UiCanvas canvas, int mouseX, int mouseY, float partialTick);

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        UiCanvas canvas = new UiCanvas(graphics);
        renderBackdropAndContent(canvas, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderOverlay(canvas, mouseX, mouseY, partialTick);
    }
}
