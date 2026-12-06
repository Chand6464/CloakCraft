package com.cloakcraft.texture;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import org.jetbrains.annotations.Nullable;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Decodes and normalizes static PNGs, HD PNGs (up to 4K 4096x2048), vertical-strip
 * animated PNGs (with optional {@code .mcmeta} frame timing), and animated GIFs into
 * Minecraft-ready {@code 2:1} {@link NativeImage} frames.
 */
public final class TextureNormalizer {
    public static final int MAX_FRAME_WIDTH = 4096;
    public static final int MAX_FRAME_HEIGHT = 2048;
    public static final int MAX_ANIMATION_FRAMES = 240;
    /** Guards client memory (~192 MB RGBA ceiling per single animated texture). */
    private static final long MAX_TOTAL_PIXELS = 48_000_000L;
    private static final int DEFAULT_FRAME_TIME_MS = 100;

    private TextureNormalizer() {
    }

    public static boolean isSupportedExtension(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".png") || name.endsWith(".gif");
    }

    public static DecodedFrames decodeFile(Path path, boolean autoPadLegacy, boolean populateEmptyElytra) throws IOException {
        String lower = path.getFileName().toString().toLowerCase(Locale.ROOT);
        byte[] bytes = Files.readAllBytes(path);
        if (bytes.length == 0) {
            throw new IOException("Image file is empty");
        }
        if (lower.endsWith(".gif") || looksLikeGif(bytes)) {
            return decodeGif(bytes, autoPadLegacy, populateEmptyElytra);
        }
        Path mcmetaPath = path.resolveSibling(path.getFileName().toString() + ".mcmeta");
        String mcmetaJson = Files.exists(mcmetaPath)
            ? Files.readString(mcmetaPath, StandardCharsets.UTF_8)
            : null;
        return decodePng(bytes, mcmetaJson, DEFAULT_FRAME_TIME_MS, autoPadLegacy, populateEmptyElytra);
    }

    public static DecodedFrames decodeBundledStrip(
        InputStream stream,
        int defaultFrameTimeMs,
        boolean populateEmptyElytra
    ) throws IOException {
        byte[] bytes = stream.readAllBytes();
        return decodePng(bytes, null, defaultFrameTimeMs, false, populateEmptyElytra);
    }

    private static boolean looksLikeGif(byte[] bytes) {
        return bytes.length >= 6
            && bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F'
            && bytes[3] == '8' && (bytes[4] == '7' || bytes[4] == '9') && bytes[5] == 'a';
    }

    private static DecodedFrames decodePng(
        byte[] bytes,
        @Nullable String mcmetaJson,
        int defaultFrameTimeMs,
        boolean autoPadLegacy,
        boolean populateEmptyElytra
    ) throws IOException {
        try (NativeImage source = NativeImage.read(new ByteArrayInputStream(bytes))) {
            int w = source.getWidth();
            int h = source.getHeight();
            if (w <= 0 || h <= 0) {
                throw new IOException("Invalid PNG dimensions: " + w + "x" + h);
            }

            // Detect vertical animated sprite strip: standard 2:1 frame height = width / 2
            boolean isStandardStrip = (w >= 16) && (w % 2 == 0) && (h > w / 2) && (h % (w / 2) == 0);
            if (isStandardStrip) {
                int frameH = w / 2;
                int rawFrameCount = h / frameH;
                validateFrameBudget(w, frameH, rawFrameCount);

                List<NativeImage> rawFrames = new ArrayList<>(rawFrameCount);
                boolean anyCape = false;
                boolean anyNativeElytra = false;
                long totalSouth = 0;
                long totalNorth = 0;
                try {
                    for (int f = 0; f < rawFrameCount; f++) {
                        NativeImage frame = new NativeImage(w, frameH, false);
                        int yOffset = f * frameH;
                        for (int y = 0; y < frameH; y++) {
                            for (int x = 0; x < w; x++) {
                                frame.setPixel(x, y, source.getPixel(x, yOffset + y));
                            }
                        }
                        UvScan scan = inspectUvRegions(frame);
                        if (scan.hasCape) anyCape = true;
                        if (scan.hasElytra) anyNativeElytra = true;
                        totalSouth += scan.elytraSouthPixels;
                        totalNorth += scan.elytraNorthPixels;

                        if (populateEmptyElytra && !scan.hasElytra && scan.hasCape) {
                            autoPopulateElytraUvIfEmpty(frame);
                        }
                        rawFrames.add(frame);
                    }
                    float previewU = chooseElytraPreviewU(anyNativeElytra, totalSouth, totalNorth);
                    return applyMcmetaOrdering(rawFrames, mcmetaJson, defaultFrameTimeMs, w, frameH, anyCape, anyNativeElytra, previewU);
                } catch (Throwable t) {
                    for (NativeImage img : rawFrames) {
                        img.close();
                    }
                    if (t instanceof IOException ioe) {
                        throw ioe;
                    }
                    throw new IOException("Failed to slice animated PNG strip: " + t.getMessage(), t);
                }
            }

            // Static PNG (exact 2:1 or auto-padded non-standard aspect ratio)
            NativeImage normalized = normalizeSingleFrame(source, autoPadLegacy);
            try {
                validateFrameBudget(normalized.getWidth(), normalized.getHeight(), 1);
                UvScan scan = inspectUvRegions(normalized);
                if (populateEmptyElytra && !scan.hasElytra && scan.hasCape) {
                    autoPopulateElytraUvIfEmpty(normalized);
                }
                float previewU = chooseElytraPreviewU(scan.hasElytra, scan.elytraSouthPixels, scan.elytraNorthPixels);
                return new DecodedFrames(
                    List.of(normalized),
                    new int[]{defaultFrameTimeMs},
                    normalized.getWidth(),
                    normalized.getHeight(),
                    "PNG",
                    scan.hasCape,
                    scan.hasElytra,
                    previewU
                );
            } catch (Throwable t) {
                normalized.close();
                if (t instanceof IOException ioe) {
                    throw ioe;
                }
                throw new IOException("Failed to process PNG: " + t.getMessage(), t);
            }
        }
    }

    private static DecodedFrames applyMcmetaOrdering(
        List<NativeImage> rawFrames,
        @Nullable String mcmetaJson,
        int defaultFrameTimeMs,
        int frameW,
        int frameH,
        boolean hasNativeCape,
        boolean hasNativeElytra,
        float elytraPreviewU
    ) {
        int rawCount = rawFrames.size();
        int fallbackMs = Math.max(20, defaultFrameTimeMs);
        if (mcmetaJson == null || mcmetaJson.isBlank()) {
            int[] durations = new int[rawCount];
            Arrays.fill(durations, fallbackMs);
            return new DecodedFrames(rawFrames, durations, frameW, frameH, "STRIP", hasNativeCape, hasNativeElytra, elytraPreviewU);
        }
        try {
            JsonObject root = JsonParser.parseString(mcmetaJson).getAsJsonObject();
            JsonObject anim = root.has("animation") && root.get("animation").isJsonObject()
                ? root.getAsJsonObject("animation")
                : null;
            if (anim == null) {
                int[] durations = new int[rawCount];
                Arrays.fill(durations, fallbackMs);
                return new DecodedFrames(rawFrames, durations, frameW, frameH, "STRIP", hasNativeCape, hasNativeElytra, elytraPreviewU);
            }
            int baseTicks = anim.has("frametime") ? Math.max(1, anim.get("frametime").getAsInt()) : Math.max(1, fallbackMs / 50);
            int baseMs = Math.max(20, baseTicks * 50);

            if (!anim.has("frames") || !anim.get("frames").isJsonArray()) {
                int[] durations = new int[rawCount];
                Arrays.fill(durations, baseMs);
                return new DecodedFrames(rawFrames, durations, frameW, frameH, "STRIP", hasNativeCape, hasNativeElytra, elytraPreviewU);
            }

            JsonArray frameSeq = anim.getAsJsonArray("frames");
            List<NativeImage> ordered = new ArrayList<>();
            List<Integer> times = new ArrayList<>();
            for (JsonElement elem : frameSeq) {
                int idx;
                int ms = baseMs;
                if (elem.isJsonPrimitive()) {
                    idx = elem.getAsInt();
                } else if (elem.isJsonObject()) {
                    JsonObject obj = elem.getAsJsonObject();
                    idx = obj.has("index") ? obj.get("index").getAsInt() : 0;
                    if (obj.has("time")) {
                        ms = Math.max(20, obj.get("time").getAsInt() * 50);
                    }
                } else {
                    continue;
                }
                if (idx >= 0 && idx < rawCount && ordered.size() < MAX_ANIMATION_FRAMES) {
                    ordered.add(copyNativeImage(rawFrames.get(idx)));
                    times.add(ms);
                }
            }
            if (!ordered.isEmpty()) {
                for (NativeImage raw : rawFrames) {
                    raw.close();
                }
                int[] durations = new int[times.size()];
                for (int i = 0; i < times.size(); i++) {
                    durations[i] = times.get(i);
                }
                return new DecodedFrames(ordered, durations, frameW, frameH, "STRIP", hasNativeCape, hasNativeElytra, elytraPreviewU);
            }
        } catch (Exception ignored) {
            // Fall back to sequential frames with default timing if .mcmeta is malformed
        }
        int[] durations = new int[rawCount];
        Arrays.fill(durations, fallbackMs);
        return new DecodedFrames(rawFrames, durations, frameW, frameH, "STRIP", hasNativeCape, hasNativeElytra, elytraPreviewU);
    }

    private static DecodedFrames decodeGif(
        byte[] bytes,
        boolean autoPadLegacy,
        boolean populateEmptyElytra
    ) throws IOException {
        Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");
        if (!readers.hasNext()) {
            throw new IOException("No GIF image decoder available in this JVM");
        }
        ImageReader reader = readers.next();
        List<NativeImage> outputFrames = new ArrayList<>();
        List<Integer> durations = new ArrayList<>();
        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            reader.setInput(iis, false);
            int numFrames = reader.getNumImages(true);
            if (numFrames <= 0) {
                throw new IOException("GIF contains no image frames");
            }
            if (numFrames > MAX_ANIMATION_FRAMES) {
                throw new IOException("GIF exceeds max frame limit (" + numFrames + " > " + MAX_ANIMATION_FRAMES + ")");
            }

            int canvasW = reader.getWidth(0);
            int canvasH = reader.getHeight(0);
            IIOMetadata streamMeta = reader.getStreamMetadata();
            if (streamMeta != null) {
                int[] screenSize = extractGifLogicalScreenSize(streamMeta);
                if (screenSize != null) {
                    canvasW = Math.max(canvasW, screenSize[0]);
                    canvasH = Math.max(canvasH, screenSize[1]);
                }
            }
            if (canvasW <= 0 || canvasH <= 0 || canvasW > MAX_FRAME_WIDTH || canvasH > MAX_FRAME_WIDTH) {
                throw new IOException("Unsupported GIF dimensions: " + canvasW + "x" + canvasH);
            }

            BufferedImage master = new BufferedImage(canvasW, canvasH, BufferedImage.TYPE_INT_ARGB);
            Graphics2D masterG = master.createGraphics();
            masterG.setBackground(new Color(0, 0, 0, 0));

            int finalW = -1;
            int finalH = -1;
            long totalPixels = 0;
            boolean anyCape = false;
            boolean anyNativeElytra = false;
            long totalSouth = 0;
            long totalNorth = 0;

            try {
                for (int i = 0; i < numFrames; i++) {
                    BufferedImage raw = reader.read(i);
                    IIOMetadata meta = reader.getImageMetadata(i);
                    GifFrameInfo info = extractGifFrameInfo(meta);

                    BufferedImage previousSnapshot = null;
                    if ("restoreToPrevious".equals(info.disposal)) {
                        previousSnapshot = deepCopy(master);
                    }

                    masterG.setComposite(AlphaComposite.SrcOver);
                    masterG.drawImage(raw, info.left, info.top, null);

                    try (NativeImage rawNative = bufferedToNative(master)) {
                        NativeImage normalized = normalizeSingleFrame(rawNative, autoPadLegacy);
                        if (finalW < 0) {
                            finalW = normalized.getWidth();
                            finalH = normalized.getHeight();
                            validateFrameBudget(finalW, finalH, numFrames);
                        }
                        totalPixels += (long) normalized.getWidth() * normalized.getHeight();
                        if (totalPixels > MAX_TOTAL_PIXELS) {
                            normalized.close();
                            throw new IOException("GIF exceeds memory safety limit");
                        }
                        UvScan scan = inspectUvRegions(normalized);
                        if (scan.hasCape) anyCape = true;
                        if (scan.hasElytra) anyNativeElytra = true;
                        totalSouth += scan.elytraSouthPixels;
                        totalNorth += scan.elytraNorthPixels;

                        if (populateEmptyElytra && !scan.hasElytra && scan.hasCape) {
                            autoPopulateElytraUvIfEmpty(normalized);
                        }
                        outputFrames.add(normalized);
                        durations.add(info.delayMs);
                    }

                    if ("restoreToBackgroundColor".equals(info.disposal)) {
                        masterG.setComposite(AlphaComposite.Clear);
                        masterG.fillRect(info.left, info.top, raw.getWidth(), raw.getHeight());
                    } else if ("restoreToPrevious".equals(info.disposal) && previousSnapshot != null) {
                        masterG.setComposite(AlphaComposite.Src);
                        masterG.drawImage(previousSnapshot, 0, 0, null);
                    }
                }
            } finally {
                masterG.dispose();
            }

            int[] durationArr = new int[durations.size()];
            for (int i = 0; i < durations.size(); i++) {
                durationArr[i] = durations.get(i);
            }
            float previewU = chooseElytraPreviewU(anyNativeElytra, totalSouth, totalNorth);
            return new DecodedFrames(outputFrames, durationArr, finalW, finalH, "GIF", anyCape, anyNativeElytra, previewU);
        } catch (Throwable t) {
            for (NativeImage img : outputFrames) {
                img.close();
            }
            if (t instanceof IOException ioe) {
                throw ioe;
            }
            throw new IOException("Failed to decode GIF: " + t.getMessage(), t);
        } finally {
            reader.dispose();
        }
    }

    private static NativeImage normalizeSingleFrame(NativeImage source, boolean autoPadLegacy) throws IOException {
        int w = source.getWidth();
        int h = source.getHeight();

        // Standard exact 2:1 Minecraft cape/elytra texture (e.g. 64x32, 128x64, 512x256, 1024x512, 2048x1024, 4096x2048)
        if (w == h * 2 && w >= 64) {
            if (w > MAX_FRAME_WIDTH || h > MAX_FRAME_HEIGHT) {
                throw new IOException("Texture too large: " + w + "x" + h + " (max " + MAX_FRAME_WIDTH + "x" + MAX_FRAME_HEIGHT + ")");
            }
            return copyNativeImage(source);
        }

        if (!autoPadLegacy) {
            throw new IOException("Expected 2:1 cape/elytra PNG (e.g. 64x32, 128x64), got " + w + "x" + h);
        }

        // Case A: Raw portrait cape front-face art (ratio around 10:16, e.g., 10x16, 20x32, 160x256, 320x512)
        float ratio = (float) w / (float) h;
        if (ratio >= 0.45F && ratio <= 0.80F) {
            int scale = Math.max(1, nextPowerOfTwo((int) Math.ceil(Math.max(w / 10.0, h / 16.0))));
            int targetW = Math.min(MAX_FRAME_WIDTH, 64 * scale);
            int targetH = targetW / 2;
            NativeImage canvas = new NativeImage(targetW, targetH, true);
            int s = targetW / 64;
            int frontW = 10 * s;
            int frontH = 16 * s;
            // Blit front face (1,1) and slightly darkened mirrored inner face (12,1)
            for (int dy = 0; dy < frontH; dy++) {
                int sy = Math.min(h - 1, (dy * h) / frontH);
                for (int dx = 0; dx < frontW; dx++) {
                    int sx = Math.min(w - 1, (dx * w) / frontW);
                    int argb = source.getPixel(sx, sy);
                    canvas.setPixel(s + dx, s + dy, argb);
                    canvas.setPixel(12 * s + (frontW - 1 - dx), s + dy, darkenArgb(argb, 0.78F));
                }
                int leftEdge = darkenArgb(source.getPixel(0, sy), 0.82F);
                int rightEdge = darkenArgb(source.getPixel(w - 1, sy), 0.82F);
                for (int ex = 0; ex < s; ex++) {
                    canvas.setPixel(ex, s + dy, leftEdge);
                    canvas.setPixel(11 * s + ex, s + dy, rightEdge);
                }
            }
            for (int dx = 0; dx < frontW; dx++) {
                int sx = Math.min(w - 1, (dx * w) / frontW);
                int top = darkenArgb(source.getPixel(sx, 0), 0.90F);
                int bot = darkenArgb(source.getPixel(sx, h - 1), 0.78F);
                for (int ey = 0; ey < s; ey++) {
                    canvas.setPixel(s + dx, ey, top);
                    canvas.setPixel(11 * s + dx, ey, bot);
                }
            }
            return canvas;
        }

        // Case B: Legacy / OptiFine cape sheet (e.g., 22x17, 46x22, 44x34, 92x44) — pad cleanly onto power-of-two 2:1 sheet
        int targetW = 64;
        int targetH = 32;
        while ((targetW < w || targetH < h) && targetW < MAX_FRAME_WIDTH) {
            targetW *= 2;
            targetH *= 2;
        }
        if (w > MAX_FRAME_WIDTH || h > MAX_FRAME_HEIGHT) {
            throw new IOException("Texture too large: " + w + "x" + h + " (max " + MAX_FRAME_WIDTH + "x" + MAX_FRAME_HEIGHT + ")");
        }
        NativeImage padded = new NativeImage(targetW, targetH, true);
        int copyW = Math.min(w, targetW);
        int copyH = Math.min(h, targetH);
        for (int y = 0; y < copyH; y++) {
            for (int x = 0; x < copyW; x++) {
                padded.setPixel(x, y, source.getPixel(x, y));
            }
        }
        return padded;
    }

    private record UvScan(boolean hasCape, boolean hasElytra, int elytraSouthPixels, int elytraNorthPixels) {
    }

    /**
     * Inspects a normalized {@code 2:1} Minecraft cape/elytra sheet to detect whether the
     * cape UV area ({@code 0..21, 0..16}) and the elytra wing UV area ({@code 22..45, 0..21})
     * contain visible pixels, and measures the south (+Z, {@code u=36..45}, official Mojang
     * outer wing) versus north (-Z, {@code u=24..33}, inner face) pixel counts.
     */
    private static UvScan inspectUvRegions(NativeImage frame) {
        int w = frame.getWidth();
        int h = frame.getHeight();
        if (w < 64 || w != h * 2) {
            return new UvScan(true, false, 0, 0);
        }
        float scale = w / 64.0F;
        int step = Math.max(1, (int) Math.floor(scale));

        int capePixels = countOpaquePixels(frame, 0, 0, Math.round(22 * scale), Math.round(17 * scale), step);
        int northPixels = countOpaquePixels(frame, Math.round(24 * scale), Math.round(2 * scale), Math.round(34 * scale), Math.round(22 * scale), step);
        int southPixels = countOpaquePixels(frame, Math.round(36 * scale), Math.round(2 * scale), Math.round(46 * scale), Math.round(22 * scale), step);
        int allElytraPixels = northPixels + southPixels;
        if (allElytraPixels == 0) {
            // Check bevel/edge strips (u=22..23, 34..35, top 24..43)
            allElytraPixels = countOpaquePixels(frame, Math.round(22 * scale), 0, Math.round(46 * scale), Math.round(22 * scale), step);
        }
        // Require a minimal cluster of visible pixels so stray 1-2px JPEG/edge bleed doesn't false-trigger
        boolean hasCape = capePixels >= 8;
        boolean hasElytra = allElytraPixels >= 8;
        return new UvScan(hasCape, hasElytra, southPixels, northPixels);
    }

    private static int countOpaquePixels(NativeImage frame, int x0, int y0, int x1, int y1, int step) {
        int w = frame.getWidth();
        int h = frame.getHeight();
        int cx0 = Math.max(0, x0);
        int cy0 = Math.max(0, y0);
        int cx1 = Math.min(w, x1);
        int cy1 = Math.min(h, y1);
        int count = 0;
        for (int y = cy0; y < cy1; y += step) {
            for (int x = cx0; x < cx1; x += step) {
                if (((frame.getPixel(x, y) >>> 24) & 0xFF) > 12) {
                    count++;
                }
            }
        }
        return count;
    }

    private static float chooseElytraPreviewU(boolean hasNativeElytra, long southPixels, long northPixels) {
        if (!hasNativeElytra) {
            // Auto-populated cape-only wings place the bright outer face on south (+Z, u=36)
            return 36.0F;
        }
        if (southPixels == 0 && northPixels > 0) {
            return 24.0F;
        }
        if (northPixels == 0 && southPixels > 0) {
            return 36.0F;
        }
        // When both faces exist, prefer official Mojang outer back wing (south / +Z at u=36)
        return southPixels >= northPixels ? 36.0F : 24.0F;
    }

    /**
     * Many cape-only PNGs only draw the cape UV region (0..21, 0..16) and leave the right-side
     * elytra wing UV area (22..45, 0..21) completely transparent. When that happens, this
     * populates the classic rounded Minecraft elytra wing silhouette from the cape front face
     * with the full-brightness outer wing on {@code u=36..45} (south / +Z, the visible side
     * behind the player) and a softly shaded inner lining on {@code u=24..33} (north / -Z).
     */
    private static void autoPopulateElytraUvIfEmpty(NativeImage frame) {
        int w = frame.getWidth();
        int h = frame.getHeight();
        if (w < 64 || w != h * 2) {
            return;
        }
        float scale = w / 64.0F;
        int ex0 = Math.round(22 * scale);
        int ex1 = Math.min(w, Math.round(46 * scale));
        int ey1 = Math.min(h, Math.round(22 * scale));

        int step = Math.max(1, (int) Math.floor(scale));
        for (int y = 0; y < ey1; y += step) {
            for (int x = ex0; x < ex1; x += step) {
                int alpha = (frame.getPixel(x, y) >>> 24) & 0xFF;
                if (alpha > 12) {
                    return; // Author already supplied custom elytra UVs — preserve untouched!
                }
            }
        }

        int fx0 = Math.round(1 * scale);
        int fy0 = Math.round(1 * scale);
        int fw = Math.max(1, Math.round(10 * scale));
        int fh = Math.max(1, Math.round(16 * scale));
        boolean capeHasPixels = false;
        for (int y = fy0; y < fy0 + fh && !capeHasPixels; y += step) {
            for (int x = fx0; x < fx0 + fw; x += step) {
                if (((frame.getPixel(x, y) >>> 24) & 0xFF) > 12) {
                    capeHasPixels = true;
                    break;
                }
            }
        }
        if (!capeHasPixels) {
            return;
        }

        int wingW = Math.max(1, Math.round(10 * scale));
        int wingH = Math.max(1, Math.round(20 * scale));
        // Official Mojang ElytraModel: u=36..45 is visible outward (+Z) wing face, u=24..33 is inner (-Z) lining
        int innerX = Math.round(24 * scale);
        int outerX = Math.round(36 * scale);
        int wingY = Math.round(2 * scale);

        for (int dy = 0; dy < wingH; dy++) {
            int maskV = Math.min(19, (dy * 20) / wingH);
            int sy = fy0 + Math.min(fh - 1, (dy * fh) / wingH);
            for (int dx = 0; dx < wingW; dx++) {
                int maskU = Math.min(9, (dx * 10) / wingW);
                if (!isInsideVanillaWingSilhouette(maskU, maskV)) {
                    continue;
                }
                int sx = fx0 + Math.min(fw - 1, (dx * fw) / wingW);
                int pixel = frame.getPixel(sx, sy);
                if (((pixel >>> 24) & 0xFF) <= 12) {
                    continue;
                }
                int txOuter = outerX + dx;
                int txInner = innerX + (wingW - 1 - dx);
                int ty = wingY + dy;
                if (txOuter < w && ty < h) {
                    frame.setPixel(txOuter, ty, pixel);
                }
                if (txInner < w && ty < h) {
                    frame.setPixel(txInner, ty, darkenArgb(pixel, 0.80F));
                }
            }
        }

        // Fill subtle side bevels (u=22..23 and u=34..35) and top cap (u=24..33, v=0..1)
        int edgeThick = Math.max(1, Math.round(2 * scale));
        int sideH = Math.max(1, Math.round(16 * scale));
        for (int dy = 0; dy < sideH; dy++) {
            int sy = fy0 + Math.min(fh - 1, (dy * fh) / sideH);
            int leftCol = darkenArgb(frame.getPixel(fx0, sy), 0.82F);
            int rightCol = darkenArgb(frame.getPixel(fx0 + fw - 1, sy), 0.82F);
            for (int ex = 0; ex < edgeThick; ex++) {
                int lx = Math.round(22 * scale) + ex;
                int rx = Math.round(34 * scale) + ex;
                int ty = wingY + dy;
                if (lx < w && ty < h) frame.setPixel(lx, ty, leftCol);
                if (rx < w && ty < h) frame.setPixel(rx, ty, rightCol);
            }
        }
        for (int dx = 0; dx < wingW; dx++) {
            int maskU = Math.min(9, (dx * 10) / wingW);
            if (maskU == 0 || maskU == 9) continue;
            int sx = fx0 + Math.min(fw - 1, (dx * fw) / wingW);
            int topCol = darkenArgb(frame.getPixel(sx, fy0), 0.92F);
            for (int ey = 0; ey < edgeThick; ey++) {
                int tx = innerX + dx;
                if (tx < w && ey < h) frame.setPixel(tx, ey, topCol);
            }
        }
    }

    private static boolean isInsideVanillaWingSilhouette(int u, int v) {
        if (v == 0 && (u == 0 || u == 9)) return false;
        if (v >= 16 && u <= v - 16) return false;
        if (v >= 17 && u >= 9 - (v - 17)) return false;
        if (v == 19 && (u < 4 || u > 6)) return false;
        return true;
    }

    private static void validateFrameBudget(int frameW, int frameH, int frameCount) throws IOException {
        if (frameW > MAX_FRAME_WIDTH || frameH > MAX_FRAME_HEIGHT) {
            throw new IOException("Frame exceeds max resolution (" + frameW + "x" + frameH + " > " + MAX_FRAME_WIDTH + "x" + MAX_FRAME_HEIGHT + ")");
        }
        if (frameCount > MAX_ANIMATION_FRAMES) {
            throw new IOException("Too many animation frames (" + frameCount + " > " + MAX_ANIMATION_FRAMES + ")");
        }
        long pixels = (long) frameW * (long) frameH * (long) frameCount;
        if (pixels > MAX_TOTAL_PIXELS) {
            throw new IOException("Animated texture exceeds safe VRAM budget (" + frameW + "x" + frameH + " x " + frameCount + " frames)");
        }
    }

    private static NativeImage copyNativeImage(NativeImage source) {
        NativeImage copy = new NativeImage(source.getWidth(), source.getHeight(), false);
        copy.copyFrom(source);
        return copy;
    }

    private static NativeImage bufferedToNative(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        NativeImage out = new NativeImage(w, h, false);
        int[] argbRow = new int[w];
        for (int y = 0; y < h; y++) {
            img.getRGB(0, y, w, 1, argbRow, 0, w);
            for (int x = 0; x < w; x++) {
                out.setPixel(x, y, argbRow[x]);
            }
        }
        return out;
    }

    private static BufferedImage deepCopy(BufferedImage src) {
        BufferedImage copy = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = copy.createGraphics();
        g.setComposite(AlphaComposite.Src);
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return copy;
    }

    private static int darkenArgb(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.min(255, Math.max(0, Math.round(((argb >>> 16) & 0xFF) * factor)));
        int g = Math.min(255, Math.max(0, Math.round(((argb >>> 8) & 0xFF) * factor)));
        int b = Math.min(255, Math.max(0, Math.round((argb & 0xFF) * factor)));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int nextPowerOfTwo(int v) {
        int n = 1;
        while (n < v && n < 64) {
            n <<= 1;
        }
        return n;
    }

    private record GifFrameInfo(int left, int top, int delayMs, String disposal) {
    }

    private static int @Nullable [] extractGifLogicalScreenSize(IIOMetadata streamMeta) {
        try {
            Node root = streamMeta.getAsTree(streamMeta.getNativeMetadataFormatName());
            NodeList children = root.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                Node child = children.item(i);
                if ("LogicalScreenDescriptor".equals(child.getNodeName())) {
                    NamedNodeMap attrs = child.getAttributes();
                    int w = Integer.parseInt(attrs.getNamedItem("logicalScreenWidth").getNodeValue());
                    int h = Integer.parseInt(attrs.getNamedItem("logicalScreenHeight").getNodeValue());
                    return new int[]{w, h};
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static GifFrameInfo extractGifFrameInfo(@Nullable IIOMetadata meta) {
        int left = 0;
        int top = 0;
        int delayMs = DEFAULT_FRAME_TIME_MS;
        String disposal = "none";
        if (meta == null) {
            return new GifFrameInfo(left, top, delayMs, disposal);
        }
        try {
            Node root = meta.getAsTree("javax_imageio_gif_image_1.0");
            NodeList children = root.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                Node child = children.item(i);
                String name = child.getNodeName();
                NamedNodeMap attrs = child.getAttributes();
                if ("ImageDescriptor".equals(name) && attrs != null) {
                    Node l = attrs.getNamedItem("imageLeftPosition");
                    Node t = attrs.getNamedItem("imageTopPosition");
                    if (l != null) left = Integer.parseInt(l.getNodeValue());
                    if (t != null) top = Integer.parseInt(t.getNodeValue());
                } else if ("GraphicControlExtension".equals(name) && attrs != null) {
                    Node d = attrs.getNamedItem("delayTime");
                    Node disp = attrs.getNamedItem("disposalMethod");
                    if (d != null) {
                        int cs = Integer.parseInt(d.getNodeValue());
                        // Browsers treat 0 or 1 centisecond GIF delays as 100ms
                        delayMs = cs <= 1 ? DEFAULT_FRAME_TIME_MS : Math.max(20, cs * 10);
                    }
                    if (disp != null) {
                        disposal = disp.getNodeValue();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return new GifFrameInfo(left, top, delayMs, disposal);
    }
}
