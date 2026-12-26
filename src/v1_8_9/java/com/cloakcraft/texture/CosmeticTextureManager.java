package com.cloakcraft.texture;

import com.cloakcraft.CloakCraftClient;
import com.cloakcraft.config.CloakCraftConfig;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Loads, caches, animates, imports, and deletes cape textures for CloakCraft 1.8.9.
 */
public final class CosmeticTextureManager {
    private static final String CATALOG_RESOURCE = "assets/cloakcraft/library/catalog.json";

    private final Map<String, CosmeticAsset> assets = new LinkedHashMap<String, CosmeticAsset>();
    private boolean initialized = false;
    private long animationEpochMs = System.currentTimeMillis();
    private boolean previewPaused = false;
    private long pausedOffsetMs = 0L;

    public synchronized void ensureInitialized() {
        if (!this.initialized) {
            reloadAll();
        }
    }

    public synchronized void reloadAll() {
        releaseAllDynamicTextures();
        this.assets.clear();
        CloakCraftConfig.ensureDirectories();

        CloakCraftConfig cfg = CloakCraftClient.config();
        loadBundledLibrary(cfg);
        loadDirectory(CosmeticCategory.CAPE, cfg);
        loadDirectory(CosmeticCategory.LIBRARY_CAPE, cfg);

        this.initialized = true;
        this.animationEpochMs = System.currentTimeMillis();
        CloakCraftClient.LOGGER.info("Loaded {} cape textures for CloakCraft 1.8.9", this.assets.size());
    }

    private void releaseAllDynamicTextures() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getTextureManager() == null) {
            return;
        }
        TextureManager tm = client.getTextureManager();
        for (CosmeticAsset asset : this.assets.values()) {
            for (Identifier id : asset.frameIds()) {
                try {
                    tm.close(id);
                } catch (Exception ignored) {
                }
            }
        }
    }

    private void loadBundledLibrary(CloakCraftConfig cfg) {
        ClassLoader cl = CosmeticTextureManager.class.getClassLoader();
        try (InputStream stream = cl.getResourceAsStream(CATALOG_RESOURCE)) {
            if (stream == null) {
                CloakCraftClient.LOGGER.warn("Bundled CloakCraft catalog missing at {}", CATALOG_RESOURCE);
                return;
            }
            JsonObject root = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            if (!root.has("entries") || !root.get("entries").isJsonArray()) {
                return;
            }
            JsonArray entries = root.getAsJsonArray("entries");
            for (JsonElement element : entries) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject obj = element.getAsJsonObject();
                String slug = obj.get("id").getAsString();
                String name = obj.get("name").getAsString();
                String desc = obj.has("description") ? obj.get("description").getAsString() : "";
                String texturePath = obj.get("texture").getAsString();
                int frameTimeMs = obj.has("frameTimeMs") ? obj.get("frameTimeMs").getAsInt() : 100;

                List<String> tags = new ArrayList<String>();
                if (obj.has("tags") && obj.get("tags").isJsonArray()) {
                    for (JsonElement tagEl : obj.getAsJsonArray("tags")) {
                        String t = tagEl.getAsString();
                        if (!t.toLowerCase(Locale.ROOT).endsWith("-ready")) {
                            tags.add(t);
                        }
                    }
                }

                String id = "builtin:" + slug;
                try (InputStream texStream = cl.getResourceAsStream(texturePath)) {
                    if (texStream == null) {
                        this.assets.put(id, CosmeticAsset.failed(id, name, CosmeticCategory.LIBRARY_CAPE, null, "Missing resource"));
                        continue;
                    }
                    DecodedFrames decoded = TextureNormalizer.decodeBundledStrip(texStream, frameTimeMs);
                    CosmeticAsset asset = registerAsset(
                        id,
                        name,
                        desc,
                        CosmeticCategory.LIBRARY_CAPE,
                        null,
                        true,
                        decoded,
                        tags,
                        cfg.smoothTextureFiltering
                    );
                    this.assets.put(id, asset);
                } catch (Exception e) {
                    CloakCraftClient.LOGGER.warn("Failed to load built-in cape {}", slug, e);
                    this.assets.put(id, CosmeticAsset.failed(id, name, CosmeticCategory.LIBRARY_CAPE, null, e.getMessage()));
                }
            }
        } catch (Exception e) {
            CloakCraftClient.LOGGER.error("Failed to read built-in CloakCraft catalog", e);
        }
    }

    private void loadDirectory(CosmeticCategory category, CloakCraftConfig cfg) {
        Path dir = category.directory();
        if (!Files.isDirectory(dir)) {
            return;
        }
        List<Path> files = new ArrayList<Path>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path p : stream) {
                if (Files.isRegularFile(p) && TextureNormalizer.isSupportedExtension(p)) {
                    files.add(p);
                }
            }
        } catch (IOException e) {
            CloakCraftClient.LOGGER.warn("Could not list {}", dir, e);
            return;
        }
        Collections.sort(files, new Comparator<Path>() {
            @Override
            public int compare(Path a, Path b) {
                return a.getFileName().toString().compareToIgnoreCase(b.getFileName().toString());
            }
        });
        for (Path file : files) {
            String fileName = file.getFileName().toString();
            String id = category.folderName() + ":" + fileName;
            String displayName = prettifyFileName(fileName);
            try {
                DecodedFrames decoded = TextureNormalizer.decodeFile(file, cfg.autoPadNonStandardCapes);
                List<String> tags = Collections.singletonList(decoded.sourceFormat().toLowerCase(Locale.ROOT));
                CosmeticAsset asset = registerAsset(
                    id,
                    displayName,
                    "Custom " + decoded.frameWidth() + "x" + decoded.frameHeight() + " " + decoded.sourceFormat(),
                    category,
                    file,
                    false,
                    decoded,
                    tags,
                    cfg.smoothTextureFiltering
                );
                this.assets.put(id, asset);
            } catch (Exception e) {
                CloakCraftClient.LOGGER.warn("Failed to load {}: {}", file, e.getMessage());
                this.assets.put(id, CosmeticAsset.failed(id, displayName, category, file, e.getMessage()));
            }
        }
    }

    private CosmeticAsset registerAsset(
        String id,
        String displayName,
        String description,
        CosmeticCategory category,
        Path sourcePath,
        boolean bundled,
        DecodedFrames decoded,
        List<String> tags,
        boolean smoothFiltering
    ) {
        TextureManager tm = MinecraftClient.getInstance().getTextureManager();
        List<BufferedImage> frames = decoded.frames();
        List<Identifier> frameIds = new ArrayList<Identifier>(frames.size());
        List<CloakDynamicTexture> dynamicTextures = new ArrayList<CloakDynamicTexture>(frames.size());
        String keyBase = sanitizeTextureKey(id);

        for (int i = 0; i < frames.size(); i++) {
            CloakDynamicTexture dynTex = new CloakDynamicTexture(frames.get(i));
            Identifier texId = tm.registerDynamicTexture("cloakcraft/" + keyBase + "_f" + i, dynTex);
            dynTex.applyFiltering(texId, smoothFiltering);
            frameIds.add(texId);
            dynamicTextures.add(dynTex);
        }

        return new CosmeticAsset(
            id,
            displayName,
            description,
            category,
            sourcePath,
            bundled,
            decoded.frameWidth(),
            decoded.frameHeight(),
            decoded.sourceFormat(),
            frameIds,
            dynamicTextures,
            decoded.durationsMs(),
            tags,
            null
        );
    }

    public synchronized CosmeticAsset importExternalFile(Path sourceFile, CosmeticCategory targetCategory) throws IOException {
        if (sourceFile == null || !Files.isRegularFile(sourceFile)) {
            throw new IOException("Selected file does not exist");
        }
        if (!TextureNormalizer.isSupportedExtension(sourceFile)) {
            throw new IOException("Unsupported format (expected .png or .gif)");
        }
        CloakCraftConfig cfg = CloakCraftClient.config();
        // Validate decode before copying
        TextureNormalizer.decodeFile(sourceFile, cfg.autoPadNonStandardCapes);

        CloakCraftConfig.ensureDirectories();
        String originalName = sourceFile.getFileName().toString();
        Path targetDir = targetCategory.directory();
        Path dest = resolveUniqueDestination(targetDir, sanitizeFileName(originalName));
        Files.copy(sourceFile, dest, StandardCopyOption.REPLACE_EXISTING);

        Path srcMcmeta = sourceFile.resolveSibling(originalName + ".mcmeta");
        if (Files.exists(srcMcmeta) && Files.isRegularFile(srcMcmeta)) {
            Path destMcmeta = dest.resolveSibling(dest.getFileName().toString() + ".mcmeta");
            Files.copy(srcMcmeta, destMcmeta, StandardCopyOption.REPLACE_EXISTING);
        }

        String id = targetCategory.folderName() + ":" + dest.getFileName().toString();
        DecodedFrames decoded = TextureNormalizer.decodeFile(dest, cfg.autoPadNonStandardCapes);
        CosmeticAsset asset = registerAsset(
            id,
            prettifyFileName(dest.getFileName().toString()),
            "Custom " + decoded.frameWidth() + "x" + decoded.frameHeight() + " " + decoded.sourceFormat(),
            targetCategory,
            dest,
            false,
            decoded,
            Collections.singletonList(decoded.sourceFormat().toLowerCase(Locale.ROOT)),
            cfg.smoothTextureFiltering
        );
        this.assets.put(id, asset);
        return asset;
    }

    public synchronized boolean deleteAsset(String assetId) {
        CosmeticAsset asset = this.assets.get(assetId);
        if (asset == null || !asset.isDeletable()) {
            return false;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.getTextureManager() != null) {
            TextureManager tm = client.getTextureManager();
            for (Identifier id : asset.frameIds()) {
                try {
                    tm.close(id);
                } catch (Exception ignored) {
                }
            }
        }
        try {
            Files.deleteIfExists(asset.sourcePath());
            Path mcmeta = asset.sourcePath().resolveSibling(asset.sourcePath().getFileName().toString() + ".mcmeta");
            Files.deleteIfExists(mcmeta);
        } catch (IOException e) {
            CloakCraftClient.LOGGER.warn("Failed to delete file for {}", assetId, e);
        }
        this.assets.remove(assetId);
        CloakCraftConfig cfg = CloakCraftClient.config();
        if (assetId.equals(cfg.activeCapeId)) {
            cfg.activeCapeId = null;
        }
        cfg.favorites.remove(assetId);
        cfg.save();
        return true;
    }

    public synchronized void applyFilteringToAll(boolean smooth) {
        for (CosmeticAsset asset : this.assets.values()) {
            if (asset.isValid()) {
                asset.applyFiltering(smooth);
            }
        }
    }

    public synchronized List<CosmeticAsset> listByCategory(
        CosmeticCategory category,
        String query,
        boolean favoritesOnly
    ) {
        ensureInitialized();
        CloakCraftConfig cfg = CloakCraftClient.config();
        List<CosmeticAsset> result = new ArrayList<CosmeticAsset>();
        for (CosmeticAsset asset : this.assets.values()) {
            if (asset.category() != category) {
                continue;
            }
            if (favoritesOnly && !cfg.isFavorite(asset.id())) {
                continue;
            }
            if (!asset.matchesQuery(query)) {
                continue;
            }
            result.add(asset);
        }
        return result;
    }

    public synchronized CosmeticAsset get(String id) {
        if (id == null) {
            return null;
        }
        ensureInitialized();
        return this.assets.get(id);
    }

    public synchronized int totalCount() {
        ensureInitialized();
        return this.assets.size();
    }

    public Identifier resolveActiveCapeTexture() {
        CloakCraftConfig cfg = CloakCraftClient.config();
        if (!cfg.enabled || cfg.activeCapeId == null) {
            return null;
        }
        CosmeticAsset asset = get(cfg.activeCapeId);
        if (asset == null || !asset.isValid()) {
            return null;
        }
        return resolveFrameId(asset);
    }

    public Identifier resolveFrameId(CosmeticAsset asset) {
        if (asset == null || !asset.isValid()) {
            return null;
        }
        CloakCraftConfig cfg = CloakCraftClient.config();
        int idx = asset.resolveFrameIndex(elapsedAnimationMs(), cfg.useFileFrameTimings, cfg.globalAnimationFps);
        return asset.frameId(idx);
    }

    public long elapsedAnimationMs() {
        if (this.previewPaused) {
            return this.pausedOffsetMs;
        }
        return Math.max(0L, System.currentTimeMillis() - this.animationEpochMs);
    }

    public boolean isPreviewPaused() {
        return this.previewPaused;
    }

    public void togglePreviewPaused() {
        if (this.previewPaused) {
            this.animationEpochMs = System.currentTimeMillis() - this.pausedOffsetMs;
            this.previewPaused = false;
        } else {
            this.pausedOffsetMs = Math.max(0L, System.currentTimeMillis() - this.animationEpochMs);
            this.previewPaused = true;
        }
    }

    private static Path resolveUniqueDestination(Path dir, String fileName) {
        Path candidate = dir.resolve(fileName);
        if (!Files.exists(candidate)) {
            return candidate;
        }
        int dot = fileName.lastIndexOf('.');
        String stem = dot > 0 ? fileName.substring(0, dot) : fileName;
        String ext = dot > 0 ? fileName.substring(dot) : "";
        for (int i = 2; i < 1000; i++) {
            Path alt = dir.resolve(stem + "_" + i + ext);
            if (!Files.exists(alt)) {
                return alt;
            }
        }
        return dir.resolve(stem + "_" + System.currentTimeMillis() + ext);
    }

    private static String sanitizeFileName(String raw) {
        String cleaned = raw.replaceAll("[^A-Za-z0-9._-]", "_");
        return cleaned.isEmpty() ? "custom_cape.png" : cleaned;
    }

    private static String sanitizeTextureKey(String id) {
        StringBuilder sb = new StringBuilder(id.length());
        for (int i = 0; i < id.length(); i++) {
            char c = Character.toLowerCase(id.charAt(i));
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        return sb.toString();
    }

    private static String prettifyFileName(String fileName) {
        int dot = fileName.lastIndexOf('.');
        String stem = dot > 0 ? fileName.substring(0, dot) : fileName;
        String spaced = stem.replace('_', ' ').replace('-', ' ').trim().replaceAll("\\s+", " ");
        if (spaced.isEmpty()) {
            return fileName;
        }
        String[] parts = spaced.split(" ");
        StringBuilder out = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) {
                continue;
            }
            if (out.length() > 0) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(p.charAt(0)));
            if (p.length() > 1) {
                out.append(p.substring(1));
            }
        }
        return out.toString();
    }
}
