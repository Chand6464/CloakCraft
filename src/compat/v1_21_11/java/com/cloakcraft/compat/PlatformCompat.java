package com.cloakcraft.compat;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.nio.file.Path;

/**
 * Version-specific Minecraft & Fabric API bridge for Minecraft 1.21.11.
 */
public final class PlatformCompat {
    public static final int FULL_BRIGHT = LightTexture.FULL_BRIGHT;

    private static final String MC_VERSION = FabricLoader.getInstance()
        .getModContainer("minecraft")
        .map(c -> c.getMetadata().getVersion().getFriendlyString())
        .orElse("1.21.11");

    private PlatformCompat() {
    }

    public static KeyMapping registerKeyMapping(KeyMapping mapping) {
        return KeyBindingHelper.registerKeyBinding(mapping);
    }

    public static void sendActionBar(LocalPlayer player, Component message) {
        player.displayClientMessage(message, true);
    }

    public static void openFolder(Path dir) {
        Util.getPlatform().openPath(dir);
    }

    public static String minecraftVersion() {
        return MC_VERSION;
    }
}
