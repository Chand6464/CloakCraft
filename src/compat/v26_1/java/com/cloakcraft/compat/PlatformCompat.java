package com.cloakcraft.compat;

import com.cloakcraft.texture.CloakDynamicTexture;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;

/**
 * Version-specific Minecraft & Fabric API bridge for Minecraft 26.1.x.
 */
public final class PlatformCompat {
    public static final int FULL_BRIGHT = LightCoordsUtil.FULL_BRIGHT;

    private static final String MC_VERSION = FabricLoader.getInstance()
        .getModContainer("minecraft")
        .map(c -> c.getMetadata().getVersion().getFriendlyString())
        .orElse("26.1");

    private PlatformCompat() {
    }

    public static KeyMapping registerKeyMapping(KeyMapping mapping) {
        return KeyMappingHelper.registerKeyMapping(mapping);
    }

    public static void sendActionBar(LocalPlayer player, Component message) {
        player.sendOverlayMessage(message);
    }

    public static void openFolder(Path dir) {
        Util.getPlatform().openPath(dir);
    }

    @Nullable
    public static Screen currentScreen(Minecraft client) {
        return client.screen;
    }

    public static void setScreen(Minecraft client, @Nullable Screen screen) {
        client.setScreen(screen);
    }

    public static void registerDynamicTexture(TextureManager textureManager, Identifier id, CloakDynamicTexture texture) {
        textureManager.register(id, texture);
    }

    public static void releaseDynamicTexture(
        TextureManager textureManager,
        Identifier id,
        @Nullable CloakDynamicTexture texture
    ) {
        textureManager.release(id);
    }

    public static String minecraftVersion() {
        return MC_VERSION;
    }
}
