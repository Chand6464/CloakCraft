package com.cloakcraft.gui;

import com.cloakcraft.CloakCraftClient;
import com.cloakcraft.config.CloakCraftConfig;
import com.cloakcraft.render.PlayerPreviewRenderer;
import com.cloakcraft.texture.CosmeticAsset;
import com.cloakcraft.texture.CosmeticCategory;
import com.cloakcraft.texture.CosmeticTextureManager;
import com.cloakcraft.texture.NativeFileImporter;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.Window;
import net.minecraft.util.Identifier;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

import java.nio.file.Path;
import java.util.List;

/**
 * Native in-game CloakCraft cape wardrobe for Minecraft 1.8.9 (cape-only edition).
 * Supports static/HD PNG & animated GIF/strip uploads, the offline 8-cape animated library,
 * live 360-degree rotatable 3D player preview, and crisp/linear filtering controls.
 */
public final class CloakCraftScreen extends Screen {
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
    private static final int COL_GOLD = 0xFFFBBF24;
    private static final int COL_DANGER = 0xFFF87171;
    private static final int COL_TEXT_PRIMARY = 0xFFF8FAFC;
    private static final int COL_TEXT_MUTED = 0xFF94A3B8;
    private static final int COL_TEXT_DIM = 0xFF64748B;

    private static final Identifier ICON_TEX = new Identifier(CloakCraftClient.MOD_ID, "icon.png");
    private static final Identifier CLICK_SOUND = new Identifier("gui.button.press");

    private static final int ID_TAB_CAPES = 100;
    private static final int ID_TAB_LIBRARY = 101;
    private static final int ID_TAB_SETTINGS = 102;
    private static final int ID_TOGGLE_ENABLED = 103;
    private static final int ID_DONE = 104;
    private static final int ID_FAVORITES = 105;
    private static final int ID_UPLOAD = 106;
    private static final int ID_FOLDER = 107;
    private static final int ID_RELOAD = 108;
    private static final int ID_PREVIEW_FLIP = 109;
    private static final int ID_PREVIEW_ANIM = 110;
    private static final int ID_CLEAR_CAPE = 111;
    private static final int ID_SET_ENABLED = 120;
    private static final int ID_SET_FPS_SLIDER = 121;
    private static final int ID_SET_TIMINGS = 122;
    private static final int ID_SET_FILTER = 123;
    private static final int ID_SET_AUTOPAD = 124;
    private static final int ID_SET_SKINBTN = 125;
    private static final int ID_SET_RESET = 126;

    private enum Tab {
        CAPES(CosmeticCategory.CAPE),
        LIBRARY(CosmeticCategory.LIBRARY_CAPE),
        SETTINGS(null);

        final CosmeticCategory category;

        Tab(CosmeticCategory category) {
            this.category = category;
        }
    }

    private final Screen parent;

    private Tab activeTab = Tab.CAPES;
    private String searchQuery = "";
    private boolean favoritesOnly = false;
    private double scrollOffset = 0.0D;
    private int maxScroll = 0;

    private float previewYaw = 205.0F;
    private float previewPitch = 6.0F;
    private boolean draggingPreview = false;
    private int lastDragX = 0;
    private int lastDragY = 0;

    private String pendingDeleteId = null;
    private long pendingDeleteExpiresMs = 0L;

    private String toastMessage = null;
    private int toastAccent = COL_ACCENT;
    private long toastExpiresMs = 0L;

    private int shellX, shellY, shellW, shellH;
    private final int headerH = 34;
    private int leftX, leftY, leftW, leftH;
    private int gridX, gridY, gridW, gridH;
    private int rightX, rightY, rightW, rightH;
    private int stageX, stageY, stageW, stageH;

    private TextFieldWidget searchBox;

    public CloakCraftScreen(Screen parent) {
        this.parent = parent;
    }

    @Override
    public void init() {
        Keyboard.enableRepeatEvents(true);
        CloakCraftClient.textures().ensureInitialized();
        computeLayout();
        rebuildWidgetsForTab();
    }

    @Override
    public void removed() {
        Keyboard.enableRepeatEvents(false);
        super.removed();
    }

    @Override
    public void tick() {
        if (this.searchBox != null) {
            this.searchBox.tick();
        }
        super.tick();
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

        this.rightW = Math.max(150, Math.min(242, (int) (this.shellW * 0.34F)));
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
        this.stageH = Math.max(58, this.rightH - 108);
    }

    @SuppressWarnings("unchecked")
    private void rebuildWidgetsForTab() {
        this.buttons.clear();
        computeLayout();

        CloakCraftConfig cfg = CloakCraftClient.config();
        CosmeticTextureManager manager = CloakCraftClient.textures();

        int titleReserve = this.shellW >= 540 ? 116 : 28;
        int statusReserve = this.shellW >= 620 ? 148 : 112;
        int tabsStartX = this.shellX + titleReserve;
        int tabsAvailW = Math.max(150, this.shellW - titleReserve - statusReserve);
        int tabGap = 4;
        int tabW = Math.max(48, Math.min(104, (tabsAvailW - tabGap * 2) / 3));
        int tabY = this.shellY + 7;

        Tab[] tabs = Tab.values();
        int[] tabIds = new int[] { ID_TAB_CAPES, ID_TAB_LIBRARY, ID_TAB_SETTINGS };
        for (int i = 0; i < tabs.length; i++) {
            Tab tab = tabs[i];
            int bx = tabsStartX + i * (tabW + tabGap);
            ButtonWidget tabBtn = new ButtonWidget(tabIds[i], bx, tabY, tabW, 20, tabLabel(tab, tabW));
            tabBtn.active = (this.activeTab != tab);
            this.buttons.add(tabBtn);
        }

        int doneW = 50;
        int doneX = this.shellX + this.shellW - doneW - 8;
        int toggleW = this.shellW >= 620 ? 82 : 52;
        int toggleX = doneX - toggleW - 4;
        this.buttons.add(new ButtonWidget(
            ID_TOGGLE_ENABLED,
            toggleX,
            tabY,
            toggleW,
            20,
            toggleW >= 72
                ? ("Mod: " + (cfg.enabled ? "ON" : "OFF"))
                : (cfg.enabled ? "ON" : "OFF")
        ));
        this.buttons.add(new ButtonWidget(ID_DONE, doneX, tabY, doneW, 20, I18n.translate("screen.cloakcraft.action.done")));

        if (this.activeTab != Tab.SETTINGS) {
            int barY = this.leftY + 6;
            int barRight = this.leftX + this.leftW - 8;
            boolean compact = this.leftW < 340;
            int reloadW = compact ? 42 : 48;
            int folderW = compact ? 42 : 48;
            int uploadW = this.activeTab == Tab.CAPES ? (compact ? 62 : 96) : 0;
            int favW = compact ? 22 : 56;

            int rx = barRight;
            rx -= reloadW;
            this.buttons.add(new ButtonWidget(ID_RELOAD, rx, barY, reloadW, 18, I18n.translate("screen.cloakcraft.action.reload")));

            rx -= (folderW + 4);
            this.buttons.add(new ButtonWidget(ID_FOLDER, rx, barY, folderW, 18, I18n.translate("screen.cloakcraft.action.open_folder")));

            if (uploadW > 0) {
                rx -= (uploadW + 4);
                this.buttons.add(new ButtonWidget(
                    ID_UPLOAD,
                    rx,
                    barY,
                    uploadW,
                    18,
                    compact ? "+ Upload" : I18n.translate("screen.cloakcraft.action.upload")
                ));
            }

            rx -= (favW + 4);
            String favLabel = favW < 36
                ? (this.favoritesOnly ? "★" : "☆")
                : ((this.favoritesOnly ? "★ " : "☆ ") + I18n.translate("screen.cloakcraft.action.favorites_only"));
            this.buttons.add(new ButtonWidget(ID_FAVORITES, rx, barY, favW, 18, favLabel));

            int searchX = this.leftX + 8;
            int searchW = Math.max(60, rx - searchX - 4);
            boolean wasFocused = this.searchBox != null && this.searchBox.isFocused();
            this.searchBox = new TextFieldWidget(900, this.textRenderer, searchX, barY + 1, searchW, 16);
            this.searchBox.setMaxLength(64);
            this.searchBox.setHasBorder(true);
            this.searchBox.setText(this.searchQuery);
            this.searchBox.setFocused(wasFocused);
        } else {
            this.searchBox = null;
            buildSettingsWidgets(cfg);
        }

        // Preview Dock Controls (pure cape controls: Flip & Play/Pause Animation, plus Clear Cape)
        int controlsY = this.stageY + this.stageH + 5;
        int btnGap = 4;
        int colW = (this.rightW - 16 - btnGap) / 2;

        this.buttons.add(new ButtonWidget(
            ID_PREVIEW_FLIP,
            this.rightX + 8,
            controlsY,
            colW,
            18,
            I18n.translate("screen.cloakcraft.preview.flip")
        ));
        this.buttons.add(new ButtonWidget(
            ID_PREVIEW_ANIM,
            this.rightX + 8 + colW + btnGap,
            controlsY,
            colW,
            18,
            I18n.translate(manager.isPreviewPaused() ? "screen.cloakcraft.preview.anim_pause" : "screen.cloakcraft.preview.anim_play")
        ));

        int clearY = this.rightY + this.rightH - 26;
        this.buttons.add(new ButtonWidget(
            ID_CLEAR_CAPE,
            this.rightX + 8,
            clearY,
            this.rightW - 16,
            18,
            I18n.translate("screen.cloakcraft.action.clear_cape")
        ));
    }

    @SuppressWarnings("unchecked")
    private void buildSettingsWidgets(CloakCraftConfig cfg) {
        int sx = this.leftX + 12;
        int sw = this.leftW - 24;
        int y = this.leftY + 34;
        int rowH = 24;
        boolean twoCol = sw >= 270;
        int colW = twoCol ? (sw - 8) / 2 : sw;

        // Row 1: Mod Enabled | Animation Speed Slider
        this.buttons.add(new ButtonWidget(
            ID_SET_ENABLED,
            sx,
            y,
            colW,
            20,
            "Mod Enabled: " + (cfg.enabled ? "ON" : "OFF")
        ));
        int fpsX = twoCol ? sx + colW + 8 : sx;
        int fpsY = twoCol ? y : y + rowH;
        this.buttons.add(new FpsSliderButton(ID_SET_FPS_SLIDER, fpsX, fpsY, colW, 20, cfg));
        y = fpsY + rowH + 4;

        // Row 2: GIF / .mcmeta timings | Texture Filtering
        this.buttons.add(new ButtonWidget(
            ID_SET_TIMINGS,
            sx,
            y,
            colW,
            20,
            "File Frame Delays: " + (cfg.useFileFrameTimings ? "ON" : "OFF")
        ));
        int filtX = twoCol ? sx + colW + 8 : sx;
        int filtY = twoCol ? y : y + rowH;
        String filterText = cfg.smoothTextureFiltering ? "Smooth (Linear)" : "Crisp (Pixel)";
        this.buttons.add(new ButtonWidget(
            ID_SET_FILTER,
            filtX,
            filtY,
            colW,
            20,
            "Filter: " + filterText
        ));
        y = filtY + rowH + 4;

        // Row 3: Auto-Pad Legacy PNG | Skin Customization Button
        this.buttons.add(new ButtonWidget(
            ID_SET_AUTOPAD,
            sx,
            y,
            colW,
            20,
            "Auto-Pad Legacy PNG: " + (cfg.autoPadNonStandardCapes ? "ON" : "OFF")
        ));
        int skinX = twoCol ? sx + colW + 8 : sx;
        int skinY = twoCol ? y : y + rowH;
        this.buttons.add(new ButtonWidget(
            ID_SET_SKINBTN,
            skinX,
            skinY,
            colW,
            20,
            "Skin Menu Button: " + (cfg.showSkinMenuButton ? "ON" : "OFF")
        ));
        y = skinY + rowH + 6;

        // Row 4: Full-width Reset Cape to Vanilla
        this.buttons.add(new ButtonWidget(
            ID_SET_RESET,
            sx,
            y,
            sw,
            20,
            I18n.translate("screen.cloakcraft.action.reset_all")
        ));
    }

    private String tabLabel(Tab tab, int maxW) {
        CosmeticTextureManager manager = CloakCraftClient.textures();
        if (tab == Tab.SETTINGS) {
            return maxW >= 62 ? "Settings" : "Opts";
        }
        int count = manager.listByCategory(tab.category, "", false).size();
        String shortName = tab == Tab.CAPES
            ? (maxW >= 70 ? "Capes" : "Cape")
            : (maxW >= 78 ? "Library" : "Lib");
        return maxW >= 66 ? shortName + " (" + count + ")" : shortName;
    }

    @Override
    protected void buttonClicked(ButtonWidget button) {
        if (button == null || !button.active) {
            return;
        }
        CloakCraftConfig cfg = CloakCraftClient.config();
        CosmeticTextureManager manager = CloakCraftClient.textures();

        switch (button.id) {
            case ID_TAB_CAPES:
                this.activeTab = Tab.CAPES;
                this.scrollOffset = 0.0D;
                rebuildWidgetsForTab();
                break;
            case ID_TAB_LIBRARY:
                this.activeTab = Tab.LIBRARY;
                this.scrollOffset = 0.0D;
                rebuildWidgetsForTab();
                break;
            case ID_TAB_SETTINGS:
                this.activeTab = Tab.SETTINGS;
                this.scrollOffset = 0.0D;
                rebuildWidgetsForTab();
                break;
            case ID_TOGGLE_ENABLED:
            case ID_SET_ENABLED:
                cfg.enabled = !cfg.enabled;
                cfg.save();
                showToast(
                    I18n.translate(cfg.enabled ? "screen.cloakcraft.toast.toggled_on" : "screen.cloakcraft.toast.toggled_off"),
                    cfg.enabled ? COL_CAPE_BADGE : COL_DANGER
                );
                rebuildWidgetsForTab();
                break;
            case ID_DONE:
                this.client.setScreen(this.parent);
                break;
            case ID_FAVORITES:
                this.favoritesOnly = !this.favoritesOnly;
                this.scrollOffset = 0.0D;
                rebuildWidgetsForTab();
                break;
            case ID_UPLOAD:
                triggerUploadDialog();
                break;
            case ID_FOLDER:
                Path dir = this.activeTab.category != null
                    ? this.activeTab.category.directory()
                    : CloakCraftConfig.capesDir();
                NativeFileImporter.openFolderAsync(dir);
                showToast("Opened " + dir.getFileName().toString() + " folder", COL_ACCENT);
                break;
            case ID_RELOAD:
                manager.reloadAll();
                showToast(I18n.translate("screen.cloakcraft.toast.reloaded", manager.totalCount()), COL_ACCENT);
                rebuildWidgetsForTab();
                break;
            case ID_PREVIEW_FLIP:
                this.previewYaw = (this.previewYaw + 180.0F) % 360.0F;
                break;
            case ID_PREVIEW_ANIM:
                manager.togglePreviewPaused();
                rebuildWidgetsForTab();
                break;
            case ID_CLEAR_CAPE:
                cfg.activeCapeId = null;
                cfg.save();
                showToast(I18n.translate("screen.cloakcraft.toast.reset"), COL_GOLD);
                break;
            case ID_SET_TIMINGS:
                cfg.useFileFrameTimings = !cfg.useFileFrameTimings;
                cfg.save();
                rebuildWidgetsForTab();
                break;
            case ID_SET_FILTER:
                cfg.smoothTextureFiltering = !cfg.smoothTextureFiltering;
                cfg.save();
                manager.applyFilteringToAll(cfg.smoothTextureFiltering);
                rebuildWidgetsForTab();
                break;
            case ID_SET_AUTOPAD:
                cfg.autoPadNonStandardCapes = !cfg.autoPadNonStandardCapes;
                cfg.save();
                rebuildWidgetsForTab();
                break;
            case ID_SET_SKINBTN:
                cfg.showSkinMenuButton = !cfg.showSkinMenuButton;
                cfg.save();
                rebuildWidgetsForTab();
                break;
            case ID_SET_RESET:
                cfg.resetSelections();
                showToast(I18n.translate("screen.cloakcraft.toast.reset"), COL_GOLD);
                rebuildWidgetsForTab();
                break;
            default:
                break;
        }
    }

    private void triggerUploadDialog() {
        if (NativeFileImporter.isDialogOpen()) {
            return;
        }
        final CosmeticCategory targetCategory = this.activeTab.category != null
            ? this.activeTab.category
            : CosmeticCategory.CAPE;

        NativeFileImporter.pickImageFilesAsync(targetCategory.directory(), new NativeFileImporter.ImportCallback() {
            @Override
            public void onResult(List<Path> selectedFiles, boolean fallbackFolderOpened) {
                if (selectedFiles != null && !selectedFiles.isEmpty()) {
                    importPaths(selectedFiles, targetCategory);
                } else if (fallbackFolderOpened) {
                    showToast("Opened folder — drop PNG/GIF files there then click Reload", COL_GOLD);
                }
            }
        });
    }

    private void importPaths(List<Path> paths, CosmeticCategory targetCategory) {
        CosmeticTextureManager manager = CloakCraftClient.textures();
        CloakCraftConfig cfg = CloakCraftClient.config();

        int success = 0;
        CosmeticAsset lastImported = null;
        String lastError = null;
        Path firstBadFile = null;

        for (Path p : paths) {
            try {
                lastImported = manager.importExternalFile(p, targetCategory);
                success++;
            } catch (Exception e) {
                lastError = e.getMessage();
                firstBadFile = p;
            }
        }

        if (success > 0 && lastImported != null) {
            cfg.activeCapeId = lastImported.id();
            cfg.enabled = true;
            cfg.save();

            if (success == 1) {
                String animNote = lastImported.isAnimated()
                    ? ", " + lastImported.frameCount() + "f " + lastImported.sourceFormat()
                    : "";
                showToast(
                    I18n.translate(
                        "screen.cloakcraft.toast.imported",
                        lastImported.displayName(),
                        lastImported.frameWidth(),
                        lastImported.frameHeight(),
                        animNote
                    ),
                    COL_CAPE_BADGE
                );
            } else {
                showToast("Imported " + success + " cape texture(s)", COL_CAPE_BADGE);
            }
            this.scrollOffset = 0.0D;
            rebuildWidgetsForTab();
        } else if (firstBadFile != null) {
            String msg = lastError != null ? lastError : firstBadFile.getFileName().toString();
            showToast(I18n.translate("screen.cloakcraft.toast.error_import", msg), COL_DANGER);
        }
    }

    private List<CosmeticAsset> currentItems() {
        if (this.activeTab.category == null) {
            return java.util.Collections.emptyList();
        }
        return CloakCraftClient.textures().listByCategory(this.activeTab.category, this.searchQuery, this.favoritesOnly);
    }

    @Override
    public void render(int mouseX, int mouseY, float tickDelta) {
        fill(0, 0, this.width, this.height, COL_SCRIM);

        drawBorderedBox(this.shellX, this.shellY, this.shellW, this.shellH, COL_PANEL, COL_BORDER_BRIGHT);
        drawBorderedBox(this.shellX + 1, this.shellY + 1, this.shellW - 2, this.headerH - 2, COL_HEADER, COL_BORDER);

        // Brand badge
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableBlend();
        this.client.getTextureManager().bindTexture(ICON_TEX);
        drawTexture(this.shellX + 9, this.shellY + 8, 0.0F, 0.0F, 18, 18, 18, 18, 18.0F, 18.0F);

        if (this.shellW >= 540) {
            this.drawWithShadow(this.textRenderer, "CloakCraft", this.shellX + 32, this.shellY + 9, COL_TEXT_PRIMARY);
            this.drawWithShadow(this.textRenderer, "1.8.9 Cape Studio", this.shellX + 32, this.shellY + 19, COL_ACCENT);
        }

        // Left & Right columns
        drawBorderedBox(this.leftX, this.leftY, this.leftW, this.leftH, COL_PANEL_DEEP, COL_BORDER);
        drawBorderedBox(this.rightX, this.rightY, this.rightW, this.rightH, COL_PANEL_DEEP, COL_BORDER);

        if (this.activeTab == Tab.SETTINGS) {
            renderSettingsHeader();
        } else {
            renderCatalogGrid(mouseX, mouseY);
        }

        renderPreviewDock();

        if (this.searchBox != null) {
            this.searchBox.render();
            if (this.searchBox.getText().isEmpty() && !this.searchBox.isFocused()) {
                this.drawWithShadow(
                    this.textRenderer,
                    I18n.translate("screen.cloakcraft.search.placeholder"),
                    this.leftX + 12,
                    this.leftY + 11,
                    COL_TEXT_DIM
                );
            }
        }

        super.render(mouseX, mouseY, tickDelta);
        renderToast();
    }

    private void renderSettingsHeader() {
        this.drawWithShadow(this.textRenderer, "Cape Wardrobe Settings", this.leftX + 12, this.leftY + 12, COL_TEXT_PRIMARY);
        this.drawWithShadow(
            this.textRenderer,
            "100% client-side custom cape options for Minecraft 1.8.9.",
            this.leftX + 12,
            this.leftY + 23,
            COL_TEXT_MUTED
        );
    }

    private void renderCatalogGrid(int mouseX, int mouseY) {
        List<CosmeticAsset> items = currentItems();
        if (items.isEmpty()) {
            this.maxScroll = 0;
            this.scrollOffset = 0.0D;
            String title = I18n.translate("screen.cloakcraft.empty.capes");
            this.drawCenteredString(this.textRenderer, title, this.gridX + this.gridW / 2, this.gridY + 42, COL_TEXT_PRIMARY);
            List<String> wrapped = this.textRenderer.wrapLines(I18n.translate("screen.cloakcraft.empty.hint"), Math.max(120, this.gridW - 36));
            int y = this.gridY + 58;
            for (String line : wrapped) {
                this.drawCenteredString(this.textRenderer, line, this.gridX + this.gridW / 2, y, COL_TEXT_MUTED);
                y += 11;
            }
            return;
        }

        GridMetrics m = computeGridMetrics(items.size());
        this.maxScroll = Math.max(0, m.totalHeight - this.gridH);
        this.scrollOffset = Math.max(0.0D, Math.min(this.maxScroll, this.scrollOffset));

        Window window = new Window(this.client);
        int sf = Math.max(1, window.getScaleFactor());
        int dh = Math.max(1, Display.getHeight());
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(
            this.gridX * sf,
            Math.max(0, dh - (this.gridY + this.gridH) * sf),
            Math.max(1, this.gridW * sf),
            Math.max(1, this.gridH * sf)
        );

        CloakCraftConfig cfg = CloakCraftClient.config();
        int scrollPx = (int) Math.round(this.scrollOffset);

        for (int i = 0; i < items.size(); i++) {
            CosmeticAsset asset = items.get(i);
            int col = i % m.cols;
            int row = i / m.cols;
            int cx = this.gridX + col * (m.cardW + m.gap);
            int cy = this.gridY + row * (m.cardH + m.gap) - scrollPx;

            if (cy + m.cardH < this.gridY || cy > this.gridY + this.gridH) {
                continue;
            }

            boolean hovered = mouseX >= cx && mouseX < cx + m.cardW
                && mouseY >= cy && mouseY < cy + m.cardH
                && mouseY >= this.gridY && mouseY <= this.gridY + this.gridH;
            renderCard(asset, cx, cy, m.cardW, m.cardH, hovered, cfg, mouseX, mouseY);
        }

        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        if (this.maxScroll > 0) {
            int barX = this.gridX + this.gridW - 4;
            fill(barX, this.gridY, barX + 3, this.gridY + this.gridH, 0x60000000);
            int thumbH = Math.max(20, (int) ((double) this.gridH * this.gridH / (this.gridH + this.maxScroll)));
            int thumbY = this.gridY + (int) ((this.gridH - thumbH) * (this.scrollOffset / this.maxScroll));
            fill(barX, thumbY, barX + 3, thumbY + thumbH, COL_ACCENT);
        }
    }

    private void renderCard(
        CosmeticAsset asset,
        int x,
        int y,
        int w,
        int h,
        boolean hovered,
        CloakCraftConfig cfg,
        int mouseX,
        int mouseY
    ) {
        boolean isCape = asset.id().equals(cfg.activeCapeId);
        int bg = !asset.isValid() ? COL_CARD_ERR : (hovered ? COL_CARD_HOVER : COL_CARD);
        int border = isCape ? COL_CAPE_BADGE : (hovered ? COL_BORDER_BRIGHT : COL_BORDER);
        drawBorderedBox(x, y, w, h, bg, border);

        // Favorite star (top-right)
        boolean fav = cfg.isFavorite(asset.id());
        int starX = x + w - 13;
        int starY = y + 4;
        this.drawWithShadow(this.textRenderer, fav ? "★" : "☆", starX, starY, fav ? COL_GOLD : COL_TEXT_DIM);

        // Two-click delete X on custom files
        if (asset.isDeletable() && (hovered || asset.id().equals(this.pendingDeleteId))) {
            boolean armed = asset.id().equals(this.pendingDeleteId) && System.currentTimeMillis() < this.pendingDeleteExpiresMs;
            int delColor = armed ? COL_DANGER : COL_TEXT_MUTED;
            this.drawWithShadow(this.textRenderer, "×", x + 5, y + 4, delColor);
        }

        // Cape preview swatch
        int previewBoxY = y + 15;
        int previewBoxH = h - 46;
        int previewCenterX = x + w / 2;

        Identifier frameTex = asset.isValid() ? CloakCraftClient.textures().resolveFrameId(asset) : null;
        if (frameTex != null) {
            int maxH = Math.max(24, previewBoxH - 4);
            int maxW = Math.max(16, w - 24);
            int pw = Math.min(maxW, (int) (maxH * (10.0F / 16.0F)));
            int ph = Math.max(24, (int) (pw * (16.0F / 10.0F)));
            int px = previewCenterX - pw / 2;
            int py = previewBoxY + (previewBoxH - ph) / 2;

            fill(px - 1, py - 1, px + pw + 1, py + ph + 1, 0xFF0A0D14);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.enableBlend();
            this.client.getTextureManager().bindTexture(frameTex);
            drawTexture(px, py, 1.0F, 1.0F, 10, 16, pw, ph, 64.0F, 32.0F);
        } else {
            this.drawCenteredString(this.textRenderer, "INVALID", previewCenterX, previewBoxY + previewBoxH / 2 - 4, COL_DANGER);
        }

        // Badges row
        int badgeY = y + h - 29;
        String resBadge = asset.isAnimated() ? (asset.frameCount() + "F") : asset.resolutionBadge();
        int resColor = asset.isAnimated() ? COL_GOLD : (asset.isHd() ? COL_ACCENT : COL_TEXT_MUTED);
        drawBadge(x + 5, badgeY, resBadge, resColor);

        if (isCape) {
            drawBadge(x + w - 42, badgeY, "ACTIVE", COL_CAPE_BADGE);
        }

        // Title
        String trimmedTitle = this.textRenderer.trimToWidth(asset.displayName(), w - 10);
        this.drawCenteredString(this.textRenderer, trimmedTitle, x + w / 2, y + h - 14, COL_TEXT_PRIMARY);
    }

    private void renderPreviewDock() {
        this.drawWithShadow(this.textRenderer, I18n.translate("screen.cloakcraft.preview.title"), this.rightX + 10, this.rightY + 8, COL_TEXT_PRIMARY);
        this.drawWithShadow(this.textRenderer, I18n.translate("screen.cloakcraft.preview.drag_hint"), this.rightX + this.rightW - 88, this.rightY + 8, COL_TEXT_DIM);

        drawBorderedBox(this.stageX, this.stageY, this.stageW, this.stageH, 0xFF0E131D, COL_BORDER);
        fill(this.stageX + 12, this.stageY + this.stageH - 18, this.stageX + this.stageW - 12, this.stageY + this.stageH - 10, 0x4438BDF8);

        PlayerPreviewRenderer.renderStagePreview(
            this.stageX + 2,
            this.stageY + 2,
            this.stageW - 4,
            this.stageH - 4,
            this.previewYaw,
            this.previewPitch
        );

        int infoY = this.stageY + this.stageH + 28;
        CloakCraftConfig cfg = CloakCraftClient.config();
        CosmeticTextureManager manager = CloakCraftClient.textures();

        String capeName = I18n.translate("screen.cloakcraft.active.none");
        if (cfg.activeCapeId != null) {
            CosmeticAsset capeAsset = manager.get(cfg.activeCapeId);
            if (capeAsset != null) {
                capeName = capeAsset.displayName();
            }
        }
        String label = I18n.translate("screen.cloakcraft.active.cape") + ": " + capeName;
        String trimmed = this.textRenderer.trimToWidth(label, this.rightW - 20);
        this.drawWithShadow(this.textRenderer, trimmed, this.rightX + 10, infoY, COL_CAPE_BADGE);

        if (this.client != null && this.client.player == null) {
            List<String> note = this.textRenderer.wrapLines(I18n.translate("screen.cloakcraft.preview.title_screen_note"), this.rightW - 20);
            if (!note.isEmpty()) {
                this.drawWithShadow(this.textRenderer, note.get(0), this.rightX + 10, infoY + 12, COL_TEXT_DIM);
            }
        } else {
            this.drawWithShadow(
                this.textRenderer,
                "1.8.9 Client-Side Cape Wardrobe",
                this.rightX + 10,
                infoY + 12,
                COL_TEXT_DIM
            );
        }
    }

    private void renderToast() {
        if (this.toastMessage == null || System.currentTimeMillis() > this.toastExpiresMs) {
            this.toastMessage = null;
            return;
        }
        int tw = Math.min(this.shellW - 24, this.textRenderer.getStringWidth(this.toastMessage) + 18);
        int tx = this.shellX + (this.shellW - tw) / 2;
        int ty = this.shellY + this.shellH - 26;
        drawBorderedBox(tx, ty, tw, 18, 0xF0111827, this.toastAccent);
        String msg = this.textRenderer.trimToWidth(this.toastMessage, tw - 10);
        this.drawCenteredString(this.textRenderer, msg, tx + tw / 2, ty + 5, COL_TEXT_PRIMARY);
    }

    private void drawBorderedBox(int x, int y, int w, int h, int fillColor, int borderColor) {
        fill(x, y, x + w, y + h, fillColor);
        fill(x, y, x + w, y + 1, borderColor);
        fill(x, y + h - 1, x + w, y + h, borderColor);
        fill(x, y, x + 1, y + h, borderColor);
        fill(x + w - 1, y, x + w, y + h, borderColor);
    }

    private void drawBadge(int x, int y, String text, int color) {
        int bw = this.textRenderer.getStringWidth(text) + 6;
        drawBorderedBox(x, y, bw, 11, 0xCC0D121B, (color & 0x00FFFFFF) | 0x66000000);
        this.drawWithShadow(this.textRenderer, text, x + 3, y + 2, color);
    }

    private void showToast(String msg, int accent) {
        this.toastMessage = msg;
        this.toastAccent = accent;
        this.toastExpiresMs = System.currentTimeMillis() + 3400L;
    }

    @Override
    protected void keyPressed(char chr, int keyCode) {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                this.searchBox.setFocused(false);
                return;
            }
            if (this.searchBox.keyPressed(chr, keyCode)) {
                this.searchQuery = this.searchBox.getText();
                this.scrollOffset = 0.0D;
                return;
            }
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            this.client.setScreen(this.parent);
            return;
        }
        super.keyPressed(chr, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        super.mouseClicked(mouseX, mouseY, button);
        if (this.searchBox != null) {
            this.searchBox.mouseClicked(mouseX, mouseY, button);
        }

        if (button == 0 && mouseX >= this.stageX && mouseX < this.stageX + this.stageW
            && mouseY >= this.stageY && mouseY < this.stageY + this.stageH) {
            this.draggingPreview = true;
            this.lastDragX = mouseX;
            this.lastDragY = mouseY;
            return;
        }

        if (button == 0 && this.activeTab != Tab.SETTINGS
            && mouseX >= this.gridX && mouseX < this.gridX + this.gridW
            && mouseY >= this.gridY && mouseY < this.gridY + this.gridH) {
            handleGridClick(mouseX, mouseY);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int button) {
        this.draggingPreview = false;
        super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    protected void mouseDragged(int mouseX, int mouseY, int button, long mouseLastClicked) {
        if (this.draggingPreview && button == 0) {
            int dx = mouseX - this.lastDragX;
            int dy = mouseY - this.lastDragY;
            this.lastDragX = mouseX;
            this.lastDragY = mouseY;
            this.previewYaw = (this.previewYaw + dx * 1.15F) % 360.0F;
            this.previewPitch = Math.max(-45.0F, Math.min(45.0F, this.previewPitch + dy * 0.6F));
            return;
        }
        super.mouseDragged(mouseX, mouseY, button, mouseLastClicked);
    }

    @Override
    public void handleMouse() {
        super.handleMouse();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && this.activeTab != Tab.SETTINGS && this.maxScroll > 0) {
            this.scrollOffset = Math.max(0.0D, Math.min(this.maxScroll, this.scrollOffset - Integer.signum(wheel) * 28.0D));
        }
    }

    private void handleGridClick(int mouseX, int mouseY) {
        List<CosmeticAsset> items = currentItems();
        if (items.isEmpty()) {
            return;
        }
        GridMetrics m = computeGridMetrics(items.size());
        int scrollPx = (int) Math.round(this.scrollOffset);

        for (int i = 0; i < items.size(); i++) {
            CosmeticAsset asset = items.get(i);
            int col = i % m.cols;
            int row = i / m.cols;
            int cx = this.gridX + col * (m.cardW + m.gap);
            int cy = this.gridY + row * (m.cardH + m.gap) - scrollPx;
            if (mouseX < cx || mouseX >= cx + m.cardW || mouseY < cy || mouseY >= cy + m.cardH) {
                continue;
            }

            playClickSound();
            CloakCraftConfig cfg = CloakCraftClient.config();

            // Favorite star hit box (top-right corner)
            if (mouseX >= cx + m.cardW - 18 && mouseY <= cy + 16) {
                cfg.toggleFavorite(asset.id());
                return;
            }

            // Two-click delete hit box (top-left corner on user files)
            if (asset.isDeletable() && mouseX <= cx + 16 && mouseY <= cy + 16) {
                long now = System.currentTimeMillis();
                if (asset.id().equals(this.pendingDeleteId) && now < this.pendingDeleteExpiresMs) {
                    this.pendingDeleteId = null;
                    if (CloakCraftClient.textures().deleteAsset(asset.id())) {
                        showToast(I18n.translate("screen.cloakcraft.toast.deleted", asset.displayName()), COL_GOLD);
                        rebuildWidgetsForTab();
                    }
                } else {
                    this.pendingDeleteId = asset.id();
                    this.pendingDeleteExpiresMs = now + 3500L;
                    showToast(I18n.translate("screen.cloakcraft.toast.confirm_delete", asset.displayName()), COL_DANGER);
                }
                return;
            }

            if (!asset.isValid()) {
                showToast(
                    I18n.translate("screen.cloakcraft.toast.error_import", asset.errorMessage() != null ? asset.errorMessage() : "invalid"),
                    COL_DANGER
                );
                return;
            }

            if (asset.id().equals(cfg.activeCapeId)) {
                cfg.activeCapeId = null;
            } else {
                cfg.activeCapeId = asset.id();
                cfg.enabled = true;
            }
            cfg.save();
            return;
        }
    }

    private void playClickSound() {
        if (this.client != null && this.client.getSoundManager() != null) {
            this.client.getSoundManager().play(PositionedSoundInstance.master(CLICK_SOUND, 1.0F));
        }
    }

    private GridMetrics computeGridMetrics(int itemCount) {
        int usableW = Math.max(88, this.gridW - 6);
        int gap = 6;
        int cols = Math.max(1, (usableW + gap) / 96);
        int cardW = Math.max(76, (usableW - gap * (cols - 1)) / cols);
        int cardH = 104;
        int rows = (int) Math.ceil((double) itemCount / (double) cols);
        int totalH = rows * cardH + Math.max(0, rows - 1) * gap;
        return new GridMetrics(cols, cardW, cardH, gap, totalH);
    }

    @Override
    public boolean shouldPauseGame() {
        return false;
    }

    private static final class GridMetrics {
        final int cols;
        final int cardW;
        final int cardH;
        final int gap;
        final int totalHeight;

        GridMetrics(int cols, int cardW, int cardH, int gap, int totalHeight) {
            this.cols = cols;
            this.cardW = cardW;
            this.cardH = cardH;
            this.gap = gap;
            this.totalHeight = totalHeight;
        }
    }

    private static final class FpsSliderButton extends ButtonWidget {
        private final CloakCraftConfig cfg;
        private boolean dragging = false;

        FpsSliderButton(int id, int x, int y, int width, int height, CloakCraftConfig cfg) {
            super(id, x, y, width, height, "");
            this.cfg = cfg;
            updateLabel();
        }

        private void updateLabel() {
            this.message = "Anim Speed: " + this.cfg.globalAnimationFps + " FPS";
        }

        @Override
        protected int getYImage(boolean hovered) {
            return 0;
        }

        @Override
        public boolean isMouseOver(MinecraftClient client, int mouseX, int mouseY) {
            if (super.isMouseOver(client, mouseX, mouseY)) {
                this.dragging = true;
                updateValueFromMouse(mouseX);
                return true;
            }
            return false;
        }

        @Override
        protected void mouseDragged(MinecraftClient client, int mouseX, int mouseY) {
            if (this.visible && this.dragging) {
                updateValueFromMouse(mouseX);
            }
        }

        @Override
        public void mouseReleased(int mouseX, int mouseY) {
            this.dragging = false;
        }

        private void updateValueFromMouse(int mouseX) {
            double ratio = Math.max(0.0D, Math.min(1.0D, (double) (mouseX - (this.x + 4)) / (double) Math.max(1, this.width - 8)));
            int nextFps = Math.max(1, Math.min(30, (int) Math.round(1.0D + ratio * 29.0D)));
            if (this.cfg.globalAnimationFps != nextFps) {
                this.cfg.globalAnimationFps = nextFps;
                this.cfg.save();
                updateLabel();
            }
        }

        @Override
        public void render(MinecraftClient client, int mouseX, int mouseY) {
            if (!this.visible) {
                return;
            }
            this.hovered = mouseX >= this.x && mouseY >= this.y
                && mouseX < this.x + this.width && mouseY < this.y + this.height;
            mouseDragged(client, mouseX, mouseY);

            double frac = Math.max(0.0D, Math.min(1.0D, (this.cfg.globalAnimationFps - 1.0D) / 29.0D));
            int border = this.hovered ? COL_BORDER_BRIGHT : COL_BORDER;
            DrawableHelper.fill(this.x, this.y, this.x + this.width, this.y + this.height, COL_CARD);
            DrawableHelper.fill(this.x, this.y, this.x + this.width, this.y + 1, border);
            DrawableHelper.fill(this.x, this.y + this.height - 1, this.x + this.width, this.y + this.height, border);

            int thumbX = this.x + (int) Math.round(frac * (this.width - 8));
            DrawableHelper.fill(this.x + 1, this.y + 1, thumbX + 4, this.y + this.height - 1, 0x4438BDF8);
            DrawableHelper.fill(thumbX, this.y + 1, thumbX + 8, this.y + this.height - 1, COL_ACCENT);

            this.drawCenteredString(
                client.textRenderer,
                this.message,
                this.x + this.width / 2,
                this.y + (this.height - 8) / 2,
                COL_TEXT_PRIMARY
            );
        }
    }
}
