package com.cloakcraft.texture;

import com.cloakcraft.CloakCraftClient;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Pointer;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Opens the native OS file picker asynchronously using SDL3's bundled
 * {@link SDLDialog#SDL_ShowOpenFileDialog} on Minecraft 26.3+ (which replaced GLFW/TinyFD with SDL3).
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

        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            ByteBuffer filterName = null;
            ByteBuffer filterPattern = null;
            SDL_DialogFileFilter.Buffer filters = null;
            SDL_DialogFileCallback[] callbackRef = new SDL_DialogFileCallback[1];

            try {
                filterName = MemoryUtil.memUTF8("Cape & Elytra Images");
                filterPattern = MemoryUtil.memUTF8("png;gif");
                filters = SDL_DialogFileFilter.calloc(1);
                filters.name(filterName).pattern(filterPattern);

                final ByteBuffer ownedName = filterName;
                final ByteBuffer ownedPattern = filterPattern;
                final SDL_DialogFileFilter.Buffer ownedFilters = filters;

                callbackRef[0] = SDL_DialogFileCallback.create((userdata, filelist, filter) -> {
                    boolean failed = (filelist == 0L);
                    List<Path> selected = new ArrayList<>();
                    if (!failed) {
                        for (int i = 0; ; i++) {
                            long strPtr = MemoryUtil.memGetAddress(filelist + (long) i * Pointer.POINTER_SIZE);
                            if (strPtr == 0L) {
                                break;
                            }
                            String pathStr = MemoryUtil.memUTF8(strPtr);
                            if (!pathStr.isBlank()) {
                                selected.add(Path.of(pathStr.trim()));
                            }
                        }
                    }

                    DIALOG_OPEN.set(false);
                    mc.execute(() -> {
                        MemoryUtil.memFree(ownedFilters);
                        MemoryUtil.memFree(ownedName);
                        MemoryUtil.memFree(ownedPattern);
                        if (callbackRef[0] != null) {
                            callbackRef[0].free();
                        }
                        if (failed) {
                            onError.accept("File dialog unavailable — drag & drop PNG/GIF files straight onto this window!");
                        } else {
                            onFilesSelected.accept(selected);
                        }
                    });
                });

                long windowHandle = mc.getWindow() != null ? mc.getWindow().handle() : 0L;
                String defaultPath = defaultDir.toAbsolutePath().toString() + java.io.File.separator;

                SDLDialog.SDL_ShowOpenFileDialog(
                    callbackRef[0],
                    0L,
                    windowHandle,
                    filters,
                    defaultPath,
                    true
                );
            } catch (Throwable t) {
                DIALOG_OPEN.set(false);
                if (filters != null) {
                    MemoryUtil.memFree(filters);
                }
                if (filterName != null) {
                    MemoryUtil.memFree(filterName);
                }
                if (filterPattern != null) {
                    MemoryUtil.memFree(filterPattern);
                }
                if (callbackRef[0] != null) {
                    callbackRef[0].free();
                }
                CloakCraftClient.LOGGER.warn("SDL3 native file dialog unavailable: {}", t.getMessage());
                onError.accept("File dialog unavailable — drag & drop PNG/GIF files straight onto this window!");
            }
        });
    }
}
