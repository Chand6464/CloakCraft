package com.cloakcraft.texture;

import net.minecraft.resource.Identifier;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Runtime representation of a loaded static, HD, or animated cape texture on 1.8.9 (Ornithe).
 */
public final class CosmeticAsset {
    private final String id;
    private final String displayName;
    private final String description;
    private final CosmeticCategory category;
    private final Path sourcePath;
    private final boolean bundled;
    private final int frameWidth;
    private final int frameHeight;
    private final String sourceFormat;
    private final List<Identifier> frameIds;
    private final List<CloakDynamicTexture> textures;
    private final int[] frameDurationsMs;
    private final int totalDurationMs;
    private final List<String> tags;
    private final String errorMessage;

    public CosmeticAsset(
        String id,
        String displayName,
        String description,
        CosmeticCategory category,
        Path sourcePath,
        boolean bundled,
        int frameWidth,
        int frameHeight,
        String sourceFormat,
        List<Identifier> frameIds,
        List<CloakDynamicTexture> textures,
        int[] frameDurationsMs,
        List<String> tags,
        String errorMessage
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
        this.frameIds = Collections.unmodifiableList(new ArrayList<Identifier>(frameIds));
        this.textures = Collections.unmodifiableList(new ArrayList<CloakDynamicTexture>(textures));
        this.frameDurationsMs = frameDurationsMs.clone();
        int sum = 0;
        for (int i = 0; i < this.frameDurationsMs.length; i++) {
            sum += Math.max(20, this.frameDurationsMs[i]);
        }
        this.totalDurationMs = Math.max(20, sum);
        this.tags = tags == null
            ? Collections.<String>emptyList()
            : Collections.unmodifiableList(new ArrayList<String>(tags));
        this.errorMessage = errorMessage;
    }

    public static CosmeticAsset failed(
        String id,
        String displayName,
        CosmeticCategory category,
        Path sourcePath,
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
            Collections.<Identifier>emptyList(),
            Collections.<CloakDynamicTexture>emptyList(),
            new int[0],
            Collections.<String>emptyList(),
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
            return this.frameWidth + "x" + this.frameHeight;
        }
        return "64x32";
    }

    public int resolveFrameIndex(long elapsedMs, boolean useFileTimings, int globalFps) {
        int count = this.frameIds.size();
        if (count <= 1) {
            return 0;
        }
        if (!useFileTimings || this.frameDurationsMs.length != count) {
            int safeFps = Math.max(1, Math.min(30, globalFps));
            long frameDuration = Math.max(16L, 1000L / safeFps);
            return (int) Math.floorMod(elapsedMs / frameDuration, (long) count);
        }
        long mod = Math.floorMod(elapsedMs, (long) this.totalDurationMs);
        long acc = 0L;
        for (int i = 0; i < count; i++) {
            acc += Math.max(20, this.frameDurationsMs[i]);
            if (mod < acc) {
                return i;
            }
        }
        return 0;
    }

    public Identifier frameId(int index) {
        if (this.frameIds.isEmpty()) {
            return null;
        }
        return this.frameIds.get(Math.floorMod(index, this.frameIds.size()));
    }

    public void applyFiltering(boolean smooth) {
        int n = Math.min(this.textures.size(), this.frameIds.size());
        for (int i = 0; i < n; i++) {
            this.textures.get(i).applyFiltering(this.frameIds.get(i), smooth);
        }
    }

    public boolean matchesQuery(String rawQuery) {
        if (rawQuery == null || rawQuery.trim().isEmpty()) {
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
