package com.cloakcraft.texture;

import net.minecraft.client.Minecraft;
import net.minecraft.client.render.texture.DynamicTexture;
import net.minecraft.resource.Identifier;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.awt.image.BufferedImage;

/**
 * Dynamic texture wrapper for Ornithe 1.8.9 supporting crisp/linear filtering toggle
 * and edge clamping to prevent UV seam bleeding on capes.
 */
public final class CloakDynamicTexture extends DynamicTexture {
    public CloakDynamicTexture(BufferedImage image) {
        super(image);
    }

    public void applyFiltering(Identifier id, boolean smooth) {
        this.setFilter(smooth, false);
        Minecraft client = Minecraft.getInstance();
        if (client != null && client.getTextureManager() != null) {
            client.getTextureManager().bind(id);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        }
    }
}
