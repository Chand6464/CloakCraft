package com.cloakcraft.texture;

import java.nio.file.Path;

public enum CosmeticCategory {
    CAPE("capes", "My Capes"),
    LIBRARY_CAPE("library", "Animated Library");

    private final String folderName;
    private final String label;

    CosmeticCategory(String folderName, String label) {
        this.folderName = folderName;
        this.label = label;
    }

    public String folderName() {
        return this.folderName;
    }

    public String label() {
        return this.label;
    }

    public Path directory() {
        return com.cloakcraft.config.CloakCraftConfig.rootDir().resolve(this.folderName);
    }
}
