package com.cloakcraft.compat;

import com.cloakcraft.gui.CloakCraftScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.minecraft.client.gui.screen.Screen;

/**
 * Optional Mod Menu Ornithe integration for 1.8.9.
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
