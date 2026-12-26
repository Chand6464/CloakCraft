package com.cloakcraft.texture;

import java.awt.image.BufferedImage;
import java.util.List;

/**
 * Normalized cape frame sequence returned by {@link TextureNormalizer}.
 */
public final class DecodedFrames {
    private final List<BufferedImage> frames;
    private final int[] durationsMs;
    private final int frameWidth;
    private final int frameHeight;
    private final String sourceFormat;

    public DecodedFrames(
        List<BufferedImage> frames,
        int[] durationsMs,
        int frameWidth,
        int frameHeight,
        String sourceFormat
    ) {
        this.frames = frames;
        this.durationsMs = durationsMs;
        this.frameWidth = frameWidth;
        this.frameHeight = frameHeight;
        this.sourceFormat = sourceFormat;
    }

    public List<BufferedImage> frames() {
        return this.frames;
    }

    public int[] durationsMs() {
        return this.durationsMs;
    }

    public int frameWidth() {
        return this.frameWidth;
    }

    public int frameHeight() {
        return this.frameHeight;
    }

    public String sourceFormat() {
        return this.sourceFormat;
    }
}
