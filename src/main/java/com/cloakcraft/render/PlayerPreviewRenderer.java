package com.cloakcraft.render;

import com.cloakcraft.CloakCraftClient;
import com.cloakcraft.config.CloakCraftConfig;
import com.cloakcraft.config.WearMode;
import com.cloakcraft.texture.CosmeticAsset;
import com.cloakcraft.texture.CosmeticTextureManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Renders the live rotatable 3D player model preview inside {@link com.cloakcraft.gui.CloakCraftScreen}
 * when in a world, and provides a faithful animated 2.5D cape + elytra UV stage when opened
 * from the main title screen (where {@code minecraft.player == null}).
 */
public final class PlayerPreviewRenderer {
    private static final Identifier VANILLA_ELYTRA_TEX =
        Identifier.withDefaultNamespace("textures/entity/equipment/wings/elytra.png");

    private PlayerPreviewRenderer() {
    }

    public static void render(
        GuiGraphics graphics,
        Font font,
        int x0,
        int y0,
        int x1,
        int y1,
        float yawDegrees,
        float pitchDegrees,
        boolean showElytra,
        boolean glidingPose
    ) {
        Minecraft mc = Minecraft.getInstance();
        int width = x1 - x0;
        int height = y1 - y0;
        if (width <= 10 || height <= 10) {
            return;
        }

        // Subtle studio floor horizon & pedestal glow
        int floorY = y1 - Math.max(22, height / 6);
        graphics.fill(x0 + 1, floorY, x1 - 1, y1 - 1, 0x331E293B);
        graphics.fill(x0 + width / 5, floorY + 2, x1 - width / 5, floorY + 4, 0x4438BDF8);

        if (mc != null && mc.player != null) {
            renderLivePlayer3D(graphics, mc, x0, y0, x1, y1, yawDegrees, pitchDegrees, showElytra, glidingPose);
        } else {
            renderTitleScreenStage(graphics, font, x0, y0, x1, y1, yawDegrees, showElytra, glidingPose);
        }
    }

    private static void renderLivePlayer3D(
        GuiGraphics graphics,
        Minecraft mc,
        int x0,
        int y0,
        int x1,
        int y1,
        float yawDegrees,
        float pitchDegrees,
        boolean showElytra,
        boolean glidingPose
    ) {
        EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        EntityRenderState extracted;
        LocalRenderContext.beginPreviewExtract();
        try {
            extracted = dispatcher.extractEntity(mc.player, 1.0F);
        } finally {
            LocalRenderContext.endPreviewExtract();
        }

        if (!(extracted instanceof AvatarRenderState avatarState)) {
            return;
        }

        boolean effectiveGliding = glidingPose && showElytra;
        avatarState.nameTag = null;
        avatarState.lightCoords = LightTexture.FULL_BRIGHT;
        avatarState.bodyRot = 0.0F;
        avatarState.yRot = 0.0F;
        avatarState.xRot = 0.0F;
        avatarState.showCape = true;
        avatarState.isFallFlying = effectiveGliding;
        avatarState.chestEquipment = showElytra ? new ItemStack(Items.ELYTRA) : ItemStack.EMPTY;

        LocalRenderContext.markPreviewState(avatarState, effectiveGliding);

        float stageW = x1 - x0;
        float stageH = y1 - y0;
        float scale = Math.max(22.0F, Math.min(stageW * 0.36F, stageH * 0.36F));
        if (effectiveGliding) {
            scale *= 0.84F;
        }

        float yawRad = (float) Math.toRadians(yawDegrees);
        float pitchRad = (float) Math.toRadians(pitchDegrees);

        // Upright flip (PI on Z), apply user orbit pitch & yaw, plus tilt forward when previewing glide
        Quaternionf pose = new Quaternionf()
            .rotateZ((float) Math.PI)
            .rotateX(pitchRad)
            .rotateY(yawRad);
        if (effectiveGliding) {
            pose.rotateX((float) Math.toRadians(52.0F));
        }

        Quaternionf cameraAngle = new Quaternionf().rotateX(pitchRad * 0.25F);
        Vector3f translation = new Vector3f(
            0.0F,
            effectiveGliding ? avatarState.boundingBoxHeight * 0.42F : avatarState.boundingBoxHeight * 0.50F + 0.06F,
            0.0F
        );

        graphics.submitEntityRenderState(
            avatarState,
            scale,
            translation,
            pose,
            cameraAngle,
            x0,
            y0,
            x1,
            y1
        );
    }

    /**
     * Clean animated fallback preview when opened from the main menu before entering a world.
     * Accurately visualizes active cape, independent/mirrored elytra wings, wear mode,
     * animation play/pause, and front/back facing angle.
     */
    private static void renderTitleScreenStage(
        GuiGraphics graphics,
        Font font,
        int x0,
        int y0,
        int x1,
        int y1,
        float yawDegrees,
        boolean showElytra,
        boolean glidingPose
    ) {
        CloakCraftConfig cfg = CloakCraftClient.config();
        CosmeticTextureManager manager = CloakCraftClient.textures();

        CosmeticAsset activeCape = cfg.enabled ? manager.activeCape() : null;
        CosmeticAsset activeElytra = cfg.enabled ? manager.activeElytra() : null;

        Identifier capeTex = activeCape != null ? manager.resolveThumbnailFrame(activeCape) : null;
        Identifier elytraTex = null;
        float elytraPreviewU = 36.0F;
        if (showElytra) {
            if (activeElytra != null) {
                elytraTex = manager.resolveThumbnailFrame(activeElytra);
                elytraPreviewU = activeElytra.elytraPreviewU();
            } else if (activeCape != null && cfg.mirrorCapeToElytra) {
                elytraTex = capeTex;
                elytraPreviewU = activeCape.elytraPreviewU();
            } else {
                elytraTex = VANILLA_ELYTRA_TEX;
                elytraPreviewU = 36.0F;
            }
        }

        boolean effectiveGliding = glidingPose && showElytra;
        boolean drawElytra = showElytra
            && !(cfg.enabled && cfg.wearMode == WearMode.HIDE_ELYTRA_ON_GROUND && !effectiveGliding);
        boolean drawCape = capeTex != null && (
            !showElytra
                || !cfg.enabled
                || cfg.wearMode == WearMode.TOGETHER
                || (cfg.wearMode == WearMode.HIDE_ELYTRA_ON_GROUND && !effectiveGliding)
        );

        int cx = (x0 + x1) / 2;
        int cy = (y0 + y1) / 2 - 8;

        // Normalize yaw to determine if we're viewing the cape's back or inner side
        float normYaw = ((yawDegrees % 360.0F) + 360.0F) % 360.0F;
        boolean viewingRear = normYaw >= 90.0F && normYaw <= 270.0F;
        float horizScale = Math.max(0.28F, Math.abs((float) Math.cos(Math.toRadians(yawDegrees))));

        int baseCapeH = Math.max(64, Math.min((y1 - y0) - 56, 128));
        int baseCapeW = Math.round(baseCapeH * (10.0F / 16.0F));
        int capeW = Math.max(18, Math.round(baseCapeW * horizScale));

        int wingH = Math.round(baseCapeH * 1.12F);
        int wingW = Math.max(16, Math.round(wingH * (10.0F / 20.0F) * horizScale));
        int wingSpread = effectiveGliding ? Math.round(wingW * 0.65F) : Math.round(wingW * 0.14F);

        // Draw flanking elytra wings using each sheet's populated wing face (36 for official Mojang sheets)
        if (drawElytra && elytraTex != null) {
            int wy = cy - wingH / 2 + 4;
            int leftX = cx - wingW - wingSpread;
            int rightX = cx + wingSpread;
            graphics.fill(leftX - 1, wy - 1, leftX + wingW + 1, wy + wingH + 1, 0x30000000);
            graphics.fill(rightX - 1, wy - 1, rightX + wingW + 1, wy + wingH + 1, 0x30000000);
            graphics.blit(RenderPipelines.GUI_TEXTURED, elytraTex, leftX, wy, elytraPreviewU, 2.0F, wingW, wingH, 10, 20, 64, 32);
            graphics.blit(RenderPipelines.GUI_TEXTURED, elytraTex, rightX, wy, elytraPreviewU, 2.0F, wingW, wingH, 10, 20, 64, 32);
        }

        // Draw centered cape layered with subtle drop shadow
        if (drawCape) {
            float capeU = viewingRear ? 1.0F : 12.0F;
            int lx = cx - capeW / 2;
            int ly = cy - baseCapeH / 2;
            graphics.fill(lx - 2, ly - 2, lx + capeW + 2, ly + baseCapeH + 2, 0x66000000);
            graphics.blit(RenderPipelines.GUI_TEXTURED, capeTex, lx, ly, capeU, 1.0F, capeW, baseCapeH, 10, 16, 64, 32);
            graphics.fill(lx - 1, ly - 1, lx + capeW + 1, ly, 0x6638BDF8);
            graphics.fill(lx - 1, ly + baseCapeH, lx + capeW + 1, ly + baseCapeH + 1, 0x6638BDF8);
        } else if (!drawElytra) {
            // Empty placeholder silhouette
            int lx = cx - baseCapeW / 2;
            int ly = cy - baseCapeH / 2;
            graphics.fill(lx, ly, lx + baseCapeW, ly + baseCapeH, 0xFF1A2233);
            drawOutline(graphics, lx, ly, baseCapeW, baseCapeH, 0xFF334155);
            graphics.drawCenteredString(
                font,
                Component.translatable("screen.cloakcraft.active.none"),
                cx,
                cy - 4,
                0xFF64748B
            );
        }

        // Subtle caption at bottom of stage
        Component note = Component.translatable("screen.cloakcraft.preview.title_screen_note");
        int maxTextW = (x1 - x0) - 12;
        String trimmed = font.plainSubstrByWidth(note.getString(), maxTextW);
        graphics.drawCenteredString(font, trimmed, cx, y1 - 14, 0xFF94A3B8);
    }

    private static void drawOutline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }
}
