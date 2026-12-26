package com.cloakcraft;

import com.cloakcraft.config.CloakCraftConfig;
import com.cloakcraft.gui.CloakCraftScreen;
import com.cloakcraft.texture.CosmeticTextureManager;
import net.fabricmc.api.ClientModInitializer;
import net.legacyfabric.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.util.Identifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

/**
 * CloakCraft client entrypoint for Minecraft 1.8.9 (cape-only edition).
 * 100% client-side; zero server communication or packet hooks.
 */
public final class CloakCraftClient implements ClientModInitializer {
    public static final String MOD_ID = "cloakcraft";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    private static CloakCraftConfig config;
    private static CosmeticTextureManager textureManager;

    private static final java.util.Queue<Runnable> MAIN_THREAD_QUEUE =
        new java.util.concurrent.ConcurrentLinkedQueue<Runnable>();

    private static KeyBinding openMenuKey;
    private static KeyBinding toggleEnabledKey;

    @Override
    public void onInitializeClient() {
        config = CloakCraftConfig.load();
        textureManager = new CosmeticTextureManager();

        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.cloakcraft.open_menu",
            Keyboard.KEY_M,
            "key.category.cloakcraft.main"
        ));

        toggleEnabledKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.cloakcraft.toggle_enabled",
            Keyboard.KEY_NONE,
            "key.category.cloakcraft.main"
        ));

        LOGGER.info("CloakCraft 1.8.9 cape wardrobe initialized (press M in-game to open)");
    }

    public static void runOnClientThread(Runnable task) {
        if (task != null) {
            MAIN_THREAD_QUEUE.offer(task);
        }
    }

    public static void onClientTick(MinecraftClient client) {
        Runnable queued;
        while ((queued = MAIN_THREAD_QUEUE.poll()) != null) {
            try {
                queued.run();
            } catch (Throwable t) {
                LOGGER.warn("Error executing queued CloakCraft client task", t);
            }
        }
        if (client == null || config == null || textureManager == null) {
            return;
        }
        while (openMenuKey != null && openMenuKey.wasPressed()) {
            if (client.currentScreen == null) {
                client.setScreen(new CloakCraftScreen(null));
            }
        }
        while (toggleEnabledKey != null && toggleEnabledKey.wasPressed()) {
            config.enabled = !config.enabled;
            config.save();
            if (client.inGameHud != null) {
                String key = config.enabled
                    ? "screen.cloakcraft.toast.toggled_on"
                    : "screen.cloakcraft.toast.toggled_off";
                client.inGameHud.setOverlayMessage(I18n.translate(key), false);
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

    public static Identifier getActiveCapeTexture() {
        return textures().resolveActiveCapeTexture();
    }

    public static boolean hasActiveCustomCape() {
        return getActiveCapeTexture() != null;
    }
}
