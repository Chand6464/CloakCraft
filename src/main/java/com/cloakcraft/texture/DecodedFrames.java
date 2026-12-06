package com.cloakcraft.texture;

import com.mojang.blaze3d.platform.NativeImage;

import java.util.List;

/**
 * Intermediate container for decoded {@link NativeImage} frames prior to GPU registration,
 * including detected vanilla Cape and Elytra UV coverage on the original source sheet.
 */
public record DecodedFrames(
    List<NativeImage> frames,
    int[] durationsMs,
    int frameWidth,
    int frameHeight,
    String sourceFormat,
    boolean hasNativeCape,
    boolean hasNativeElytra,
    float elytraPreviewU
) {
    public boolean isCombinedSheet() {
        return this.hasNativeCape && this.hasNativeElytra;
    }

    public void closeAll() {
        for (NativeImage image : this.frames) {
            if (image != null) {
                image.close();
            }
        }
    }
}
