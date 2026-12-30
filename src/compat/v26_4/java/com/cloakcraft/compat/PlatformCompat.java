package com.cloakcraft.compat;

import com.cloakcraft.texture.CloakDynamicTexture;
import com.mojang.blaze3d.Blaze3D;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;

/**
 * Version-specific Minecraft & Fabric API bridge for Minecraft 26.4.x
 * (SDL3 + {@link ExternalTextureProvider} / {@code TextureHandle}).
 */
public final class PlatformCompat {
    public static final int FULL_BRIGHT = LightCoordsUtil.FULL_BRIGHT;

    private static final String MC_VERSION = FabricLoader.getInstance()
        .getModContainer("minecraft")
        .map(c -> c.getMetadata().getVersion().getFriendlyString())
        .orElse("26.4");

    private PlatformCompat() {
    }

    public static KeyMapping registerKeyMapping(KeyMapping mapping) {
        return KeyMappingHelper.registerKeyMapping(mapping);
    }

    public static void sendActionBar(LocalPlayer player, Component message) {
        player.sendOverlayMessage(message);
    }

    public static void openFolder(Path dir) {
        Blaze3D.openPath(dir);
    }

    @Nullable
    public static Screen currentScreen(Minecraft client) {
        return client.gui.screen();
    }

    public static void setScreen(Minecraft client, @Nullable Screen screen) {
        client.gui.setScreen(screen);
    }

    public static void registerDynamicTexture(TextureManager textureManager, Identifier id, CloakDynamicTexture texture) {
        textureManager.registerProvider(id, new ExternalTextureProvider(texture, texture::dumpContents));
    }

    public static void releaseDynamicTexture(
        TextureManager textureManager,
        Identifier id,
        @Nullable CloakDynamicTexture texture
    ) {
        textureManager.release(id);
        if (texture != null) {
            texture.close();
        }
    }

    public static String minecraftVersion() {
        return MC_VERSION;
    }
}
