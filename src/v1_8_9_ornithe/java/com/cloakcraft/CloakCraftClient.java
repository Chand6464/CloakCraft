package com.cloakcraft;

import com.cloakcraft.config.CloakCraftConfig;
import com.cloakcraft.gui.CloakCraftScreen;
import com.cloakcraft.texture.CosmeticTextureManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.options.KeyBinding;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.resource.Identifier;
import net.ornithemc.osl.entrypoints.api.client.ClientModInitializer;
import net.ornithemc.osl.keybinds.api.KeybindEvents;
import net.ornithemc.osl.keybinds.api.KeybindRegistry;
import net.ornithemc.osl.lifecycle.api.client.MinecraftClientEvents;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

/**
 * CloakCraft client entrypoint for Minecraft 1.8.9 on Ornithe (cape-only edition).
 * 100% client-side; zero server communication or packet hooks.
 */
public final class CloakCraftClient implements ClientModInitializer {
    public static final String MOD_ID = "cloakcraft";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    private static CloakCraftConfig config;
    private static CosmeticTextureManager textureManager;

    private static final Queue<Runnable> MAIN_THREAD_QUEUE = new ConcurrentLinkedQueue<Runnable>();

    private static KeyBinding openMenuKey;
    private static KeyBinding toggleEnabledKey;

    @Override
    public void initClient() {
        config = CloakCraftConfig.load();
        textureManager = new CosmeticTextureManager();

        KeybindEvents.REGISTER_KEYBINDS.register(new Runnable() {
            @Override
            public void run() {
                openMenuKey = KeybindRegistry.register(
                    "key.cloakcraft.open_menu",
                    Keyboard.KEY_M,
                    "key.category.cloakcraft.main"
                );
                toggleEnabledKey = KeybindRegistry.register(
                    "key.cloakcraft.toggle_enabled",
                    Keyboard.KEY_NONE,
                    "key.category.cloakcraft.main"
                );
            }
        });

        MinecraftClientEvents.TICK_END.register(new Consumer<Minecraft>() {
            @Override
            public void accept(Minecraft client) {
                onClientTick(client);
            }
        });

        LOGGER.info("CloakCraft 1.8.9 (Ornithe) cape wardrobe initialized (press M in-game to open)");
    }

    public static void runOnClientThread(Runnable task) {
        if (task != null) {
            MAIN_THREAD_QUEUE.offer(task);
        }
    }

    public static void onClientTick(Minecraft client) {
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
        while (openMenuKey != null && openMenuKey.consumeClick()) {
            if (client.screen == null) {
                client.openScreen(new CloakCraftScreen(null));
            }
        }
        while (toggleEnabledKey != null && toggleEnabledKey.consumeClick()) {
            config.enabled = !config.enabled;
            config.save();
            if (client.gui != null) {
                String key = config.enabled
                    ? "screen.cloakcraft.toast.toggled_on"
                    : "screen.cloakcraft.toast.toggled_off";
                client.gui.setOverlayMessage(I18n.translate(key), false);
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
