package com.cloakcraft.compat;

import com.cloakcraft.gui.CloakCraftScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Optional Mod Menu (17.0.0+) integration providing direct access to {@link CloakCraftScreen}.
 */
public final class CloakCraftModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return CloakCraftScreen::new;
    }
}
