package com.cloakcraft;

import com.cloakcraft.compat.PlatformCompat;
import com.cloakcraft.config.CloakCraftConfig;
import com.cloakcraft.gui.CloakCraftScreen;
import com.cloakcraft.texture.CosmeticTextureManager;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main client entrypoint for CloakCraft (Fabric 1.21.11–26.4.1, client-side only).
 */
public final class CloakCraftClient implements ClientModInitializer {
    public static final String MOD_ID = "cloakcraft";
    public static final Logger LOGGER = LoggerFactory.getLogger("CloakCraft");

    private static CloakCraftConfig config;
    private static CosmeticTextureManager textureManager;

    private static KeyMapping.Category keyCategory;
    private static KeyMapping openWardrobeKey;
    private static KeyMapping toggleEnabledKey;

    @Override
    public void onInitializeClient() {
        config = CloakCraftConfig.load();
        textureManager = new CosmeticTextureManager();

        keyCategory = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "main")
        );

        openWardrobeKey = PlatformCompat.registerKeyMapping(new KeyMapping(
            "key.cloakcraft.open_menu",
            InputConstants.KEY_M,
            keyCategory
        ));

        toggleEnabledKey = PlatformCompat.registerKeyMapping(new KeyMapping(
            "key.cloakcraft.toggle_enabled",
            InputConstants.UNKNOWN.getValue(),
            keyCategory
        ));

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
        LOGGER.info("CloakCraft initialized for Minecraft {} (client-side only, press M to open wardrobe)",
            PlatformCompat.minecraftVersion());
    }

    private void onClientTick(Minecraft client) {
        if (!textureManager.isInitialized()) {
            textureManager.ensureInitialized();
        }
        while (openWardrobeKey.consumeClick()) {
            if (PlatformCompat.currentScreen(client) == null) {
                PlatformCompat.setScreen(client, new CloakCraftScreen(null));
            }
        }
        while (toggleEnabledKey.consumeClick()) {
            config.enabled = !config.enabled;
            config.save();
            if (client.player != null) {
                PlatformCompat.sendActionBar(
                    client.player,
                    Component.translatable(config.enabled
                        ? "screen.cloakcraft.toast.toggled_on"
                        : "screen.cloakcraft.toast.toggled_off")
                );
            }
        }
    }

    public static CloakCraftConfig config() {
        if (config == null) {
            config = CloakCraftConfig.load();
        }
        return config;
    }

    public static CosmeticTextureManager textures() {
        if (textureManager == null) {
            textureManager = new CosmeticTextureManager();
        }
        return textureManager;
    }
}
