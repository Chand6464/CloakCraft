package com.cloakcraft.texture;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.renderer.texture.DynamicTexture;

/**
 * {@link DynamicTexture} subclass for Minecraft 1.21.11, 26.1, and 26.2 using
 * {@code com.mojang.blaze3d.textures.FilterMode} for crisp nearest vs smooth linear filtering.
 */
public final class CloakDynamicTexture extends DynamicTexture {
    public CloakDynamicTexture(String debugLabel, NativeImage image, boolean smoothFiltering) {
        super(() -> debugLabel, image);
        applyFiltering(smoothFiltering);
    }

    public void applyFiltering(boolean smoothFiltering) {
        FilterMode mode = smoothFiltering ? FilterMode.LINEAR : FilterMode.NEAREST;
        this.sampler = RenderSystem.getSamplerCache().getClampToEdge(mode);
    }
}
