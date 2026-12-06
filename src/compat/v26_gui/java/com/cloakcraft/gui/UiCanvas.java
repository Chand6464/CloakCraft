package com.cloakcraft.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Thin GUI drawing facade wrapping {@link GuiGraphicsExtractor} on Minecraft 26.1, 26.2, and 26.3.
 */
public final class UiCanvas {
    private final GuiGraphicsExtractor graphics;

    public UiCanvas(GuiGraphicsExtractor graphics) {
        this.graphics = graphics;
    }

    public void fill(int x0, int y0, int x1, int y1, int color) {
        this.graphics.fill(x0, y0, x1, y1, color);
    }

    public void blitGui(Identifier texture, int x, int y, float u, float v, int width, int height, int texWidth, int texHeight) {
        this.graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height, texWidth, texHeight);
    }

    public void blitGui(
        Identifier texture,
        int x,
        int y,
        float u,
        float v,
        int width,
        int height,
        int regionWidth,
        int regionHeight,
        int texWidth,
        int texHeight
    ) {
        this.graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            texture,
            x,
            y,
            u,
            v,
            width,
            height,
            regionWidth,
            regionHeight,
            texWidth,
            texHeight
        );
    }

    public void text(Font font, String text, int x, int y, int color) {
        this.graphics.text(font, text, x, y, color);
    }

    public void text(Font font, Component text, int x, int y, int color) {
        this.graphics.text(font, text, x, y, color);
    }

    public void centeredText(Font font, String text, int centerX, int y, int color) {
        this.graphics.centeredText(font, text, centerX, y, color);
    }

    public void centeredText(Font font, Component text, int centerX, int y, int color) {
        this.graphics.centeredText(font, text, centerX, y, color);
    }

    public void enableScissor(int x0, int y0, int x1, int y1) {
        this.graphics.enableScissor(x0, y0, x1, y1);
    }

    public void disableScissor() {
        this.graphics.disableScissor();
    }

    public void entity(
        EntityRenderState state,
        float scale,
        Vector3f translation,
        Quaternionf pose,
        Quaternionf cameraAngle,
        int x0,
        int y0,
        int x1,
        int y1
    ) {
        this.graphics.entity(state, scale, translation, pose, cameraAngle, x0, y0, x1, y1);
    }
}
