package com.cloakcraft.texture;

import com.cloakcraft.CloakCraftClient;
import net.minecraft.client.MinecraftClient;

import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Asynchronous OS file chooser and folder launcher for LWJGL 2 (Minecraft 1.8.9).
 * Falls back gracefully to opening the folder when AWT/Swing UI is headless or restricted.
 */
public final class NativeFileImporter {
    private static final AtomicBoolean DIALOG_OPEN = new AtomicBoolean(false);

    public interface ImportCallback {
        void onResult(List<Path> selectedFiles, boolean fallbackFolderOpened);
    }

    private NativeFileImporter() {
    }

    public static boolean isDialogOpen() {
        return DIALOG_OPEN.get();
    }

    public static void pickImageFilesAsync(final Path initialDir, final ImportCallback callback) {
        if (!DIALOG_OPEN.compareAndSet(false, true)) {
            return;
        }
        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Path> picked = new ArrayList<Path>();
                boolean fallbackOpened = false;
                try {
                    if (GraphicsEnvironment.isHeadless()) {
                        fallbackOpened = openFolderSync(initialDir);
                    } else {
                        try {
                            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                        } catch (Exception ignored) {
                        }
                        final JFileChooser chooser = new JFileChooser(initialDir != null ? initialDir.toFile() : null);
                        chooser.setDialogTitle("Select Cape Texture (PNG or GIF)");
                        chooser.setMultiSelectionEnabled(true);
                        chooser.setFileFilter(new FileNameExtensionFilter("Cape Textures (*.png, *.gif)", "png", "gif"));
                        final int[] result = new int[] { JFileChooser.CANCEL_OPTION };
                        SwingUtilities.invokeAndWait(new Runnable() {
                            @Override
                            public void run() {
                                result[0] = chooser.showOpenDialog(null);
                            }
                        });
                        if (result[0] == JFileChooser.APPROVE_OPTION) {
                            File[] files = chooser.getSelectedFiles();
                            if (files != null && files.length > 0) {
                                for (File f : files) {
                                    if (f != null && f.isFile()) {
                                        picked.add(f.toPath());
                                    }
                                }
                            } else if (chooser.getSelectedFile() != null && chooser.getSelectedFile().isFile()) {
                                picked.add(chooser.getSelectedFile().toPath());
                            }
                        }
                    }
                } catch (Throwable t) {
                    CloakCraftClient.LOGGER.warn("Swing file chooser unavailable; opening folder fallback", t);
                    fallbackOpened = openFolderSync(initialDir);
                } finally {
                    DIALOG_OPEN.set(false);
                }

                final List<Path> finalPicked = Collections.unmodifiableList(picked);
                final boolean finalFallback = fallbackOpened;
                CloakCraftClient.runOnClientThread(new Runnable() {
                    @Override
                    public void run() {
                        callback.onResult(finalPicked, finalFallback);
                    }
                });
            }
        }, "CloakCraft-FileChooser");
        worker.setDaemon(true);
        worker.start();
    }

    public static void openFolderAsync(final Path folder) {
        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                openFolderSync(folder);
            }
        }, "CloakCraft-FolderOpener");
        worker.setDaemon(true);
        worker.start();
    }

    private static boolean openFolderSync(Path folder) {
        if (folder == null) {
            return false;
        }
        try {
            Files.createDirectories(folder);
            if (!GraphicsEnvironment.isHeadless() && Desktop.isDesktopSupported()) {
                Desktop desktop = Desktop.getDesktop();
                if (desktop.isSupported(Desktop.Action.OPEN)) {
                    desktop.open(folder.toFile());
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            String cmd;
            if (os.contains("win")) {
                cmd = "explorer";
            } else if (os.contains("mac")) {
                cmd = "open";
            } else {
                cmd = "xdg-open";
            }
            new ProcessBuilder(cmd, folder.toAbsolutePath().toString()).start();
            return true;
        } catch (Throwable t) {
            CloakCraftClient.LOGGER.warn("Could not open folder {}", folder, t);
            return false;
        }
    }
}
