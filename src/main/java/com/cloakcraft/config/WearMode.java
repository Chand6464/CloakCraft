package com.cloakcraft.config;

import net.minecraft.network.chat.Component;

/**
 * Controls how the local player's custom cape and elytra interact visually
 * when an elytra is equipped in the chest slot.
 */
public enum WearMode {
    /** Renders both the custom cape and the elytra at the same time with a subtle depth offset. */
    TOGETHER("together"),
    /** Displays the custom cape while on the ground and swaps to elytra wings while fall-flying. */
    HIDE_ELYTRA_ON_GROUND("hide_elytra_on_ground"),
    /** Vanilla behavior: hides the cape whenever an elytra is equipped (custom elytra still applies). */
    VANILLA_REPLACE("vanilla_replace");

    private final String key;

    WearMode(String key) {
        this.key = key;
    }

    public Component displayName() {
        return Component.translatable("cloakcraft.wear_mode." + this.key);
    }

    public Component description() {
        return Component.translatable("cloakcraft.wear_mode." + this.key + ".desc");
    }

    public WearMode next() {
        WearMode[] values = values();
        return values[(this.ordinal() + 1) % values.length];
    }
}
