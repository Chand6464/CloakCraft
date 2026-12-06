package com.cloakcraft.gui;

import com.cloakcraft.CloakCraftClient;
import com.cloakcraft.config.CloakCraftConfig;
import com.cloakcraft.render.PlayerPreviewRenderer;
import com.cloakcraft.texture.CosmeticAsset;
import com.cloakcraft.texture.CosmeticCategory;
import com.cloakcraft.texture.CosmeticTextureManager;
import com.cloakcraft.texture.NativeFileImporter;
import com.cloakcraft.texture.TextureNormalizer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Native in-game CloakCraft cosmetic wardrobe screen inspired by MoreCosmetics and Better Capes.
 * Supports static/HD PNG & animated GIF/strip uploads (native dialog + drag-and-drop),
 * an offline animated cape library, live rotatable 3D player preview, cape-to-elytra mirroring,
 * and simultaneous cape + elytra wear configuration.
 */
public final class CloakCraftScreen extends Screen {
    // Palette tokens (dark obsidian cosmetic studio, full ARGB alpha required in 1.21.11)
    private static final int COL_SCRIM = 0xC80D1017;
    private static final int COL_PANEL = 0xEE161B26;
    private static final int COL_PANEL_DEEP = 0xF211151E;
    private static final int COL_HEADER = 0xF5131824;
    private static final int COL_CARD = 0xFF1A2130;
    private static final int COL_CARD_HOVER = 0xFF212B3E;
    private static final int COL_CARD_ERR = 0xFF2B1B22;
    private static final int COL_BORDER = 0xFF2A3346;
    private static final int COL_BORDER_BRIGHT = 0xFF3B4861;
    private static final int COL_ACCENT = 0xFF38BDF8;
    private static final int COL_CAPE_BADGE = 0xFF34D399;
    private static final int COL_ELYTRA_BADGE = 0xFFFBBF24;
    private static final int COL_DANGER = 0xFFF87171;
    private static final int COL_TEXT_PRIMARY = 0xFFF8FAFC;
    private static final int COL_TEXT_MUTED = 0xFF94A3B8;
    private static final int COL_TEXT_DIM = 0xFF64748B;

    private static final Identifier ICON_TEX =
        Identifier.fromNamespaceAndPath(CloakCraftClient.MOD_ID, "icon.png");

    private enum Tab {
        CAPES("screen.cloakcraft.tab.capes", CosmeticCategory.CAPE),
        ELYTRAS("screen.cloakcraft.tab.elytras", CosmeticCategory.ELYTRA),
        LIBRARY("screen.cloakcraft.tab.library", CosmeticCategory.LIBRARY_CAPE),
        SETTINGS("screen.cloakcraft.tab.settings", null);

        final String translationKey;
        @Nullable
        final CosmeticCategory category;

        Tab(String translationKey, @Nullable CosmeticCategory category) {
            this.translationKey = translationKey;
            this.category = category;
        }
    }

    @Nullable
    private final Screen parent;

    private Tab activeTab = Tab.CAPES;
    private String searchQuery = "";
    private boolean favoritesOnly = false;
    private double scrollOffset = 0.0;
    private int maxScroll = 0;

    // 3D preview orbit & toggles (starts at rear 3/4 view so cape & elytra shine immediately)
    private float previewYaw = 205.0F;
    private float previewPitch = 6.0F;
    private boolean draggingPreview = false;
    private boolean previewShowElytra = true;
    private boolean previewGliding = false;

    // Two-click non-destructive delete confirmation
    @Nullable
    private String pendingDeleteId = null;
    private long pendingDeleteExpiresMs = 0L;

    // Corner notification toast
    @Nullable
    private String toastMessage = null;
    private int toastAccent = COL_ACCENT;
    private long toastExpiresMs = 0L;

    // Computed layout rectangles
    private int shellX, shellY, shellW, shellH;
    private int headerH = 34;
    private int leftX, leftY, leftW, leftH;
    private int gridX, gridY, gridW, gridH;
    private int rightX, rightY, rightW, rightH;
    private int stageX, stageY, stageW, stageH;

    @Nullable
    private EditBox searchBox;

    public CloakCraftScreen(@Nullable Screen parent) {
        super(Component.translatable("screen.cloakcraft.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        CloakCraftClient.textures().ensureInitialized();
        computeLayout();
        rebuildWidgetsForTab();
    }

    private void computeLayout() {
        int marginX = Math.max(8, Math.min(28, this.width / 22));
        int marginY = Math.max(8, Math.min(22, this.height / 20));
        this.shellX = marginX;
        this.shellY = marginY;
        this.shellW = Math.max(320, this.width - marginX * 2);
        this.shellH = Math.max(220, this.height - marginY * 2);

        int gap = 8;
        int contentY = this.shellY + this.headerH + gap;
        int contentH = this.shellH - this.headerH - gap * 2;

        this.rightW = Math.max(150, Math.min(248, (int) (this.shellW * 0.34F)));
        this.leftX = this.shellX + gap;
        this.leftY = contentY;
        this.leftW = this.shellW - this.rightW - gap * 3;
        this.leftH = contentH;

        this.rightX = this.leftX + this.leftW + gap;
        this.rightY = contentY;
        this.rightW = this.shellW - (this.rightX - this.shellX) - gap;
        this.rightH = contentH;

        int toolbarH = this.activeTab == Tab.SETTINGS ? 8 : 30;
        this.gridX = this.leftX + 8;
        this.gridY = this.leftY + toolbarH;
        this.gridW = this.leftW - 16;
        this.gridH = this.leftH - toolbarH - 8;

        this.stageX = this.rightX + 8;
        this.stageY = this.rightY + 22;
        this.stageW = this.rightW - 16;
        this.stageH = Math.max(76, this.rightH - 146);
    }

    private void rebuildWidgetsForTab() {
        clearWidgets();
        computeLayout();

        CloakCraftConfig cfg = CloakCraftClient.config();
        CosmeticTextureManager manager = CloakCraftClient.textures();

        // Top header: right-side actions (Upload, Folder, Reload)
        int btnY = this.shellY + 7;
        int btnH = 20;
        int reloadW = 46;
        int folderW = 44;
        int uploadW = this.shellW >= 540 ? 104 : 62;
        int rightEdge = this.shellX + this.shellW - 8;

        addRenderableWidget(Button.builder(
            Component.translatable("screen.cloakcraft.action.reload"),
            b -> {
                int count = manager.reloadAll();
                showToast(Component.translatable("screen.cloakcraft.toast.reloaded", count).getString(), COL_ACCENT);
                rebuildWidgetsForTab();
            }
        ).bounds(rightEdge - reloadW, btnY, reloadW, btnH).build());

        addRenderableWidget(Button.builder(
            Component.translatable("screen.cloakcraft.action.open_folder"),
            b -> {
                CosmeticCategory target = currentImportCategory();
                Path dir = CosmeticTextureManager.directoryForCategory(target);
                CloakCraftConfig.ensureDirectories();
                Util.getPlatform().openPath(dir);
            }
        ).bounds(rightEdge - reloadW - folderW - 4, btnY, folderW, btnH).build());

        addRenderableWidget(Button.builder(
            Component.literal(this.shellW >= 540 ? "+ Upload PNG/GIF" : "+ Upload"),
            b -> triggerNativeUpload()
        ).bounds(rightEdge - reloadW - folderW - uploadW - 8, btnY, uploadW, btnH).build());

        // Top header: 4 navigation tabs
        int tabStartX = this.shellX + (this.shellW >= 580 ? 108 : 28);
        int tabMaxRight = rightEdge - reloadW - folderW - uploadW - 16;
        int availTabW = Math.max(120, tabMaxRight - tabStartX);
        int tabGap = 3;
        int singleTabW = Math.min(92, (availTabW - tabGap * 3) / 4);
        int tx = tabStartX;
        for (Tab tab : Tab.values()) {
            String label = tabLabel(tab, singleTabW);
            Tab captured = tab;
            Button tabBtn = Button.builder(Component.literal(label), b -> {
                if (this.activeTab != captured) {
                    this.activeTab = captured;
                    this.scrollOffset = 0.0;
                    this.pendingDeleteId = null;
                    rebuildWidgetsForTab();
                }
            }).bounds(tx, btnY, singleTabW, btnH).build();
            tabBtn.active = (this.activeTab != tab);
            addRenderableWidget(tabBtn);
            tx += singleTabW + tabGap;
        }

        // Left pane controls
        if (this.activeTab != Tab.SETTINGS) {
            int barY = this.leftY + 6;
            int clearW = this.leftW >= 320 ? 64 : 46;
            int favW = this.leftW >= 320 ? 58 : 24;
            int searchW = Math.max(60, this.leftW - 16 - clearW - favW - 8);

            this.searchBox = new EditBox(
                this.font,
                this.leftX + 8,
                barY + 1,
                searchW,
                18,
                Component.translatable("screen.cloakcraft.search.placeholder")
            );
            this.searchBox.setHint(Component.translatable("screen.cloakcraft.search.placeholder"));
            this.searchBox.setValue(this.searchQuery);
            this.searchBox.setResponder(val -> {
                this.searchQuery = val;
                this.scrollOffset = 0.0;
            });
            addRenderableWidget(this.searchBox);

            String favText = this.leftW >= 320
                ? (this.favoritesOnly ? "★ Saved" : "☆ Saved")
                : (this.favoritesOnly ? "★" : "☆");
            addRenderableWidget(Button.builder(Component.literal(favText), b -> {
                this.favoritesOnly = !this.favoritesOnly;
                this.scrollOffset = 0.0;
                rebuildWidgetsForTab();
            }).bounds(this.leftX + 8 + searchW + 4, barY, favW, 20).build());

            boolean isElytraTab = this.activeTab == Tab.ELYTRAS;
            Component clearLabel = isElytraTab
                ? Component.literal(this.leftW >= 320 ? "Clear Wing" : "Clear")
                : Component.literal(this.leftW >= 320 ? "Clear Cape" : "Clear");
            Button clearBtn = Button.builder(clearLabel, b -> {
                if (isElytraTab) {
                    cfg.activeElytraId = null;
                } else {
                    cfg.activeCapeId = null;
                }
                cfg.save();
                rebuildWidgetsForTab();
            }).bounds(this.leftX + this.leftW - 8 - clearW, barY, clearW, 20).build();
            clearBtn.active = isElytraTab ? cfg.activeElytraId != null : cfg.activeCapeId != null;
            addRenderableWidget(clearBtn);
        } else {
            this.searchBox = null;
            buildSettingsWidgets(cfg, manager);
        }

        // Right 3D Preview Dock controls
        int ctrlY = this.stageY + this.stageH + 5;
        int halfW = (this.stageW - 4) / 2;

        // Row 1: Flip Front/Back | Elytra ON/OFF
        addRenderableWidget(Button.builder(
            Component.translatable("screen.cloakcraft.preview.flip"),
            b -> this.previewYaw = (this.previewYaw + 180.0F) % 360.0F
        ).bounds(this.stageX, ctrlY, halfW, 18).build());

        addRenderableWidget(Button.builder(
            Component.translatable(this.previewShowElytra
                ? "screen.cloakcraft.preview.elytra_on"
                : "screen.cloakcraft.preview.elytra_off"),
            b -> {
                this.previewShowElytra = !this.previewShowElytra;
                if (!this.previewShowElytra) {
                    this.previewGliding = false;
                }
                rebuildWidgetsForTab();
            }
        ).bounds(this.stageX + halfW + 4, ctrlY, this.stageW - halfW - 4, 18).build());

        // Row 2: Pose Idle/Glide | Anim Play/Pause
        int ctrlY2 = ctrlY + 21;
        Button glideBtn = Button.builder(
            Component.literal("Pose: " + Component.translatable(this.previewGliding
                ? "screen.cloakcraft.preview.pose_glide"
                : "screen.cloakcraft.preview.pose_idle").getString()),
            b -> {
                this.previewGliding = !this.previewGliding;
                if (this.previewGliding) {
                    this.previewShowElytra = true;
                }
                rebuildWidgetsForTab();
            }
        ).bounds(this.stageX, ctrlY2, halfW, 18).build();
        addRenderableWidget(glideBtn);

        boolean paused = manager.isPreviewAnimationPaused();
        addRenderableWidget(Button.builder(
            Component.translatable(paused
                ? "screen.cloakcraft.preview.anim_pause"
                : "screen.cloakcraft.preview.anim_play"),
            b -> {
                manager.togglePreviewAnimationPaused();
                rebuildWidgetsForTab();
            }
        ).bounds(this.stageX + halfW + 4, ctrlY2, this.stageW - halfW - 4, 18).build());

        // Quick inline Mirror & Wear Mode buttons under loadout readout
        int quickY = this.rightY + this.rightH - 52;
        addRenderableWidget(Button.builder(
            Component.literal("Mirror: " + (cfg.mirrorCapeToElytra ? "ON" : "OFF")),
            b -> {
                cfg.mirrorCapeToElytra = !cfg.mirrorCapeToElytra;
                cfg.save();
                rebuildWidgetsForTab();
            }
        ).bounds(this.stageX, quickY, halfW, 18).build());

        addRenderableWidget(Button.builder(
            Component.literal(compactWearLabel(cfg)),
            b -> {
                cfg.wearMode = cfg.wearMode.next();
                cfg.save();
                rebuildWidgetsForTab();
            }
        ).bounds(this.stageX + halfW + 4, quickY, this.stageW - halfW - 4, 18).build());

        // Done button at dock footer
        int doneY = this.rightY + this.rightH - 28;
        addRenderableWidget(Button.builder(
            Component.translatable("screen.cloakcraft.action.done"),
            b -> onClose()
        ).bounds(this.stageX, doneY, this.stageW, 20).build());
    }

    private void buildSettingsWidgets(CloakCraftConfig cfg, CosmeticTextureManager manager) {
        int sx = this.leftX + 12;
        int sy = this.leftY + 26;
        int fullW = this.leftW - 24;
        boolean twoCol = fullW >= 290;
        int colW = twoCol ? (fullW - 8) / 2 : fullW;
        int rowH = 24;
        int y = sy;

        // Row 1: Mod Enabled | Mirror Cape -> Elytra
        addRenderableWidget(Button.builder(
            Component.literal("Mod Enabled: " + (cfg.enabled ? "ON" : "OFF")),
            b -> {
                cfg.enabled = !cfg.enabled;
                cfg.save();
                showToast(Component.translatable(cfg.enabled
                    ? "screen.cloakcraft.toast.toggled_on"
                    : "screen.cloakcraft.toast.toggled_off").getString(), COL_ACCENT);
                rebuildWidgetsForTab();
            }
        ).bounds(sx, y, colW, 20).build());

        int mirrorX = twoCol ? sx + colW + 8 : sx;
        int mirrorY = twoCol ? y : y + rowH;
        addRenderableWidget(Button.builder(
            Component.literal("Mirror Cape → Elytra: " + (cfg.mirrorCapeToElytra ? "ON" : "OFF")),
            b -> {
                cfg.mirrorCapeToElytra = !cfg.mirrorCapeToElytra;
                cfg.save();
                rebuildWidgetsForTab();
            }
        ).bounds(mirrorX, mirrorY, colW, 20).build());
        y = mirrorY + rowH + 2;

        // Row 2: Full-width Wear Mode cycler
        addRenderableWidget(Button.builder(
            Component.literal("Wear Mode: " + cfg.wearMode.displayName().getString()),
            b -> {
                cfg.wearMode = cfg.wearMode.next();
                cfg.save();
                rebuildWidgetsForTab();
            }
        ).bounds(sx, y, fullW, 20).build());
        y += rowH + 14; // Leaves room for description text drawn in render()

        // Row 3: Cape Z-Offset slider | Animation FPS slider
        addRenderableWidget(new CapeOffsetSlider(sx, y, colW, 20, cfg));
        int fpsX = twoCol ? sx + colW + 8 : sx;
        int fpsY = twoCol ? y : y + rowH;
        addRenderableWidget(new AnimationFpsSlider(fpsX, fpsY, colW, 20, cfg));
        y = fpsY + rowH + 2;

        // Row 4: Respect GIF / .mcmeta timings | Sync Mirrored Elytra Animation
        addRenderableWidget(Button.builder(
            Component.literal("File Frame Delays: " + (cfg.useFileFrameTimings ? "ON" : "OFF")),
            b -> {
                cfg.useFileFrameTimings = !cfg.useFileFrameTimings;
                cfg.save();
                rebuildWidgetsForTab();
            }
        ).bounds(sx, y, colW, 20).build());

        int syncX = twoCol ? sx + colW + 8 : sx;
        int syncY = twoCol ? y : y + rowH;
        addRenderableWidget(Button.builder(
            Component.literal("Sync Wing Anim: " + (cfg.syncElytraAnimationWithCape ? "ON" : "OFF")),
            b -> {
                cfg.syncElytraAnimationWithCape = !cfg.syncElytraAnimationWithCape;
                cfg.save();
                rebuildWidgetsForTab();
            }
        ).bounds(syncX, syncY, colW, 20).build());
        y = syncY + rowH + 2;

        // Row 5: Texture Filtering | Auto-Pad Non-2:1 Capes
        String filterText = cfg.smoothTextureFiltering ? "Smooth (Linear)" : "Crisp (Pixel)";
        addRenderableWidget(Button.builder(
            Component.literal("Filter: " + filterText),
            b -> {
                cfg.smoothTextureFiltering = !cfg.smoothTextureFiltering;
                cfg.save();
                manager.applyFilteringToAll(cfg.smoothTextureFiltering);
                rebuildWidgetsForTab();
            }
        ).bounds(sx, y, colW, 20).build());

        int padX = twoCol ? sx + colW + 8 : sx;
        int padY = twoCol ? y : y + rowH;
        addRenderableWidget(Button.builder(
            Component.literal("Auto-Pad Legacy PNG: " + (cfg.autoPadNonStandardCapes ? "ON" : "OFF")),
            b -> {
                cfg.autoPadNonStandardCapes = !cfg.autoPadNonStandardCapes;
                cfg.save();
                rebuildWidgetsForTab();
            }
        ).bounds(padX, padY, colW, 20).build());
        y = padY + rowH + 2;

        // Row 6: Skin Customization Menu Shortcut | Reset All to Vanilla
        addRenderableWidget(Button.builder(
            Component.literal("Skin Menu Button: " + (cfg.showSkinMenuButton ? "ON" : "OFF")),
            b -> {
                cfg.showSkinMenuButton = !cfg.showSkinMenuButton;
                cfg.save();
                rebuildWidgetsForTab();
            }
        ).bounds(sx, y, colW, 20).build());

        int resetX = twoCol ? sx + colW + 8 : sx;
        int resetY = twoCol ? y : y + rowH;
        addRenderableWidget(Button.builder(
            Component.translatable("screen.cloakcraft.action.reset_all"),
            b -> {
                cfg.resetSelections();
                showToast(Component.translatable("screen.cloakcraft.toast.reset").getString(), COL_ELYTRA_BADGE);
                rebuildWidgetsForTab();
            }
        ).bounds(resetX, resetY, colW, 20).build());
    }

    private String tabLabel(Tab tab, int maxW) {
        CosmeticTextureManager manager = CloakCraftClient.textures();
        if (tab == Tab.SETTINGS) {
            return maxW >= 62 ? "Settings" : "Opts";
        }
        int count = manager.listByCategory(tab.category, "", false).size();
        String shortName = switch (tab) {
            case CAPES -> maxW >= 70 ? "Capes" : "Cape";
            case ELYTRAS -> maxW >= 72 ? "Elytras" : "Wing";
            case LIBRARY -> maxW >= 78 ? "Library" : "Lib";
            default -> "Opts";
        };
        return maxW >= 66 ? shortName + " (" + count + ")" : shortName;
    }

    private static String compactWearLabel(CloakCraftConfig cfg) {
        return switch (cfg.wearMode) {
            case TOGETHER -> "Mode: Both";
            case HIDE_ELYTRA_ON_GROUND -> "Mode: Glide";
            case VANILLA_REPLACE -> "Mode: Vanilla";
        };
    }

    private CosmeticCategory currentImportCategory() {
        if (this.activeTab == Tab.ELYTRAS) {
            return CosmeticCategory.ELYTRA;
        }
        if (this.activeTab == Tab.LIBRARY) {
            return CosmeticCategory.LIBRARY_CAPE;
        }
        return CosmeticCategory.CAPE;
    }

    private void triggerNativeUpload() {
        CosmeticCategory target = currentImportCategory();
        String title = target == CosmeticCategory.ELYTRA
            ? "Select Custom Elytra PNG or GIF"
            : "Select Custom Cape PNG or GIF";
        Path defaultDir = CosmeticTextureManager.directoryForCategory(target);
        CloakCraftConfig.ensureDirectories();

        NativeFileImporter.openImagePickerAsync(
            title,
            defaultDir,
            files -> {
                if (!files.isEmpty()) {
                    importFilesBatch(files, target);
                }
            },
            err -> showToast(err, COL_DANGER)
        );
    }

    private void importFilesBatch(List<Path> files, CosmeticCategory target) {
        CosmeticTextureManager manager = CloakCraftClient.textures();
        CloakCraftConfig cfg = CloakCraftClient.config();

        int importedCount = 0;
        CosmeticAsset firstImported = null;
        String lastError = null;

        for (Path path : files) {
            if (!TextureNormalizer.isSupportedExtension(path)) {
                lastError = Component.translatable(
                    "screen.cloakcraft.toast.error_format",
                    path.getFileName().toString()
                ).getString();
                continue;
            }
            try {
                CosmeticAsset asset = manager.importUserFile(path, target);
                importedCount++;
                if (firstImported == null) {
                    firstImported = asset;
                }
            } catch (Exception e) {
                lastError = Component.translatable(
                    "screen.cloakcraft.toast.error_import",
                    e.getMessage() == null ? path.getFileName().toString() : e.getMessage()
                ).getString();
            }
        }

        if (firstImported != null) {
            boolean equippedBoth = false;
            if (firstImported.isCombinedSheet()) {
                // Official combined Minecraft cape + elytra sheet: extract & equip BOTH automatically!
                cfg.activeCapeId = firstImported.id();
                cfg.activeElytraId = firstImported.id();
                this.previewShowElytra = true;
                equippedBoth = true;
                if (this.activeTab == Tab.SETTINGS) {
                    this.activeTab = Tab.CAPES;
                }
            } else if (!firstImported.hasNativeCape() && firstImported.hasNativeElytra()) {
                // Elytra-only sheet
                cfg.activeElytraId = firstImported.id();
                this.activeTab = Tab.ELYTRAS;
                this.previewShowElytra = true;
            } else if (target == CosmeticCategory.ELYTRA) {
                cfg.activeElytraId = firstImported.id();
                this.activeTab = Tab.ELYTRAS;
                this.previewShowElytra = true;
            } else {
                cfg.activeCapeId = firstImported.id();
                if (this.activeTab == Tab.SETTINGS) {
                    this.activeTab = Tab.CAPES;
                }
            }
            cfg.save();

            if (importedCount == 1) {
                String tag = firstImported.isAnimated()
                    ? " " + firstImported.sourceFormat() + " " + firstImported.frameCount() + "f"
                    : (firstImported.isHd() ? " HD" : "");
                String toastKey = equippedBoth
                    ? "screen.cloakcraft.toast.imported_both"
                    : "screen.cloakcraft.toast.imported";
                showToast(Component.translatable(
                    toastKey,
                    firstImported.displayName(),
                    firstImported.frameWidth(),
                    firstImported.frameHeight(),
                    tag
                ).getString(), equippedBoth ? COL_ACCENT : COL_CAPE_BADGE);
            } else {
                String bucket = target == CosmeticCategory.ELYTRA ? "My Elytras" : "My Capes";
                showToast(Component.translatable(
                    "screen.cloakcraft.toast.imported_batch",
                    importedCount,
                    bucket
                ).getString(), COL_CAPE_BADGE);
            }
            rebuildWidgetsForTab();
        } else if (lastError != null) {
            showToast(lastError, COL_DANGER);
        }
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (files == null || files.isEmpty()) {
            return;
        }
        importFilesBatch(files, currentImportCategory());
    }

    private void showToast(String message, int accentColor) {
        this.toastMessage = message;
        this.toastAccent = accentColor;
        this.toastExpiresMs = System.currentTimeMillis() + 3800L;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Dark obsidian backdrop scrim
        graphics.fill(0, 0, this.width, this.height, COL_SCRIM);

        // Outer window shell
        graphics.fill(this.shellX, this.shellY, this.shellX + this.shellW, this.shellY + this.shellH, COL_PANEL_DEEP);
        drawBorder(graphics, this.shellX, this.shellY, this.shellW, this.shellH, COL_BORDER_BRIGHT);

        // Header bar
        graphics.fill(this.shellX + 1, this.shellY + 1, this.shellX + this.shellW - 1, this.shellY + this.headerH, COL_HEADER);
        graphics.fill(this.shellX + 1, this.shellY + this.headerH, this.shellX + this.shellW - 1, this.shellY + this.headerH + 1, COL_BORDER);
        graphics.fill(this.shellX + 1, this.shellY + 1, this.shellX + this.shellW - 1, this.shellY + 2, COL_ACCENT);

        // Mod icon + brand title
        graphics.blit(RenderPipelines.GUI_TEXTURED, ICON_TEX, this.shellX + 8, this.shellY + 9, 0.0F, 0.0F, 16, 16, 16, 16);
        if (this.shellW >= 580) {
            graphics.drawString(this.font, "CloakCraft", this.shellX + 29, this.shellY + 9, COL_TEXT_PRIMARY);
            boolean enabled = CloakCraftClient.config().enabled;
            graphics.drawString(
                this.font,
                enabled ? "1.21.11 • Active" : "1.21.11 • Paused",
                this.shellX + 29,
                this.shellY + 19,
                enabled ? COL_CAPE_BADGE : COL_ELYTRA_BADGE
            );
        }

        // Left browser panel
        graphics.fill(this.leftX, this.leftY, this.leftX + this.leftW, this.leftY + this.leftH, COL_PANEL);
        drawBorder(graphics, this.leftX, this.leftY, this.leftW, this.leftH, COL_BORDER);

        if (this.activeTab == Tab.SETTINGS) {
            renderSettingsChrome(graphics);
        } else {
            renderAssetGrid(graphics, mouseX, mouseY);
        }

        // Right 3D preview dock
        renderPreviewDock(graphics, mouseX, mouseY);

        // Native interactive widgets (buttons, search box, sliders)
        super.render(graphics, mouseX, mouseY, partialTick);

        // Auto-fading notification toast
        renderToast(graphics);
    }

    private void renderSettingsChrome(GuiGraphics graphics) {
        CloakCraftConfig cfg = CloakCraftClient.config();
        graphics.drawString(this.font, "Wardrobe & Render Settings", this.leftX + 12, this.leftY + 10, COL_TEXT_PRIMARY);

        // Explain active Wear Mode cleanly beneath the Wear Mode button
        int fullW = this.leftW - 24;
        boolean twoCol = fullW >= 290;
        int descY = this.leftY + 26 + (twoCol ? 26 : 50) + 23;
        String desc = cfg.wearMode.description().getString();
        String trimmed = this.font.plainSubstrByWidth(desc, fullW);
        graphics.drawString(this.font, trimmed, this.leftX + 12, descY, COL_ACCENT);

        // Helpful local storage path footer
        int footY = this.leftY + this.leftH - 22;
        graphics.fill(this.leftX + 10, footY - 5, this.leftX + this.leftW - 10, footY - 4, COL_BORDER);
        String folderNote = "Storage: config/cloakcraft/{capes, elytras, library}  •  Drag & drop .png / .gif anytime";
        graphics.drawString(
            this.font,
            this.font.plainSubstrByWidth(folderNote, fullW),
            this.leftX + 12,
            footY,
            COL_TEXT_DIM
        );
    }

    private void renderAssetGrid(GuiGraphics graphics, int mouseX, int mouseY) {
        CosmeticCategory category = this.activeTab.category;
        if (category == null) {
            return;
        }
        CosmeticTextureManager manager = CloakCraftClient.textures();
        CloakCraftConfig cfg = CloakCraftClient.config();
        List<CosmeticAsset> items = manager.listByCategory(category, this.searchQuery, this.favoritesOnly);

        // Clear expired delete confirmation
        if (this.pendingDeleteId != null && System.currentTimeMillis() > this.pendingDeleteExpiresMs) {
            this.pendingDeleteId = null;
        }

        if (items.isEmpty()) {
            renderEmptyState(graphics, category);
            this.maxScroll = 0;
            this.scrollOffset = 0.0;
            return;
        }

        GridMetrics m = computeGridMetrics(items.size());
        this.maxScroll = Math.max(0, m.totalContentH - this.gridH);
        this.scrollOffset = Math.max(0.0, Math.min(this.maxScroll, this.scrollOffset));

        graphics.enableScissor(this.gridX, this.gridY, this.gridX + this.gridW, this.gridY + this.gridH);

        for (int i = 0; i < items.size(); i++) {
            CosmeticAsset asset = items.get(i);
            int col = i % m.cols;
            int row = i / m.cols;
            int cx = this.gridX + col * (m.cardW + m.gap);
            int cy = this.gridY + row * (m.cardH + m.gap) - (int) Math.round(this.scrollOffset);

            if (cy + m.cardH < this.gridY || cy > this.gridY + this.gridH) {
                continue;
            }

            boolean isHovered = isInside(mouseX, mouseY, this.gridX, this.gridY, this.gridW, this.gridH)
                && isInside(mouseX, mouseY, cx, cy, m.cardW, m.cardH);
            boolean isActiveCape = asset.id().equals(cfg.activeCapeId);
            boolean isActiveElytra = asset.id().equals(cfg.activeElytraId);
            boolean isFav = cfg.isFavorite(asset.id());

            int bg = !asset.isValid() ? COL_CARD_ERR : (isHovered ? COL_CARD_HOVER : COL_CARD);
            int border = COL_BORDER;
            if (!asset.isValid()) {
                border = COL_DANGER;
            } else if (isActiveCape && isActiveElytra) {
                border = COL_ACCENT;
            } else if (isActiveCape) {
                border = COL_CAPE_BADGE;
            } else if (isActiveElytra) {
                border = COL_ELYTRA_BADGE;
            } else if (isHovered) {
                border = COL_ACCENT;
            }

            graphics.fill(cx, cy, cx + m.cardW, cy + m.cardH, bg);
            drawBorder(graphics, cx, cy, m.cardW, m.cardH, border);

            // Live animated thumbnail viewport inside card
            int thumbPad = 6;
            int thumbTop = cy + 16;
            int thumbAreaH = m.cardH - 44;
            int thumbAreaW = m.cardW - thumbPad * 2;

            if (asset.isValid()) {
                Identifier texId = manager.resolveThumbnailFrame(asset);
                if (texId != null) {
                    float wingU = asset.elytraPreviewU();
                    if (category == CosmeticCategory.ELYTRA) {
                        int wingH = Math.max(24, thumbAreaH - 4);
                        int wingW = Math.max(12, Math.round(wingH * (10.0F / 20.0F)));
                        if (wingW * 2 + 4 > thumbAreaW) {
                            wingW = Math.max(10, (thumbAreaW - 4) / 2);
                            wingH = Math.round(wingW * 2.0F);
                        }
                        int startX = cx + (m.cardW - (wingW * 2 + 3)) / 2;
                        int startY = thumbTop + (thumbAreaH - wingH) / 2;
                        graphics.blit(RenderPipelines.GUI_TEXTURED, texId, startX, startY, wingU, 2.0F, wingW, wingH, 10, 20, 64, 32);
                        graphics.blit(RenderPipelines.GUI_TEXTURED, texId, startX + wingW + 3, startY, wingU, 2.0F, wingW, wingH, 10, 20, 64, 32);
                    } else if (asset.isCombinedSheet() && thumbAreaW >= 62) {
                        // Combined official cape+elytra PNG: show Cape + extracted Elytra wing side-by-side!
                        int capeH = Math.max(26, thumbAreaH - 4);
                        int capeW = Math.max(16, Math.round(capeH * (10.0F / 16.0F)));
                        int miniWingH = Math.max(22, Math.round(capeH * 0.92F));
                        int miniWingW = Math.max(11, Math.round(miniWingH * (10.0F / 20.0F)));
                        int pairGap = 4;
                        if (capeW + pairGap + miniWingW > thumbAreaW) {
                            float fit = (float) (thumbAreaW - pairGap) / (float) (capeW + miniWingW);
                            capeW = Math.max(14, Math.round(capeW * fit));
                            capeH = Math.round(capeW * 1.6F);
                            miniWingW = Math.max(10, Math.round(miniWingW * fit));
                            miniWingH = Math.round(miniWingW * 2.0F);
                        }
                        int pairX = cx + (m.cardW - (capeW + pairGap + miniWingW)) / 2;
                        int capeY = thumbTop + (thumbAreaH - capeH) / 2;
                        int wingY = thumbTop + (thumbAreaH - miniWingH) / 2;
                        graphics.fill(pairX - 1, capeY - 1, pairX + capeW + 1, capeY + capeH + 1, 0x55000000);
                        graphics.blit(RenderPipelines.GUI_TEXTURED, texId, pairX, capeY, 1.0F, 1.0F, capeW, capeH, 10, 16, 64, 32);
                        graphics.blit(RenderPipelines.GUI_TEXTURED, texId, pairX + capeW + pairGap, wingY, wingU, 2.0F, miniWingW, miniWingH, 10, 20, 64, 32);
                    } else {
                        int capeH = Math.max(26, thumbAreaH - 4);
                        int capeW = Math.max(16, Math.round(capeH * (10.0F / 16.0F)));
                        if (capeW > thumbAreaW) {
                            capeW = thumbAreaW;
                            capeH = Math.round(capeW * 1.6F);
                        }
                        int px = cx + (m.cardW - capeW) / 2;
                        int py = thumbTop + (thumbAreaH - capeH) / 2;
                        graphics.fill(px - 1, py - 1, px + capeW + 1, py + capeH + 1, 0x55000000);
                        graphics.blit(RenderPipelines.GUI_TEXTURED, texId, px, py, 1.0F, 1.0F, capeW, capeH, 10, 16, 64, 32);
                    }
                }
            } else {
                graphics.drawCenteredString(this.font, "Invalid", cx + m.cardW / 2, thumbTop + thumbAreaH / 2 - 4, COL_DANGER);
            }

            // Top-left format / resolution badge
            String metaBadge = asset.isAnimated()
                ? (asset.sourceFormat().equals("GIF") ? "GIF " : "ANIM ") + asset.frameCount() + "f"
                : asset.resolutionBadge();
            graphics.drawString(this.font, metaBadge, cx + 5, cy + 4, asset.isAnimated() ? COL_ACCENT : COL_TEXT_DIM);

            // Top-right favorite star & delete button
            int starX = cx + m.cardW - 14;
            int starY = cy + 3;
            boolean overStar = isHovered && isInside(mouseX, mouseY, starX - 2, starY - 1, 14, 12);
            graphics.drawString(
                this.font,
                isFav ? "★" : "☆",
                starX,
                starY,
                isFav ? COL_ELYTRA_BADGE : (overStar ? COL_TEXT_PRIMARY : COL_TEXT_DIM)
            );

            if (asset.isDeletable() && (isHovered || asset.id().equals(this.pendingDeleteId))) {
                int delX = starX - 13;
                boolean confirming = asset.id().equals(this.pendingDeleteId);
                boolean overDel = isInside(mouseX, mouseY, delX - 2, starY - 1, 12, 12);
                graphics.drawString(
                    this.font,
                    confirming ? "!" : "×",
                    delX,
                    starY,
                    confirming || overDel ? COL_DANGER : COL_TEXT_MUTED
                );
            }

            // Hover quick-action strip for Cape / Wing / Both on valid Cape, Library, and combined Elytra cards
            boolean showQuickStrip = isHovered && asset.isValid() && m.cardW >= 84
                && (category != CosmeticCategory.ELYTRA || asset.isCombinedSheet());
            if (showQuickStrip) {
                int stripY = cy + m.cardH - 36;
                int stripH = 13;
                int segW = (m.cardW - 10) / 3;
                String[] labels = {"Cape", "Wing", "Both"};
                int[] colors = {COL_CAPE_BADGE, COL_ELYTRA_BADGE, COL_ACCENT};
                for (int s = 0; s < 3; s++) {
                    int bx = cx + 4 + s * (segW + 1);
                    boolean overSeg = isInside(mouseX, mouseY, bx, stripY, segW, stripH);
                    graphics.fill(bx, stripY, bx + segW, stripY + stripH, overSeg ? 0xE60F172A : 0xCC0D1017);
                    drawBorder(graphics, bx, stripY, segW, stripH, overSeg ? colors[s] : COL_BORDER_BRIGHT);
                    graphics.drawCenteredString(this.font, labels[s], bx + segW / 2, stripY + 3, overSeg ? colors[s] : COL_TEXT_PRIMARY);
                }
            }

            // Bottom title bar & active pills
            int nameY = cy + m.cardH - 21;
            String label = this.font.plainSubstrByWidth(asset.displayName(), m.cardW - 8);
            graphics.drawCenteredString(this.font, label, cx + m.cardW / 2, nameY, COL_TEXT_PRIMARY);

            int badgeY = cy + m.cardH - 11;
            if (isActiveCape && isActiveElytra) {
                graphics.drawCenteredString(this.font, "● CAPE + WING", cx + m.cardW / 2, badgeY, COL_ACCENT);
            } else if (isActiveCape) {
                graphics.drawCenteredString(this.font, "● ACTIVE CAPE", cx + m.cardW / 2, badgeY, COL_CAPE_BADGE);
            } else if (isActiveElytra) {
                graphics.drawCenteredString(this.font, "● ACTIVE WING", cx + m.cardW / 2, badgeY, COL_ELYTRA_BADGE);
            } else if (asset.isBundled()) {
                graphics.drawCenteredString(this.font, "LIBRARY • BOTH", cx + m.cardW / 2, badgeY, COL_TEXT_DIM);
            } else if (!asset.isValid()) {
                graphics.drawCenteredString(this.font, "CHECK FILE", cx + m.cardW / 2, badgeY, COL_DANGER);
            } else if (asset.isCombinedSheet()) {
                String sub = (category != asset.category()) ? "FROM SHEET" : "CAPE + WING";
                graphics.drawCenteredString(this.font, sub, cx + m.cardW / 2, badgeY, COL_TEXT_MUTED);
            } else {
                graphics.drawCenteredString(this.font, asset.isHd() ? "HD READY" : "CUSTOM", cx + m.cardW / 2, badgeY, COL_TEXT_DIM);
            }
        }

        graphics.disableScissor();

        // Crisp vertical scrollbar
        if (this.maxScroll > 0) {
            int trackX = this.gridX + this.gridW - 3;
            graphics.fill(trackX, this.gridY, trackX + 3, this.gridY + this.gridH, 0xFF1F2737);
            float viewRatio = (float) this.gridH / (float) m.totalContentH;
            int thumbH = Math.max(18, Math.round(this.gridH * viewRatio));
            int thumbY = this.gridY + Math.round((float) (this.scrollOffset / this.maxScroll) * (this.gridH - thumbH));
            graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, COL_ACCENT);
        }
    }

    private void renderEmptyState(GuiGraphics graphics, CosmeticCategory category) {
        int cx = this.gridX + this.gridW / 2;
        int cy = this.gridY + this.gridH / 2;
        int boxW = Math.min(this.gridW - 20, 260);
        int boxH = 74;
        int bx = cx - boxW / 2;
        int by = cy - boxH / 2;

        graphics.fill(bx, by, bx + boxW, by + boxH, 0xAA131926);
        drawBorder(graphics, bx, by, boxW, boxH, COL_BORDER_BRIGHT);

        String title;
        if (!this.searchQuery.isBlank() || this.favoritesOnly) {
            title = "No matching textures found.";
        } else if (category == CosmeticCategory.ELYTRA) {
            title = Component.translatable("screen.cloakcraft.empty.elytras").getString();
        } else {
            title = Component.translatable("screen.cloakcraft.empty.capes").getString();
        }

        graphics.drawCenteredString(this.font, title, cx, by + 16, COL_TEXT_PRIMARY);
        String hint1 = "Upload or drag & drop .png / .gif files onto this window.";
        String hint2 = "Full 64×32 Minecraft cape+elytra PNGs load BOTH — no cropping!";
        graphics.drawCenteredString(this.font, this.font.plainSubstrByWidth(hint1, boxW - 14), cx, by + 33, COL_TEXT_MUTED);
        graphics.drawCenteredString(this.font, this.font.plainSubstrByWidth(hint2, boxW - 14), cx, by + 46, COL_ACCENT);
    }

    private void renderPreviewDock(GuiGraphics graphics, int mouseX, int mouseY) {
        CloakCraftConfig cfg = CloakCraftClient.config();
        CosmeticTextureManager manager = CloakCraftClient.textures();

        graphics.fill(this.rightX, this.rightY, this.rightX + this.rightW, this.rightY + this.rightH, COL_PANEL);
        drawBorder(graphics, this.rightX, this.rightY, this.rightX + this.rightW, this.rightY + this.rightH, COL_BORDER);

        // Dock header
        graphics.drawString(
            this.font,
            Component.translatable("screen.cloakcraft.preview.title"),
            this.stageX,
            this.rightY + 8,
            COL_TEXT_PRIMARY
        );
        String angleHint = "Drag 360°";
        graphics.drawString(
            this.font,
            angleHint,
            this.stageX + this.stageW - this.font.width(angleHint),
            this.rightY + 8,
            COL_TEXT_DIM
        );

        // Stage container
        boolean overStage = isInside(mouseX, mouseY, this.stageX, this.stageY, this.stageW, this.stageH);
        graphics.fill(this.stageX, this.stageY, this.stageX + this.stageW, this.stageY + this.stageH, COL_PANEL_DEEP);
        drawBorder(graphics, this.stageX, this.stageY, this.stageW, this.stageH,
            this.draggingPreview || overStage ? COL_ACCENT : COL_BORDER_BRIGHT);

        // Subtle grid accent corners
        graphics.fill(this.stageX + 1, this.stageY + 1, this.stageX + 9, this.stageY + 2, COL_ACCENT);
        graphics.fill(this.stageX + this.stageW - 9, this.stageY + 1, this.stageX + this.stageW - 1, this.stageY + 2, COL_ACCENT);

        PlayerPreviewRenderer.render(
            graphics,
            this.font,
            this.stageX + 1,
            this.stageY + 1,
            this.stageX + this.stageW - 1,
            this.stageY + this.stageH - 1,
            this.previewYaw,
            this.previewPitch,
            this.previewShowElytra,
            this.previewGliding
        );

        // Active loadout readout card
        int infoY = this.stageY + this.stageH + 49;
        int infoH = 38;
        int maxInfoY = this.rightY + this.rightH - 56 - infoH;
        infoY = Math.min(infoY, maxInfoY);

        if (infoH > 20) {
            graphics.fill(this.stageX, infoY, this.stageX + this.stageW, infoY + infoH, 0xFF121722);
            drawBorder(graphics, this.stageX, infoY, this.stageW, infoH, COL_BORDER);

            CosmeticAsset cape = manager.activeCape();
            CosmeticAsset elytra = manager.activeElytra();

            String capeLabel = cape != null ? cape.displayName() : "Vanilla / None";
            String elytraLabel;
            int elytraColor;
            if (elytra != null) {
                elytraLabel = elytra.displayName();
                elytraColor = COL_ELYTRA_BADGE;
            } else if (cape != null && cfg.mirrorCapeToElytra) {
                elytraLabel = "Mirrored (" + cape.displayName() + ")";
                elytraColor = COL_ACCENT;
            } else {
                elytraLabel = "Vanilla / None";
                elytraColor = COL_TEXT_DIM;
            }

            int valMaxW = Math.max(30, this.stageW - 46);
            graphics.drawString(this.font, "Cape:", this.stageX + 6, infoY + 7, COL_TEXT_MUTED);
            graphics.drawString(
                this.font,
                this.font.plainSubstrByWidth(capeLabel, valMaxW),
                this.stageX + 40,
                infoY + 7,
                cape != null ? COL_CAPE_BADGE : COL_TEXT_DIM
            );

            graphics.drawString(this.font, "Wing:", this.stageX + 6, infoY + 21, COL_TEXT_MUTED);
            graphics.drawString(
                this.font,
                this.font.plainSubstrByWidth(elytraLabel, valMaxW),
                this.stageX + 40,
                infoY + 21,
                elytraColor
            );
        }
    }

    private void renderToast(GuiGraphics graphics) {
        if (this.toastMessage == null) {
            return;
        }
        long remaining = this.toastExpiresMs - System.currentTimeMillis();
        if (remaining <= 0L) {
            this.toastMessage = null;
            return;
        }
        int tw = Math.min(this.shellW - 24, this.font.width(this.toastMessage) + 20);
        int th = 20;
        int tx = this.shellX + (this.shellW - tw) / 2;
        int ty = this.shellY + this.shellH - th - 10;

        graphics.fill(tx, ty, tx + tw, ty + th, 0xF20F172A);
        drawBorder(graphics, tx, ty, tw, th, this.toastAccent);
        graphics.fill(tx + 1, ty + 1, tx + 4, ty + th - 1, this.toastAccent);
        graphics.drawCenteredString(
            this.font,
            this.font.plainSubstrByWidth(this.toastMessage, tw - 14),
            tx + tw / 2 + 1,
            ty + 6,
            COL_TEXT_PRIMARY
        );
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();

        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT
            && isInside(mx, my, this.stageX, this.stageY, this.stageW, this.stageH)) {
            this.draggingPreview = true;
            return true;
        }

        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT
            && this.activeTab != Tab.SETTINGS
            && isInside(mx, my, this.gridX, this.gridY, this.gridW, this.gridH)) {
            if (handleGridClick(mx, my, doubleClick)) {
                return true;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    private boolean handleGridClick(double mx, double my, boolean doubleClick) {
        CosmeticCategory category = this.activeTab.category;
        if (category == null) {
            return false;
        }
        CosmeticTextureManager manager = CloakCraftClient.textures();
        CloakCraftConfig cfg = CloakCraftClient.config();
        List<CosmeticAsset> items = manager.listByCategory(category, this.searchQuery, this.favoritesOnly);
        if (items.isEmpty()) {
            return false;
        }

        GridMetrics m = computeGridMetrics(items.size());
        for (int i = 0; i < items.size(); i++) {
            CosmeticAsset asset = items.get(i);
            int col = i % m.cols;
            int row = i / m.cols;
            int cx = this.gridX + col * (m.cardW + m.gap);
            int cy = this.gridY + row * (m.cardH + m.gap) - (int) Math.round(this.scrollOffset);

            if (!isInside(mx, my, cx, cy, m.cardW, m.cardH)) {
                continue;
            }

            // Check top-right Favorite star hit area
            int starX = cx + m.cardW - 14;
            int starY = cy + 3;
            if (isInside(mx, my, starX - 3, starY - 2, 16, 14)) {
                cfg.toggleFavorite(asset.id());
                return true;
            }

            // Check two-click Delete hit area
            if (asset.isDeletable()) {
                int delX = starX - 13;
                if (isInside(mx, my, delX - 3, starY - 2, 13, 14)) {
                    if (asset.id().equals(this.pendingDeleteId)
                        && System.currentTimeMillis() <= this.pendingDeleteExpiresMs) {
                        String name = asset.displayName();
                        this.pendingDeleteId = null;
                        if (manager.deleteUserAsset(asset.id())) {
                            showToast(Component.translatable("screen.cloakcraft.toast.deleted", name).getString(), COL_DANGER);
                            rebuildWidgetsForTab();
                        }
                    } else {
                        this.pendingDeleteId = asset.id();
                        this.pendingDeleteExpiresMs = System.currentTimeMillis() + 3500L;
                        showToast(Component.translatable("screen.cloakcraft.toast.confirm_delete", asset.displayName()).getString(), COL_ELYTRA_BADGE);
                    }
                    return true;
                }
            }

            if (!asset.isValid()) {
                showToast(asset.errorMessage() != null ? asset.errorMessage() : "Invalid image file", COL_DANGER);
                return true;
            }

            // Check Cape / Wing / Both quick-action strip on Cape, Library, and combined Elytra cards
            if ((category != CosmeticCategory.ELYTRA || asset.isCombinedSheet()) && m.cardW >= 84) {
                int stripY = cy + m.cardH - 36;
                int stripH = 13;
                int segW = (m.cardW - 10) / 3;
                if (my >= stripY && my <= stripY + stripH) {
                    for (int s = 0; s < 3; s++) {
                        int bx = cx + 4 + s * (segW + 1);
                        if (mx >= bx && mx <= bx + segW) {
                            if (s == 0) {
                                cfg.activeCapeId = asset.id();
                                showToast("Equipped cape: " + asset.displayName(), COL_CAPE_BADGE);
                            } else if (s == 1) {
                                cfg.activeElytraId = asset.id();
                                this.previewShowElytra = true;
                                showToast("Equipped elytra: " + asset.displayName(), COL_ELYTRA_BADGE);
                            } else {
                                cfg.activeCapeId = asset.id();
                                cfg.activeElytraId = asset.id();
                                this.previewShowElytra = true;
                                showToast("Equipped cape & elytra: " + asset.displayName(), COL_ACCENT);
                            }
                            cfg.save();
                            rebuildWidgetsForTab();
                            return true;
                        }
                    }
                }
            }

            // Double-click any combined sheet (or cape/library asset) to equip BOTH Cape & Elytra together
            if (doubleClick && (asset.isCombinedSheet() || category != CosmeticCategory.ELYTRA)) {
                cfg.activeCapeId = asset.id();
                cfg.activeElytraId = asset.id();
                this.previewShowElytra = true;
                showToast("Equipped cape & elytra: " + asset.displayName(), COL_ACCENT);
                cfg.save();
                rebuildWidgetsForTab();
                return true;
            }

            // Standard card click: smart matched-set switching on Capes/Library, independent wing pick on Elytras
            if (category == CosmeticCategory.ELYTRA) {
                if (asset.id().equals(cfg.activeElytraId)) {
                    cfg.activeElytraId = null;
                } else {
                    cfg.activeElytraId = asset.id();
                    this.previewShowElytra = true;
                }
            } else {
                boolean wasMatchedSet = cfg.activeElytraId == null
                    || (cfg.activeCapeId != null && cfg.activeCapeId.equals(cfg.activeElytraId));
                if (asset.id().equals(cfg.activeCapeId)) {
                    if (asset.id().equals(cfg.activeElytraId)) {
                        cfg.activeElytraId = null;
                    }
                    cfg.activeCapeId = null;
                } else {
                    cfg.activeCapeId = asset.id();
                    if (asset.isCombinedSheet() && wasMatchedSet) {
                        cfg.activeElytraId = asset.id();
                        this.previewShowElytra = true;
                        showToast("Equipped cape & elytra: " + asset.displayName(), COL_ACCENT);
                    }
                }
            }
            cfg.save();
            rebuildWidgetsForTab();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            this.draggingPreview = false;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (this.draggingPreview && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            this.previewYaw = (this.previewYaw - (float) dragX * 1.15F) % 360.0F;
            this.previewPitch = Math.max(-42.0F, Math.min(42.0F, this.previewPitch + (float) dragY * 0.65F));
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.activeTab != Tab.SETTINGS
            && isInside(mouseX, mouseY, this.gridX, this.gridY, this.gridW, this.gridH)
            && this.maxScroll > 0) {
            this.scrollOffset = Math.max(0.0, Math.min(this.maxScroll, this.scrollOffset - scrollY * 26.0));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        // Let M close the menu quickly unless typing inside the search input
        if (event.key() == GLFW.GLFW_KEY_M && (this.searchBox == null || !this.searchBox.isFocused())) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        CloakCraftClient.config().save();
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    private GridMetrics computeGridMetrics(int itemCount) {
        int gap = 7;
        int usableW = this.gridW - 6; // reserve space for scrollbar
        int cols = Math.max(2, Math.min(4, usableW / 92));
        int cardW = (usableW - gap * (cols - 1)) / cols;
        int cardH = Math.max(106, Math.min(138, (int) (cardW * 1.24F)));
        int rows = (itemCount + cols - 1) / cols;
        int totalH = rows * cardH + Math.max(0, rows - 1) * gap + 4;
        return new GridMetrics(cols, cardW, cardH, gap, totalH);
    }

    private record GridMetrics(int cols, int cardW, int cardH, int gap, int totalContentH) {
    }

    private static boolean isInside(double px, double py, int x, int y, int w, int h) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }

    private static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static final class CapeOffsetSlider extends AbstractSliderButton {
        private static final float MAX_OFFSET = 0.15F;
        private final CloakCraftConfig cfg;

        CapeOffsetSlider(int x, int y, int w, int h, CloakCraftConfig cfg) {
            super(x, y, w, h, Component.empty(), cfg.capeOffsetWithElytra / MAX_OFFSET);
            this.cfg = cfg;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            float val = Math.round(this.value * MAX_OFFSET * 200.0) / 200.0F;
            setMessage(Component.literal(String.format(Locale.ROOT, "Cape Depth Offset: %.3f", val)));
        }

        @Override
        protected void applyValue() {
            this.cfg.capeOffsetWithElytra = Math.round(this.value * MAX_OFFSET * 200.0) / 200.0F;
            this.cfg.save();
        }
    }

    private static final class AnimationFpsSlider extends AbstractSliderButton {
        private static final int MIN_FPS = 1;
        private static final int MAX_FPS = 30;
        private final CloakCraftConfig cfg;

        AnimationFpsSlider(int x, int y, int w, int h, CloakCraftConfig cfg) {
            super(x, y, w, h, Component.empty(), (cfg.globalAnimationFps - MIN_FPS) / (double) (MAX_FPS - MIN_FPS));
            this.cfg = cfg;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            int fps = currentFps();
            String suffix = this.cfg.useFileFrameTimings ? " FPS (fallback)" : " FPS";
            setMessage(Component.literal("Anim Speed: " + fps + suffix));
        }

        @Override
        protected void applyValue() {
            this.cfg.globalAnimationFps = currentFps();
            this.cfg.save();
        }

        private int currentFps() {
            return MIN_FPS + (int) Math.round(this.value * (MAX_FPS - MIN_FPS));
        }
    }
}
