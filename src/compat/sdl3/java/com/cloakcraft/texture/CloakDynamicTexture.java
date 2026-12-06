package com.cloakcraft.texture;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.renderer.texture.DynamicTexture;

/**
 * {@link DynamicTexture} subclass for Minecraft 26.3+ where {@link FilterMode} and
 * {@code GpuSampler} moved to {@code com.mojang.renderpearl.api.textures}.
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
