package com.cloakcraft.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Base {@link Screen} hook for Minecraft 26.4+ where {@link Screen#extractRenderState} and
 * {@link Screen#extractBackground} read pointer/tick context directly from {@link GuiGraphicsExtractor}.
 */
public abstract class CloakCraftScreenBase extends Screen {
    protected CloakCraftScreenBase(Component title) {
        super(title);
    }

    protected abstract void renderBackdropAndContent(UiCanvas canvas, int mouseX, int mouseY, float partialTick);

    protected abstract void renderOverlay(UiCanvas canvas, int mouseX, int mouseY, float partialTick);

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        // Custom obsidian backdrop scrim and panels are extracted before widgets below.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        UiCanvas canvas = new UiCanvas(graphics);
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
        renderBackdropAndContent(canvas, mouseX, mouseY, partialTick);
        super.extractRenderState(graphics);
        renderOverlay(canvas, mouseX, mouseY, partialTick);
    }
}
