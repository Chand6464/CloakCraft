package com.cloakcraft.compat;

import com.cloakcraft.gui.CloakCraftScreen;
import io.github.prospector.modmenu.api.ConfigScreenFactory;
import io.github.prospector.modmenu.api.ModMenuApi;
import net.minecraft.client.gui.screen.Screen;

/**
 * Optional Legacy Mod Menu integration for 1.8.9.
 */
public final class CloakCraftModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return new ConfigScreenFactory<Screen>() {
            @Override
            public Screen create(Screen parent) {
                return new CloakCraftScreen(parent);
            }
        };
    }
}
