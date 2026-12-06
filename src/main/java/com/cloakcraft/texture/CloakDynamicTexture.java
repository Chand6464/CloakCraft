package com.cloakcraft.texture;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.renderer.texture.DynamicTexture;

/**
 * {@link DynamicTexture} subclass supporting Minecraft 1.21.11's {@code GpuSampler}
 * cache so users can switch cleanly between crisp pixel-art nearest-neighbor filtering
 * and smooth linear filtering for ultra-HD custom capes and elytras.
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
