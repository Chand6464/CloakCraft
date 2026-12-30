package com.cloakcraft.texture;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

import java.nio.file.Path;

/**
 * GPU texture handle for Minecraft 26.4+ where {@code DynamicTexture} was replaced by
 * {@link TextureResources}, {@link TextureHandle}, and {@link net.minecraft.client.renderer.texture.TextureProvider}.
 */
public final class CloakDynamicTexture implements TextureHandle, AutoCloseable {
    private final TextureResources resources;
    private volatile GpuSampler sampler;
    private boolean closed = false;

    public CloakDynamicTexture(String debugLabel, NativeImage image, boolean smoothFiltering) {
        this.sampler = resolveSampler(smoothFiltering);
        try {
            this.resources = TextureResources.from2dImage(() -> debugLabel, image, this.sampler);
        } finally {
            image.close();
        }
    }

    private static GpuSampler resolveSampler(boolean smoothFiltering) {
        FilterMode mode = smoothFiltering ? FilterMode.LINEAR : FilterMode.NEAREST;
        return RenderSystem.getSamplerCache().getClampToEdge(mode);
    }

    public void applyFiltering(boolean smoothFiltering) {
        this.sampler = resolveSampler(smoothFiltering);
    }

    public void dumpContents(Identifier id, Path dir) {
        if (!this.closed) {
            this.resources.dumpContents(id, dir);
        }
    }

    @Override
    public GpuTextureView textureView() {
        return this.resources.textureView();
    }

    @Override
    public GpuSampler sampler() {
        return this.sampler;
    }

    @Override
    public void close() {
        if (!this.closed) {
            this.closed = true;
            this.resources.close();
        }
    }
}
