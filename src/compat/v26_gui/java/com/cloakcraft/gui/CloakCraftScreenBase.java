package com.cloakcraft.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Base {@link Screen} hook for Minecraft 26.1, 26.2, and 26.3 using {@link Screen#extractRenderState}.
 */
public abstract class CloakCraftScreenBase extends Screen {
    protected CloakCraftScreenBase(Component title) {
        super(title);
    }

    protected abstract void renderBackdropAndContent(UiCanvas canvas, int mouseX, int mouseY, float partialTick);

    protected abstract void renderOverlay(UiCanvas canvas, int mouseX, int mouseY, float partialTick);

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Custom obsidian backdrop scrim and panels are extracted before widgets below.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiCanvas canvas = new UiCanvas(graphics);
        renderBackdropAndContent(canvas, mouseX, mouseY, partialTick);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        renderOverlay(canvas, mouseX, mouseY, partialTick);
    }
}
