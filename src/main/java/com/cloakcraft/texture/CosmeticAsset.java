package com.cloakcraft.texture;

import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Runtime representation of a loaded static or animated cape/elytra texture entry.
 */
public final class CosmeticAsset {
    private final String id;
    private final String displayName;
    private final String description;
    private final CosmeticCategory category;
    @Nullable
    private final Path sourcePath;
    private final boolean bundled;
    private final int frameWidth;
    private final int frameHeight;
    private final String sourceFormat;
    private final List<Identifier> frameIds;
    private final List<CloakDynamicTexture> textures;
    private final List<ClientAsset.ResourceTexture> frameAssets;
    private final int[] frameDurationsMs;
    private final int totalDurationMs;
    private final List<String> tags;
    private final boolean hasNativeCape;
    private final boolean hasNativeElytra;
    private final float elytraPreviewU;
    @Nullable
    private final String errorMessage;

    public CosmeticAsset(
        String id,
        String displayName,
        String description,
        CosmeticCategory category,
        @Nullable Path sourcePath,
        boolean bundled,
        int frameWidth,
        int frameHeight,
        String sourceFormat,
        List<Identifier> frameIds,
        List<CloakDynamicTexture> textures,
        List<ClientAsset.ResourceTexture> frameAssets,
        int[] frameDurationsMs,
        List<String> tags,
        boolean hasNativeCape,
        boolean hasNativeElytra,
        float elytraPreviewU,
        @Nullable String errorMessage
    ) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.category = category;
        this.sourcePath = sourcePath;
        this.bundled = bundled;
        this.frameWidth = frameWidth;
        this.frameHeight = frameHeight;
        this.sourceFormat = sourceFormat;
        this.frameIds = List.copyOf(frameIds);
        this.textures = List.copyOf(textures);
        this.frameAssets = List.copyOf(frameAssets);
        this.frameDurationsMs = frameDurationsMs.clone();
        int sum = 0;
        for (int duration : this.frameDurationsMs) {
            sum += Math.max(20, duration);
        }
        this.totalDurationMs = Math.max(20, sum);
        this.tags = tags == null ? Collections.emptyList() : List.copyOf(tags);
        this.hasNativeCape = hasNativeCape;
        this.hasNativeElytra = hasNativeElytra;
        this.elytraPreviewU = elytraPreviewU;
        this.errorMessage = errorMessage;
    }

    public static CosmeticAsset failed(
        String id,
        String displayName,
        CosmeticCategory category,
        @Nullable Path sourcePath,
        String errorMessage
    ) {
        return new CosmeticAsset(
            id,
            displayName,
            "",
            category,
            sourcePath,
            false,
            0,
            0,
            "ERR",
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            new int[0],
            Collections.emptyList(),
            false,
            false,
            36.0F,
            errorMessage
        );
    }

    public String id() {
        return this.id;
    }

    public String displayName() {
        return this.displayName;
    }

    public String description() {
        return this.description;
    }

    public CosmeticCategory category() {
        return this.category;
    }

    @Nullable
    public Path sourcePath() {
        return this.sourcePath;
    }

    public boolean isBundled() {
        return this.bundled;
    }

    public boolean isDeletable() {
        return !this.bundled && this.sourcePath != null;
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

    public int frameCount() {
        return this.frameIds.size();
    }

    public boolean isAnimated() {
        return this.frameIds.size() > 1;
    }

    public boolean isHd() {
        return this.frameWidth > 64 || this.frameHeight > 32;
    }

    public boolean isValid() {
        return this.errorMessage == null && !this.frameIds.isEmpty();
    }

    @Nullable
    public String errorMessage() {
        return this.errorMessage;
    }

    public List<Identifier> frameIds() {
        return this.frameIds;
    }

    public List<CloakDynamicTexture> textures() {
        return this.textures;
    }

    public List<String> tags() {
        return this.tags;
    }

    public boolean hasNativeCape() {
        return this.hasNativeCape;
    }

    public boolean hasNativeElytra() {
        return this.hasNativeElytra;
    }

    public boolean isCombinedSheet() {
        return this.hasNativeCape && this.hasNativeElytra;
    }

    /**
     * Preferred U origin (in normalized 64x32 space) for rendering the elytra wing face
     * in 2D thumbnails: {@code 36.0F} for official Mojang cape sheets (south/+Z outer wing)
     * or {@code 24.0F} when only the north/-Z face contains pixels.
     */
    public float elytraPreviewU() {
        return this.elytraPreviewU;
    }

    public String resolutionBadge() {
        if (!isValid()) {
            return "ERROR";
        }
        if (this.frameWidth >= 2048) {
            return "4K";
        }
        if (this.frameWidth >= 1024) {
            return "UHD";
        }
        if (isHd()) {
            return this.frameWidth + "×" + this.frameHeight;
        }
        return "64×32";
    }

    public int resolveFrameIndex(long elapsedMs, boolean useFileTimings, int globalFps) {
        int count = this.frameIds.size();
        if (count <= 1) {
            return 0;
        }
        if (!useFileTimings || this.frameDurationsMs.length != count) {
            int safeFps = Math.max(1, Math.min(30, globalFps));
            long frameDuration = Math.max(16L, 1000L / safeFps);
            return (int) Math.floorMod(elapsedMs / frameDuration, count);
        }
        long mod = Math.floorMod(elapsedMs, this.totalDurationMs);
        long acc = 0;
        for (int i = 0; i < count; i++) {
            acc += Math.max(20, this.frameDurationsMs[i]);
            if (mod < acc) {
                return i;
            }
        }
        return 0;
    }

    @Nullable
    public Identifier frameId(int index) {
        if (this.frameIds.isEmpty()) {
            return null;
        }
        return this.frameIds.get(Math.floorMod(index, this.frameIds.size()));
    }

    @Nullable
    public ClientAsset.ResourceTexture frameAsset(int index) {
        if (this.frameAssets.isEmpty()) {
            return null;
        }
        return this.frameAssets.get(Math.floorMod(index, this.frameAssets.size()));
    }

    public void applyFiltering(boolean smooth) {
        for (CloakDynamicTexture texture : this.textures) {
            texture.applyFiltering(smooth);
        }
    }

    public boolean matchesQuery(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return true;
        }
        String q = rawQuery.trim().toLowerCase(Locale.ROOT);
        if (this.displayName.toLowerCase(Locale.ROOT).contains(q)) {
            return true;
        }
        if (this.description.toLowerCase(Locale.ROOT).contains(q)) {
            return true;
        }
        if (this.sourceFormat.toLowerCase(Locale.ROOT).contains(q)) {
            return true;
        }
        if ((q.equals("hd") || q.equals("high")) && isHd()) {
            return true;
        }
        if ((q.equals("anim") || q.equals("animated")) && isAnimated()) {
            return true;
        }
        for (String tag : this.tags) {
            if (tag.toLowerCase(Locale.ROOT).contains(q)) {
                return true;
            }
        }
        return false;
    }
}
