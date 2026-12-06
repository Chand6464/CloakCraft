package com.cloakcraft.config;

import com.cloakcraft.CloakCraftClient;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Persistent client-side configuration stored in {@code config/cloakcraft/config.json}.
 */
public final class CloakCraftConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().serializeNulls().create();

    public boolean enabled = true;
    @Nullable
    public String activeCapeId = null;
    @Nullable
    public String activeElytraId = null;
    public boolean mirrorCapeToElytra = true;
    public WearMode wearMode = WearMode.TOGETHER;
    public float capeOffsetWithElytra = 0.035F;
    public int globalAnimationFps = 10;
    public boolean useFileFrameTimings = true;
    public boolean syncElytraAnimationWithCape = true;
    public boolean smoothTextureFiltering = false;
    public boolean showSkinMenuButton = true;
    public boolean autoPadNonStandardCapes = true;
    public Set<String> favorites = new LinkedHashSet<>();

    public static Path rootDir() {
        return FabricLoader.getInstance().getConfigDir().resolve(CloakCraftClient.MOD_ID);
    }

    public static Path capesDir() {
        return rootDir().resolve("capes");
    }

    public static Path elytrasDir() {
        return rootDir().resolve("elytras");
    }

    public static Path customLibraryDir() {
        return rootDir().resolve("library");
    }

    public static Path configFile() {
        return rootDir().resolve("config.json");
    }

    public static void ensureDirectories() {
        try {
            Files.createDirectories(rootDir());
            Files.createDirectories(capesDir());
            Files.createDirectories(elytrasDir());
            Files.createDirectories(customLibraryDir());
        } catch (IOException e) {
            CloakCraftClient.LOGGER.error("Failed to create CloakCraft config directories", e);
        }
    }

    public static CloakCraftConfig load() {
        ensureDirectories();
        Path file = configFile();
        if (!Files.exists(file)) {
            CloakCraftConfig fresh = new CloakCraftConfig();
            fresh.save();
            return fresh;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            CloakCraftConfig loaded = GSON.fromJson(reader, CloakCraftConfig.class);
            if (loaded == null) {
                loaded = new CloakCraftConfig();
            }
            loaded.sanitize();
            return loaded;
        } catch (IOException | JsonParseException e) {
            CloakCraftClient.LOGGER.warn("Could not read CloakCraft config; falling back to defaults", e);
            CloakCraftConfig fallback = new CloakCraftConfig();
            fallback.save();
            return fallback;
        }
    }

    public void sanitize() {
        if (this.wearMode == null) {
            this.wearMode = WearMode.TOGETHER;
        }
        if (this.favorites == null) {
            this.favorites = new LinkedHashSet<>();
        }
        this.capeOffsetWithElytra = Math.max(0.0F, Math.min(0.15F, this.capeOffsetWithElytra));
        this.globalAnimationFps = Math.max(1, Math.min(30, this.globalAnimationFps));
        if (this.activeCapeId != null && this.activeCapeId.isBlank()) {
            this.activeCapeId = null;
        }
        if (this.activeElytraId != null && this.activeElytraId.isBlank()) {
            this.activeElytraId = null;
        }
    }

    public void save() {
        sanitize();
        ensureDirectories();
        Path file = configFile();
        Path tmp = file.resolveSibling("config.json.tmp");
        try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            GSON.toJson(this, writer);
        } catch (IOException e) {
            CloakCraftClient.LOGGER.error("Failed to write CloakCraft temporary config file", e);
            return;
        }
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException inner) {
                CloakCraftClient.LOGGER.error("Failed to replace CloakCraft config file", inner);
            }
        } catch (IOException e) {
            CloakCraftClient.LOGGER.error("Failed to move CloakCraft config file into place", e);
        }
    }

    public boolean isFavorite(String assetId) {
        return this.favorites.contains(assetId);
    }

    public boolean toggleFavorite(String assetId) {
        boolean nowFav;
        if (this.favorites.contains(assetId)) {
            this.favorites.remove(assetId);
            nowFav = false;
        } else {
            this.favorites.add(assetId);
            nowFav = true;
        }
        save();
        return nowFav;
    }

    public void resetSelections() {
        this.activeCapeId = null;
        this.activeElytraId = null;
        save();
    }
}
