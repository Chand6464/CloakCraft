package com.cloakcraft.texture;

import com.mojang.blaze3d.platform.NativeImage;

import java.util.List;

/**
 * Intermediate container for decoded {@link NativeImage} frames prior to GPU registration.
 */
public record DecodedFrames(
    List<NativeImage> frames,
    int[] durationsMs,
    int frameWidth,
    int frameHeight,
    String sourceFormat
) {
    public void closeAll() {
        for (NativeImage image : this.frames) {
            if (image != null) {
                image.close();
            }
        }
    }
}
