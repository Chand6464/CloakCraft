package com.cloakcraft.render;

import com.cloakcraft.CloakCraftClient;
import com.cloakcraft.texture.CosmeticAsset;
import com.mojang.blaze3d.platform.GLX;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.Window;
import net.minecraft.entity.player.ClientPlayerEntity;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

/**
 * Renders the 360-degree rotatable live 3D player preview in CloakCraft 1.8.9
 * when inside a world, or an animated 2D swatch fallback on the title screen.
 */
public final class PlayerPreviewRenderer {
    private PlayerPreviewRenderer() {
    }

    public static void renderStagePreview(
        int x,
        int y,
        int width,
        int height,
        float yawDeg,
        float pitchDeg
    ) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || width < 20 || height < 20) {
            return;
        }

        ClientPlayerEntity player = client.player;
        if (player == null) {
            renderTitleScreenCapeFallback(client, x, y, width, height);
            return;
        }

        EntityRenderDispatcher dispatcher = client.getEntityRenderManager();
        if (dispatcher == null) {
            renderTitleScreenCapeFallback(client, x, y, width, height);
            return;
        }

        Window window = new Window(client);
        int scaleFactor = Math.max(1, window.getScaleFactor());
        int displayHeight = Math.max(1, Display.getHeight());
        int scissorX = x * scaleFactor;
        int scissorY = Math.max(0, displayHeight - (y + height) * scaleFactor);
        int scissorW = Math.max(1, width * scaleFactor);
        int scissorH = Math.max(1, height * scaleFactor);

        int scale = Math.max(20, Math.min(height / 3 + 12, width / 2));
        float cx = x + width * 0.5F;
        float bottomY = y + height * 0.84F;

        float savedBodyYaw = player.bodyYaw;
        float savedPrevBodyYaw = player.prevBodyYaw;
        float savedYaw = player.yaw;
        float savedPrevYaw = player.prevYaw;
        float savedPitch = player.pitch;
        float savedPrevPitch = player.prevPitch;
        float savedHeadYaw = player.headYaw;
        float savedPrevHeadYaw = player.prevHeadYaw;
        boolean savedShadows = dispatcher.shouldRenderShadows();

        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(scissorX, scissorY, scissorW, scissorH);

        GlStateManager.enableColorMaterial();
        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, bottomY, 60.0F);
        GlStateManager.scale((float) (-scale), (float) scale, (float) scale);
        GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);

        GlStateManager.rotate(135.0F, 0.0F, 1.0F, 0.0F);
        DiffuseLighting.enableNormally();
        GlStateManager.rotate(-135.0F, 0.0F, 1.0F, 0.0F);

        // Apply full 360 orbit pitch & yaw so back-facing cape views rotate smoothly
        GlStateManager.rotate(pitchDeg, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(yawDeg, 0.0F, 1.0F, 0.0F);

        player.bodyYaw = 0.0F;
        player.prevBodyYaw = 0.0F;
        player.yaw = 0.0F;
        player.prevYaw = 0.0F;
        player.pitch = 0.0F;
        player.prevPitch = 0.0F;
        player.headYaw = 0.0F;
        player.prevHeadYaw = 0.0F;

        try {
            GlStateManager.translate(0.0F, 0.0F, 0.0F);
            dispatcher.setYaw(180.0F);
            dispatcher.setRenderShadows(false);
            dispatcher.render(player, 0.0D, 0.0D, 0.0D, 0.0F, 1.0F);
        } finally {
            dispatcher.setRenderShadows(savedShadows);
            player.bodyYaw = savedBodyYaw;
            player.prevBodyYaw = savedPrevBodyYaw;
            player.yaw = savedYaw;
            player.prevYaw = savedPrevYaw;
            player.pitch = savedPitch;
            player.prevPitch = savedPrevPitch;
            player.headYaw = savedHeadYaw;
            player.prevHeadYaw = savedPrevHeadYaw;

            GlStateManager.popMatrix();
            DiffuseLighting.disable();
            GlStateManager.disableRescaleNormal();
            GlStateManager.activeTexture(GLX.lightmapTextureUnit);
            GlStateManager.disableTexture();
            GlStateManager.activeTexture(GLX.textureUnit);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
    }

    private static void renderTitleScreenCapeFallback(
        MinecraftClient client,
        int x,
        int y,
        int width,
        int height
    ) {
        String activeId = CloakCraftClient.config().activeCapeId;
        CosmeticAsset asset = CloakCraftClient.textures().get(activeId);
        Identifier texId = (asset != null && asset.isValid() && CloakCraftClient.config().enabled)
            ? CloakCraftClient.textures().resolveFrameId(asset)
            : null;

        int maxH = Math.max(40, height - 30);
        int maxW = Math.max(26, width - 24);
        int capeW = Math.min(maxW, (int) (maxH * (10.0F / 16.0F)));
        int capeH = Math.max(40, (int) (capeW * (16.0F / 10.0F)));
        int cx = x + (width - capeW) / 2;
        int cy = y + Math.max(10, (height - capeH) / 2 - 4);

        DrawableHelper.fill(cx - 2, cy - 2, cx + capeW + 2, cy + capeH + 2, 0xFF2A3346);
        DrawableHelper.fill(cx - 1, cy - 1, cx + capeW + 1, cy + capeH + 1, 0xFF0E131D);

        if (texId != null) {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.enableBlend();
            client.getTextureManager().bindTexture(texId);
            DrawableHelper.drawTexture(cx, cy, 1.0F, 1.0F, 10, 16, capeW, capeH, 64.0F, 32.0F);
        } else {
            DrawableHelper.fill(cx + 2, cy + 2, cx + capeW - 2, cy + capeH - 2, 0xFF172031);
            String none = "Vanilla / None";
            int tw = client.textRenderer.getStringWidth(none);
            client.textRenderer.drawWithShadow(none, cx + (capeW - tw) / 2.0F, cy + capeH / 2.0F - 4.0F, 0xFF94A3B8);
        }
    }
}
