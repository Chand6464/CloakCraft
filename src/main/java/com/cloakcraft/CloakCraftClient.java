package com.cloakcraft;

import com.cloakcraft.config.CloakCraftConfig;
import com.cloakcraft.gui.CloakCraftScreen;
import com.cloakcraft.texture.CosmeticTextureManager;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main client entrypoint for CloakCraft (Fabric 1.21.11, Loader 0.20.1, Official Mojang mappings).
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

        openWardrobeKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.cloakcraft.open_menu",
            InputConstants.Type.KEYBOARD,
            GLFW.GLFW_KEY_M,
            keyCategory
        ));

        toggleEnabledKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.cloakcraft.toggle_enabled",
            InputConstants.Type.KEYBOARD,
            InputConstants.UNKNOWN.getValue(),
            keyCategory
        ));

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
        LOGGER.info("CloakCraft initialized (client-side only, press M to open wardrobe)");
    }

    private void onClientTick(Minecraft client) {
        if (!textureManager.isInitialized()) {
            textureManager.ensureInitialized();
        }
        while (openWardrobeKey.consumeClick()) {
            if (client.screen == null) {
                client.setScreen(new CloakCraftScreen(null));
            }
        }
        while (toggleEnabledKey.consumeClick()) {
            config.enabled = !config.enabled;
            config.save();
            if (client.player != null) {
                client.player.displayClientMessage(
                    Component.translatable(config.enabled
                        ? "screen.cloakcraft.toast.toggled_on"
                        : "screen.cloakcraft.toast.toggled_off"),
                    true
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
