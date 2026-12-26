package com.cloakcraft.render;

import com.cloakcraft.CloakCraftClient;
import com.cloakcraft.texture.CosmeticAsset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.gui.GuiElement;
import net.minecraft.client.render.Window;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.platform.GLX;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.platform.Lighting;
import net.minecraft.resource.Identifier;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

/**
 * Renders the 360-degree rotatable live 3D player preview in CloakCraft 1.8.9 (Ornithe)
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
        Minecraft client = Minecraft.getInstance();
        if (client == null || width < 20 || height < 20) {
            return;
        }

        LocalClientPlayerEntity player = client.player;
        if (player == null) {
            renderTitleScreenCapeFallback(client, x, y, width, height);
            return;
        }

        EntityRenderDispatcher dispatcher = client.getEntityRenderDispatcher();
        if (dispatcher == null) {
            renderTitleScreenCapeFallback(client, x, y, width, height);
            return;
        }

        Window window = new Window(client);
        int scaleFactor = Math.max(1, window.getScale());
        int displayHeight = Math.max(1, Display.getHeight());
        int scissorX = x * scaleFactor;
        int scissorY = Math.max(0, displayHeight - (y + height) * scaleFactor);
        int scissorW = Math.max(1, width * scaleFactor);
        int scissorH = Math.max(1, height * scaleFactor);

        int scale = Math.max(20, Math.min(height / 3 + 12, width / 2));
        float cx = x + width * 0.5F;
        float bottomY = y + height * 0.84F;

        float savedBodyYaw = player.bodyYaw;
        float savedLastBodyYaw = player.lastBodyYaw;
        float savedYaw = player.yaw;
        float savedLastYaw = player.lastYaw;
        float savedPitch = player.pitch;
        float savedLastPitch = player.lastPitch;
        float savedHeadYaw = player.headYaw;
        float savedLastHeadYaw = player.lastHeadYaw;
        boolean savedShadows = dispatcher.shouldRenderShadow();

        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(scissorX, scissorY, scissorW, scissorH);

        GlStateManager.enableColorMaterial();
        GlStateManager.pushMatrix();
        GlStateManager.translatef(cx, bottomY, 60.0F);
        GlStateManager.scalef((float) (-scale), (float) scale, (float) scale);
        GlStateManager.rotatef(180.0F, 0.0F, 0.0F, 1.0F);

        GlStateManager.rotatef(135.0F, 0.0F, 1.0F, 0.0F);
        Lighting.turnOn();
        GlStateManager.rotatef(-135.0F, 0.0F, 1.0F, 0.0F);

        // Apply full 360 orbit pitch & yaw so back-facing cape views rotate smoothly
        GlStateManager.rotatef(pitchDeg, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotatef(yawDeg, 0.0F, 1.0F, 0.0F);

        player.bodyYaw = 0.0F;
        player.lastBodyYaw = 0.0F;
        player.yaw = 0.0F;
        player.lastYaw = 0.0F;
        player.pitch = 0.0F;
        player.lastPitch = 0.0F;
        player.headYaw = 0.0F;
        player.lastHeadYaw = 0.0F;

        try {
            GlStateManager.translatef(0.0F, 0.0F, 0.0F);
            dispatcher.setCameraYaw(180.0F);
            dispatcher.setRenderShadow(false);
            dispatcher.render(player, 0.0D, 0.0D, 0.0D, 0.0F, 1.0F);
        } finally {
            dispatcher.setRenderShadow(savedShadows);
            player.bodyYaw = savedBodyYaw;
            player.lastBodyYaw = savedLastBodyYaw;
            player.yaw = savedYaw;
            player.lastYaw = savedLastYaw;
            player.pitch = savedPitch;
            player.lastPitch = savedLastPitch;
            player.headYaw = savedHeadYaw;
            player.lastHeadYaw = savedLastHeadYaw;

            GlStateManager.popMatrix();
            Lighting.turnOff();
            GlStateManager.disableRescaleNormal();
            GlStateManager.activeTexture(GLX.GL_TEXTURE1);
            GlStateManager.disableTexture();
            GlStateManager.activeTexture(GLX.GL_TEXTURE0);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
    }

    private static void renderTitleScreenCapeFallback(
        Minecraft client,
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

        GuiElement.fill(cx - 2, cy - 2, cx + capeW + 2, cy + capeH + 2, 0xFF2A3346);
        GuiElement.fill(cx - 1, cy - 1, cx + capeW + 1, cy + capeH + 1, 0xFF0E131D);

        if (texId != null) {
            GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.enableBlend();
            client.getTextureManager().bind(texId);
            GuiElement.drawTexture(cx, cy, 1.0F, 1.0F, 10, 16, capeW, capeH, 64.0F, 32.0F);
        } else {
            GuiElement.fill(cx + 2, cy + 2, cx + capeW - 2, cy + capeH - 2, 0xFF172031);
            String none = "Vanilla / None";
            int tw = client.textRenderer.getWidth(none);
            client.textRenderer.drawWithShadow(none, cx + (capeW - tw) / 2.0F, cy + capeH / 2.0F - 4.0F, 0xFF94A3B8);
        }
    }
}
