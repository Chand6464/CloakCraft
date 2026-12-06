package com.cloakcraft.render;

import com.cloakcraft.CloakCraftClient;
import com.cloakcraft.config.CloakCraftConfig;
import com.cloakcraft.config.WearMode;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Tracks which {@link AvatarRenderState} instances belong to the local player or
 * CloakCraft's wardrobe 3D preview stage without leaking state onto other players
 * in multiplayer servers.
 */
public final class LocalRenderContext {
    private static final Map<AvatarRenderState, StateTag> TRACKED_STATES =
        Collections.synchronizedMap(new WeakHashMap<>());
    private static final ThreadLocal<Boolean> PREVIEW_EXTRACT =
        ThreadLocal.withInitial(() -> Boolean.FALSE);

    private LocalRenderContext() {
    }

    public record StateTag(boolean isPreview, boolean forceGliding) {
    }

    public static void setLocalPlayer(AvatarRenderState state, boolean isLocal) {
        if (state == null) {
            return;
        }
        if (isLocal) {
            TRACKED_STATES.put(state, new StateTag(false, false));
        } else {
            TRACKED_STATES.remove(state);
        }
    }

    public static void markPreviewState(AvatarRenderState state, boolean gliding) {
        if (state != null) {
            TRACKED_STATES.put(state, new StateTag(true, gliding));
        }
    }

    @Nullable
    public static StateTag getTag(@Nullable AvatarRenderState state) {
        return state == null ? null : TRACKED_STATES.get(state);
    }

    public static boolean isLocalOrPreview(@Nullable AvatarRenderState state) {
        return getTag(state) != null;
    }

    public static void beginPreviewExtract() {
        PREVIEW_EXTRACT.set(Boolean.TRUE);
    }

    public static void endPreviewExtract() {
        PREVIEW_EXTRACT.set(Boolean.FALSE);
    }

    public static boolean isPreviewExtract() {
        return Boolean.TRUE.equals(PREVIEW_EXTRACT.get());
    }

    /**
     * Returns {@code true} when CloakCraft should allow the cape to render even while
     * an elytra is equipped on this avatar.
     */
    public static boolean shouldAllowCapeWithElytra(@Nullable AvatarRenderState state) {
        StateTag tag = getTag(state);
        if (tag == null) {
            return false;
        }
        CloakCraftConfig cfg = CloakCraftClient.config();
        if (!cfg.enabled) {
            return false;
        }
        WearMode mode = cfg.wearMode;
        if (mode == WearMode.TOGETHER) {
            return true;
        }
        if (mode == WearMode.HIDE_ELYTRA_ON_GROUND) {
            boolean gliding = tag.forceGliding() || (state != null && state.isFallFlying);
            return !gliding;
        }
        return false;
    }

    /**
     * Returns {@code true} when CloakCraft should suppress the elytra wing layer
     * (used in {@link WearMode#HIDE_ELYTRA_ON_GROUND} while the player is walking/standing).
     */
    public static boolean shouldHideElytra(@Nullable AvatarRenderState state) {
        StateTag tag = getTag(state);
        if (tag == null) {
            return false;
        }
        CloakCraftConfig cfg = CloakCraftClient.config();
        if (!cfg.enabled) {
            return false;
        }
        if (cfg.wearMode != WearMode.HIDE_ELYTRA_ON_GROUND) {
            return false;
        }
        boolean gliding = tag.forceGliding() || (state != null && state.isFallFlying);
        return !gliding;
    }
}
