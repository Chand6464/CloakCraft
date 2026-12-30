package com.cloakcraft.texture;

import com.cloakcraft.CloakCraftClient;
import com.cloakcraft.compat.PlatformCompat;
import com.cloakcraft.config.CloakCraftConfig;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 * Central client registry that owns the bundled MoreCosmetics-style animated library,
 * user-uploaded capes and elytras, GPU texture lifetimes, and live animation timing.
 */
public final class CosmeticTextureManager {
    private static final String CATALOG_RESOURCE = "/assets/cloakcraft/library/catalog.json";
    private static final Identifier VANILLA_ELYTRA_ID =
        Identifier.withDefaultNamespace("textures/entity/equipment/wings/elytra.png");
    private static final ClientAsset.ResourceTexture VANILLA_ELYTRA_ASSET =
        new ClientAsset.ResourceTexture(VANILLA_ELYTRA_ID, VANILLA_ELYTRA_ID);

    private final Map<String, CosmeticAsset> assetsById = new LinkedHashMap<>();
    private final AtomicInteger generationCounter = new AtomicInteger(0);
    private boolean initialized = false;
    private long startTimeMs = System.currentTimeMillis();
    private boolean previewAnimationPaused = false;
    private long pausedElapsedMs = 0L;

    public boolean isInitialized() {
        return this.initialized;
    }

    public void ensureInitialized() {
        if (!this.initialized && Minecraft.getInstance().getTextureManager() != null) {
            reloadAll();
        }
    }

    public long currentElapsedMs() {
        return System.currentTimeMillis() - this.startTimeMs;
    }

    public long previewElapsedMs() {
        return this.previewAnimationPaused ? this.pausedElapsedMs : currentElapsedMs();
    }

    public boolean isPreviewAnimationPaused() {
        return this.previewAnimationPaused;
    }

    public void setPreviewAnimationPaused(boolean paused) {
        if (paused && !this.previewAnimationPaused) {
            this.pausedElapsedMs = currentElapsedMs();
        }
        this.previewAnimationPaused = paused;
    }

    public void togglePreviewAnimationPaused() {
        setPreviewAnimationPaused(!this.previewAnimationPaused);
    }

    public static ClientAsset.ResourceTexture vanillaElytraAsset() {
        return VANILLA_ELYTRA_ASSET;
    }

    public int reloadAll() {
        CloakCraftConfig.ensureDirectories();
        releaseAllGpuTextures();
        this.assetsById.clear();
        this.startTimeMs = System.currentTimeMillis();
        this.pausedElapsedMs = 0L;

        int gen = this.generationCounter.incrementAndGet();
        CloakCraftConfig cfg = CloakCraftClient.config();

        loadBundledLibrary(gen, cfg);
        scanUserDirectory(CloakCraftConfig.capesDir(), CosmeticCategory.CAPE, "user:capes/", gen, cfg);
        scanUserDirectory(CloakCraftConfig.elytrasDir(), CosmeticCategory.ELYTRA, "user:elytras/", gen, cfg);
        scanUserDirectory(CloakCraftConfig.customLibraryDir(), CosmeticCategory.LIBRARY_CAPE, "user:library/", gen, cfg);

        // Clear stale active references only if their file was removed from disk
        boolean configDirty = false;
        if (cfg.activeCapeId != null && !this.assetsById.containsKey(cfg.activeCapeId)) {
            cfg.activeCapeId = null;
            configDirty = true;
        }
        if (cfg.activeElytraId != null && !this.assetsById.containsKey(cfg.activeElytraId)) {
            cfg.activeElytraId = null;
            configDirty = true;
        }
        if (configDirty) {
            cfg.save();
        }

        this.initialized = true;
        int validCount = 0;
        for (CosmeticAsset asset : this.assetsById.values()) {
            if (asset.isValid()) {
                validCount++;
            }
        }
        CloakCraftClient.LOGGER.info("CloakCraft loaded {} cosmetic texture(s)", validCount);
        return validCount;
    }

    public void applyFilteringToAll(boolean smooth) {
        for (CosmeticAsset asset : this.assetsById.values()) {
            asset.applyFiltering(smooth);
        }
    }

    public List<CosmeticAsset> listByCategory(CosmeticCategory category, String searchQuery, boolean favoritesOnly) {
        CloakCraftConfig cfg = CloakCraftClient.config();
        List<CosmeticAsset> list = new ArrayList<>();
        for (CosmeticAsset asset : this.assetsById.values()) {
            boolean matchesBucket = asset.category() == category
                || (category == CosmeticCategory.ELYTRA
                    && asset.category() == CosmeticCategory.CAPE
                    && asset.isValid()
                    && asset.hasNativeElytra())
                || (category == CosmeticCategory.CAPE
                    && asset.category() == CosmeticCategory.ELYTRA
                    && asset.isValid()
                    && asset.hasNativeCape());
            if (!matchesBucket) {
                continue;
            }
            if (favoritesOnly && !cfg.isFavorite(asset.id())) {
                continue;
            }
            if (!asset.matchesQuery(searchQuery)) {
                continue;
            }
            list.add(asset);
        }
        list.sort(Comparator
            .comparing((CosmeticAsset a) -> !cfg.isFavorite(a.id()))
            .thenComparing(a -> !a.isValid())
            .thenComparing(a -> a.displayName().toLowerCase(Locale.ROOT)));
        return list;
    }

    @Nullable
    public CosmeticAsset getById(@Nullable String id) {
        if (id == null) {
            return null;
        }
        return this.assetsById.get(id);
    }

    @Nullable
    public CosmeticAsset activeCape() {
        CosmeticAsset asset = getById(CloakCraftClient.config().activeCapeId);
        return (asset != null && asset.isValid()) ? asset : null;
    }

    @Nullable
    public CosmeticAsset activeElytra() {
        CosmeticAsset asset = getById(CloakCraftClient.config().activeElytraId);
        return (asset != null && asset.isValid()) ? asset : null;
    }

    /**
     * Resolves the current frame {@link ClientAsset.ResourceTexture} for the local player's active cape,
     * or {@code null} when CloakCraft is disabled or no custom cape is selected.
     */
    @Nullable
    public ClientAsset.ResourceTexture resolveActiveCapeAsset(boolean forPreview) {
        CloakCraftConfig cfg = CloakCraftClient.config();
        if (!cfg.enabled) {
            return null;
        }
        CosmeticAsset cape = activeCape();
        if (cape == null) {
            return null;
        }
        long elapsed = forPreview ? previewElapsedMs() : currentElapsedMs();
        int idx = cape.resolveFrameIndex(elapsed, cfg.useFileFrameTimings, cfg.globalAnimationFps);
        return cape.frameAsset(idx);
    }

    /**
     * Resolves the current frame {@link ClientAsset.ResourceTexture} for the local player's elytra:
     * <ul>
     *   <li>If an independent custom elytra is equipped, returns its current frame.</li>
     *   <li>Else if {@code mirrorCapeToElytra} is ON and a custom cape is active, mirrors that cape (in frame lockstep when sync is enabled).</li>
     *   <li>Else if a custom cape is active with mirroring OFF, returns vanilla's default elytra texture so the custom cape does not bleed onto wings unexpectedly.</li>
     *   <li>Otherwise returns {@code null} to preserve the player's vanilla skin elytra.</li>
     * </ul>
     */
    @Nullable
    public ClientAsset.ResourceTexture resolveActiveElytraAsset(boolean forPreview) {
        CloakCraftConfig cfg = CloakCraftClient.config();
        if (!cfg.enabled) {
            return null;
        }
        long elapsed = forPreview ? previewElapsedMs() : currentElapsedMs();
        CosmeticAsset elytra = activeElytra();
        if (elytra != null) {
            int idx = elytra.resolveFrameIndex(elapsed, cfg.useFileFrameTimings, cfg.globalAnimationFps);
            return elytra.frameAsset(idx);
        }
        CosmeticAsset cape = activeCape();
        if (cape != null) {
            if (cfg.mirrorCapeToElytra) {
                long wingElapsed = cfg.syncElytraAnimationWithCape ? elapsed : elapsed + 150L;
                int idx = cape.resolveFrameIndex(wingElapsed, cfg.useFileFrameTimings, cfg.globalAnimationFps);
                return cape.frameAsset(idx);
            }
            return VANILLA_ELYTRA_ASSET;
        }
        return null;
    }

    /**
     * Returns the {@link Identifier} of the currently displayed frame for any asset card thumbnail.
     */
    @Nullable
    public Identifier resolveThumbnailFrame(CosmeticAsset asset) {
        if (!asset.isValid()) {
            return null;
        }
        CloakCraftConfig cfg = CloakCraftClient.config();
        int idx = asset.resolveFrameIndex(previewElapsedMs(), cfg.useFileFrameTimings, cfg.globalAnimationFps);
        return asset.frameId(idx);
    }

    /**
     * Copies a user-selected external PNG/GIF file into the appropriate local CloakCraft folder,
     * decodes & validates it, uploads its frames to the GPU, and registers it in the catalog.
     * Must be invoked on the Minecraft render thread.
     */
    public CosmeticAsset importUserFile(Path externalFile, CosmeticCategory targetCategory) throws IOException {
        if (externalFile == null || !Files.isRegularFile(externalFile)) {
            throw new IOException("File does not exist");
        }
        if (!TextureNormalizer.isSupportedExtension(externalFile)) {
            throw new IOException("Only .png and .gif files are supported");
        }
        CloakCraftConfig cfg = CloakCraftClient.config();
        boolean populateElytra = targetCategory != CosmeticCategory.ELYTRA;

        // Validate & decode BEFORE copying so broken files never clutter the user's folder
        DecodedFrames decoded = TextureNormalizer.decodeFile(externalFile, cfg.autoPadNonStandardCapes, populateElytra);
        Path destDir = directoryForCategory(targetCategory);
        Files.createDirectories(destDir);

        String rawName = externalFile.getFileName().toString();
        Path destPath = resolveUniqueDestination(destDir, rawName, externalFile);
        try {
            if (!Files.exists(destPath) || !Files.isSameFile(externalFile, destPath)) {
                Files.copy(externalFile, destPath, StandardCopyOption.REPLACE_EXISTING);
            }
            // Copy sibling .mcmeta file if the user supplied custom animation timings
            Path externalMcmeta = externalFile.resolveSibling(rawName + ".mcmeta");
            if (Files.isRegularFile(externalMcmeta)) {
                Path destMcmeta = destPath.resolveSibling(destPath.getFileName().toString() + ".mcmeta");
                if (!Files.exists(destMcmeta) || !Files.isSameFile(externalMcmeta, destMcmeta)) {
                    Files.copy(externalMcmeta, destMcmeta, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } catch (IOException copyError) {
            decoded.closeAll();
            throw copyError;
        }

        String prefix = idPrefixForCategory(targetCategory);
        String fileName = destPath.getFileName().toString();
        String id = prefix + sanitizeSlug(fileName);
        String displayName = prettifyFileName(fileName);

        // Release old texture if re-importing exact same filename
        CosmeticAsset existing = this.assetsById.remove(id);
        if (existing != null) {
            releaseAsset(existing);
        }

        int gen = this.generationCounter.incrementAndGet();
        List<String> tags = buildAutoTags(decoded, targetCategory);
        CosmeticAsset asset = registerDecodedFrames(
            id,
            displayName,
            "",
            targetCategory,
            destPath,
            false,
            decoded,
            tags,
            gen,
            cfg.smoothTextureFiltering
        );
        this.assetsById.put(id, asset);
        return asset;
    }

    /**
     * Deletes a user-uploaded cosmetic file from disk and releases its GPU textures.
     */
    public boolean deleteUserAsset(String assetId) {
        CosmeticAsset asset = this.assetsById.get(assetId);
        if (asset == null || !asset.isDeletable()) {
            return false;
        }
        Path path = asset.sourcePath();
        if (path != null) {
            try {
                Files.deleteIfExists(path);
                Path mcmeta = path.resolveSibling(path.getFileName().toString() + ".mcmeta");
                Files.deleteIfExists(mcmeta);
            } catch (IOException e) {
                CloakCraftClient.LOGGER.error("Failed to delete cosmetic file {}", path, e);
                return false;
            }
        }
        this.assetsById.remove(assetId);
        releaseAsset(asset);

        CloakCraftConfig cfg = CloakCraftClient.config();
        boolean dirty = false;
        if (assetId.equals(cfg.activeCapeId)) {
            cfg.activeCapeId = null;
            dirty = true;
        }
        if (assetId.equals(cfg.activeElytraId)) {
            cfg.activeElytraId = null;
            dirty = true;
        }
        if (cfg.favorites.remove(assetId)) {
            dirty = true;
        }
        if (dirty) {
            cfg.save();
        }
        return true;
    }

    public static Path directoryForCategory(CosmeticCategory category) {
        return switch (category) {
            case CAPE -> CloakCraftConfig.capesDir();
            case ELYTRA -> CloakCraftConfig.elytrasDir();
            case LIBRARY_CAPE -> CloakCraftConfig.customLibraryDir();
        };
    }

    private static String idPrefixForCategory(CosmeticCategory category) {
        return switch (category) {
            case CAPE -> "user:capes/";
            case ELYTRA -> "user:elytras/";
            case LIBRARY_CAPE -> "user:library/";
        };
    }

    private void loadBundledLibrary(int gen, CloakCraftConfig cfg) {
        try (InputStream catalogStream = CosmeticTextureManager.class.getResourceAsStream(CATALOG_RESOURCE)) {
            if (catalogStream == null) {
                CloakCraftClient.LOGGER.warn("Bundled animated library catalog missing at {}", CATALOG_RESOURCE);
                return;
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(catalogStream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray entries = root.getAsJsonArray("entries");
            if (entries == null) {
                return;
            }
            for (JsonElement elem : entries) {
                if (!elem.isJsonObject()) continue;
                JsonObject obj = elem.getAsJsonObject();
                String slug = obj.get("id").getAsString();
                String name = obj.get("name").getAsString();
                String desc = obj.has("description") ? obj.get("description").getAsString() : "";
                String texPath = "/" + obj.get("texture").getAsString();
                int frameTimeMs = obj.has("frameTimeMs") ? obj.get("frameTimeMs").getAsInt() : 100;
                List<String> tags = new ArrayList<>();
                if (obj.has("tags") && obj.get("tags").isJsonArray()) {
                    for (JsonElement tagEl : obj.getAsJsonArray("tags")) {
                        tags.add(tagEl.getAsString());
                    }
                }
                try (InputStream imgStream = CosmeticTextureManager.class.getResourceAsStream(texPath)) {
                    if (imgStream == null) {
                        CloakCraftClient.LOGGER.warn("Missing bundled cape texture {}", texPath);
                        continue;
                    }
                    DecodedFrames decoded = TextureNormalizer.decodeBundledStrip(imgStream, frameTimeMs, true);
                    String id = "library:" + slug;
                    CosmeticAsset asset = registerDecodedFrames(
                        id,
                        name,
                        desc,
                        CosmeticCategory.LIBRARY_CAPE,
                        null,
                        true,
                        decoded,
                        tags,
                        gen,
                        cfg.smoothTextureFiltering
                    );
                    this.assetsById.put(id, asset);
                } catch (Exception e) {
                    CloakCraftClient.LOGGER.error("Failed to load bundled animated cape '{}'", slug, e);
                }
            }
        } catch (Exception e) {
            CloakCraftClient.LOGGER.error("Failed to read bundled library catalog", e);
        }
    }

    private void scanUserDirectory(Path dir, CosmeticCategory category, String idPrefix, int gen, CloakCraftConfig cfg) {
        if (!Files.isDirectory(dir)) {
            return;
        }
        List<Path> files;
        try (Stream<Path> stream = Files.list(dir)) {
            files = stream
                .filter(Files::isRegularFile)
                .filter(TextureNormalizer::isSupportedExtension)
                .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                .toList();
        } catch (IOException e) {
            CloakCraftClient.LOGGER.error("Failed to scan folder {}", dir, e);
            return;
        }
        boolean populateElytra = category != CosmeticCategory.ELYTRA;
        for (Path file : files) {
            String fileName = file.getFileName().toString();
            String id = idPrefix + sanitizeSlug(fileName);
            String displayName = prettifyFileName(fileName);
            try {
                DecodedFrames decoded = TextureNormalizer.decodeFile(file, cfg.autoPadNonStandardCapes, populateElytra);
                List<String> tags = buildAutoTags(decoded, category);
                CosmeticAsset asset = registerDecodedFrames(
                    id,
                    displayName,
                    "",
                    category,
                    file,
                    false,
                    decoded,
                    tags,
                    gen,
                    cfg.smoothTextureFiltering
                );
                this.assetsById.put(id, asset);
            } catch (Exception e) {
                CloakCraftClient.LOGGER.warn("Skipping invalid texture {}: {}", fileName, e.getMessage());
                this.assetsById.put(id, CosmeticAsset.failed(id, displayName, category, file, e.getMessage()));
            }
        }
    }

    private CosmeticAsset registerDecodedFrames(
        String id,
        String displayName,
        String description,
        CosmeticCategory category,
        @Nullable Path sourcePath,
        boolean bundled,
        DecodedFrames decoded,
        List<String> tags,
        int gen,
        boolean smoothFiltering
    ) {
        TextureManager textureManager = Minecraft.getInstance().getTextureManager();
        String safeKey = sanitizeSlug(id);
        int count = decoded.frames().size();
        List<Identifier> ids = new ArrayList<>(count);
        List<CloakDynamicTexture> textures = new ArrayList<>(count);
        List<ClientAsset.ResourceTexture> clientAssets = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            NativeImage frameImg = decoded.frames().get(i);
            Identifier texId = Identifier.fromNamespaceAndPath(
                CloakCraftClient.MOD_ID,
                "dynamic/g" + gen + "/" + safeKey + "/f" + i
            );
            CloakDynamicTexture dynTex = new CloakDynamicTexture("cloakcraft_" + safeKey + "_f" + i, frameImg, smoothFiltering);
            PlatformCompat.registerDynamicTexture(textureManager, texId, dynTex);
            ids.add(texId);
            textures.add(dynTex);
            // Two-arg constructor binds texturePath directly to our registered DynamicTexture Identifier
            clientAssets.add(new ClientAsset.ResourceTexture(texId, texId));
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
            ids,
            textures,
            clientAssets,
            decoded.durationsMs(),
            tags,
            decoded.hasNativeCape(),
            decoded.hasNativeElytra(),
            decoded.elytraPreviewU(),
            null
        );
    }

    private void releaseAllGpuTextures() {
        for (CosmeticAsset asset : this.assetsById.values()) {
            releaseAsset(asset);
        }
    }

    private void releaseAsset(CosmeticAsset asset) {
        Minecraft mc = Minecraft.getInstance();
        TextureManager textureManager = mc != null ? mc.getTextureManager() : null;
        if (textureManager == null) {
            return;
        }
        List<Identifier> ids = asset.frameIds();
        List<CloakDynamicTexture> textures = asset.textures();
        for (int i = 0; i < ids.size(); i++) {
            CloakDynamicTexture tex = i < textures.size() ? textures.get(i) : null;
            PlatformCompat.releaseDynamicTexture(textureManager, ids.get(i), tex);
        }
    }

    private static Path resolveUniqueDestination(Path dir, String rawFileName, Path source) throws IOException {
        String safeFile = rawFileName.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (safeFile.isBlank() || safeFile.startsWith(".")) {
            safeFile = "custom_cape.png";
        }
        Path candidate = dir.resolve(safeFile);
        if (!Files.exists(candidate) || Files.isSameFile(source, candidate)) {
            return candidate;
        }
        int dot = safeFile.lastIndexOf('.');
        String stem = dot > 0 ? safeFile.substring(0, dot) : safeFile;
        String ext = dot > 0 ? safeFile.substring(dot) : ".png";
        for (int n = 2; n < 1000; n++) {
            Path alt = dir.resolve(stem + "_" + n + ext);
            if (!Files.exists(alt)) {
                return alt;
            }
        }
        return dir.resolve(stem + "_" + System.currentTimeMillis() + ext);
    }

    private static List<String> buildAutoTags(DecodedFrames decoded, CosmeticCategory category) {
        List<String> tags = new ArrayList<>();
        tags.add(decoded.sourceFormat().toLowerCase(Locale.ROOT));
        if (decoded.frames().size() > 1) {
            tags.add("animated");
        }
        if (decoded.frameWidth() > 64 || decoded.frameHeight() > 32) {
            tags.add("hd");
        }
        if (decoded.isCombinedSheet()) {
            tags.add("cape");
            tags.add("elytra");
            tags.add("combined");
            tags.add("both");
            tags.add("sheet");
        } else if (category == CosmeticCategory.ELYTRA || decoded.hasNativeElytra()) {
            tags.add("elytra");
        } else {
            tags.add("cape");
        }
        return Collections.unmodifiableList(tags);
    }

    private static String sanitizeSlug(String raw) {
        String lower = raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
        return lower.isBlank() ? "asset" : lower;
    }

    private static String prettifyFileName(String fileName) {
        int dot = fileName.lastIndexOf('.');
        String stem = dot > 0 ? fileName.substring(0, dot) : fileName;
        String spaced = stem.replace('_', ' ').replace('-', ' ').trim();
        if (spaced.isEmpty()) {
            return fileName;
        }
        StringBuilder sb = new StringBuilder(spaced.length());
        boolean capNext = true;
        for (int i = 0; i < spaced.length(); i++) {
            char c = spaced.charAt(i);
            if (Character.isWhitespace(c)) {
                capNext = true;
                sb.append(' ');
            } else if (capNext) {
                sb.append(Character.toUpperCase(c));
                capNext = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
