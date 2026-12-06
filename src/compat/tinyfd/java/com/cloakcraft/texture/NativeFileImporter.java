package com.cloakcraft.texture;

import com.cloakcraft.CloakCraftClient;
import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Opens the native OS file picker asynchronously using LWJGL's bundled
 * {@link TinyFileDialogs} (Minecraft 1.21.11, 26.1, and 26.2) so the render thread never freezes.
 */
public final class NativeFileImporter {
    private static final AtomicBoolean DIALOG_OPEN = new AtomicBoolean(false);

    private NativeFileImporter() {
    }

    public static boolean isDialogOpen() {
        return DIALOG_OPEN.get();
    }

    public static void openImagePickerAsync(
        String dialogTitle,
        Path defaultDir,
        Consumer<List<Path>> onFilesSelected,
        Consumer<String> onError
    ) {
        if (!DIALOG_OPEN.compareAndSet(false, true)) {
            return;
        }

        CompletableFuture.runAsync(() -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(2);
                filters.put(stack.UTF8("*.png"));
                filters.put(stack.UTF8("*.gif"));
                filters.flip();

                String defaultPath = defaultDir.toAbsolutePath().toString() + java.io.File.separator;
                String result = TinyFileDialogs.tinyfd_openFileDialog(
                    dialogTitle,
                    defaultPath,
                    filters,
                    "Cape & Elytra Images (*.png, *.gif)",
                    true
                );

                List<Path> selected = new ArrayList<>();
                if (result != null && !result.isBlank()) {
                    // TinyFileDialogs separates multi-selected paths with '|'
                    for (String part : result.split("\\|")) {
                        String trimmed = part.trim();
                        if (!trimmed.isEmpty()) {
                            selected.add(Path.of(trimmed));
                        }
                    }
                }
                Minecraft.getInstance().execute(() -> onFilesSelected.accept(selected));
            } catch (Throwable t) {
                CloakCraftClient.LOGGER.warn("Native file dialog unavailable: {}", t.getMessage());
                Minecraft.getInstance().execute(() -> onError.accept(
                    "File dialog unavailable — drag & drop PNG/GIF files straight onto this window!"
                ));
            } finally {
                DIALOG_OPEN.set(false);
            }
        });
    }
}
