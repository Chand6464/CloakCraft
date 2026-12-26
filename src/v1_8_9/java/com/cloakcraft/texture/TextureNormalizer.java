package com.cloakcraft.texture;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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
import java.io.ByteArrayOutputStream;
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
 * Decodes static PNGs, HD PNGs (up to 4K 4096x2048), vertical-strip animated PNGs
 * (with optional {@code .mcmeta}), and animated GIFs into 2:1 ARGB cape frames for 1.8.9.
 */
public final class TextureNormalizer {
    public static final int MAX_FRAME_WIDTH = 4096;
    public static final int MAX_FRAME_HEIGHT = 2048;
    public static final int MAX_ANIMATION_FRAMES = 240;
    private static final long MAX_TOTAL_PIXELS = 48000000L;
    private static final int DEFAULT_FRAME_TIME_MS = 100;

    private TextureNormalizer() {
    }

    public static boolean isSupportedExtension(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".png") || name.endsWith(".gif");
    }

    public static DecodedFrames decodeFile(Path path, boolean autoPadLegacy) throws IOException {
        String lower = path.getFileName().toString().toLowerCase(Locale.ROOT);
        byte[] bytes = Files.readAllBytes(path);
        if (bytes.length == 0) {
            throw new IOException("Image file is empty");
        }
        if (lower.endsWith(".gif") || looksLikeGif(bytes)) {
            return decodeGif(bytes, autoPadLegacy);
        }
        Path mcmetaPath = path.resolveSibling(path.getFileName().toString() + ".mcmeta");
        String mcmetaJson = Files.exists(mcmetaPath)
            ? new String(Files.readAllBytes(mcmetaPath), StandardCharsets.UTF_8)
            : null;
        return decodePng(bytes, mcmetaJson, DEFAULT_FRAME_TIME_MS, autoPadLegacy);
    }

    public static DecodedFrames decodeBundledStrip(InputStream stream, int defaultFrameTimeMs) throws IOException {
        byte[] bytes = readAll(stream);
        return decodePng(bytes, null, defaultFrameTimeMs, false);
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(8192);
        byte[] buf = new byte[8192];
        int read;
        while ((read = in.read(buf)) != -1) {
            out.write(buf, 0, read);
        }
        return out.toByteArray();
    }

    private static boolean looksLikeGif(byte[] bytes) {
        return bytes.length >= 6
            && bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F'
            && bytes[3] == '8' && (bytes[4] == '7' || bytes[4] == '9') && bytes[5] == 'a';
    }

    private static DecodedFrames decodePng(
        byte[] bytes,
        String mcmetaJson,
        int defaultFrameTimeMs,
        boolean autoPadLegacy
    ) throws IOException {
        BufferedImage source = ImageIO.read(new ByteArrayInputStream(bytes));
        if (source == null) {
            throw new IOException("Unsupported or unreadable PNG file");
        }
        int w = source.getWidth();
        int h = source.getHeight();
        if (w <= 0 || h <= 0) {
            throw new IOException("Invalid PNG dimensions: " + w + "x" + h);
        }

        boolean isStandardStrip = (w >= 16) && (w % 2 == 0) && (h > w / 2) && (h % (w / 2) == 0);
        if (isStandardStrip) {
            int frameH = w / 2;
            int rawFrameCount = h / frameH;
            validateFrameBudget(w, frameH, rawFrameCount);

            List<BufferedImage> rawFrames = new ArrayList<BufferedImage>(rawFrameCount);
            for (int f = 0; f < rawFrameCount; f++) {
                BufferedImage frame = toArgb(source.getSubimage(0, f * frameH, w, frameH));
                rawFrames.add(frame);
            }

            McmetaSequence seq = parseMcmeta(mcmetaJson, rawFrameCount, defaultFrameTimeMs);
            List<BufferedImage> outFrames = new ArrayList<BufferedImage>(seq.indices.length);
            for (int idx : seq.indices) {
                outFrames.add(copyArgb(rawFrames.get(idx)));
            }
            String fmt = outFrames.size() > 1 ? "PNG Strip" : "PNG";
            return new DecodedFrames(outFrames, seq.durationsMs, w, frameH, fmt);
        }

        BufferedImage normalized = normalizeSingleFrame(source, autoPadLegacy);
        List<BufferedImage> single = new ArrayList<BufferedImage>(1);
        single.add(normalized);
        return new DecodedFrames(
            single,
            new int[] { defaultFrameTimeMs },
            normalized.getWidth(),
            normalized.getHeight(),
            "PNG"
        );
    }

    private static DecodedFrames decodeGif(byte[] bytes, boolean autoPadLegacy) throws IOException {
        Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");
        if (!readers.hasNext()) {
            throw new IOException("No Java GIF ImageReader available in runtime");
        }
        ImageReader reader = readers.next();
        try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (stream == null) {
                throw new IOException("Unable to open GIF stream");
            }
            reader.setInput(stream, false);

            int rawCount = reader.getNumImages(true);
            if (rawCount <= 0) {
                throw new IOException("GIF contains no frames");
            }
            int frameCount = Math.min(rawCount, MAX_ANIMATION_FRAMES);

            int canvasW = reader.getWidth(0);
            int canvasH = reader.getHeight(0);
            IIOMetadata streamMeta = reader.getStreamMetadata();
            if (streamMeta != null) {
                int[] lsd = readGifScreenSize(streamMeta);
                if (lsd != null) {
                    canvasW = Math.max(canvasW, lsd[0]);
                    canvasH = Math.max(canvasH, lsd[1]);
                }
            }
            validateFrameBudget(Math.max(64, canvasW), Math.max(32, canvasH), frameCount);

            BufferedImage master = new BufferedImage(canvasW, canvasH, BufferedImage.TYPE_INT_ARGB);
            Graphics2D masterG = master.createGraphics();
            masterG.setBackground(new Color(0, 0, 0, 0));

            List<BufferedImage> frames = new ArrayList<BufferedImage>(frameCount);
            int[] durations = new int[frameCount];
            BufferedImage previousSnapshot = null;

            try {
                for (int i = 0; i < frameCount; i++) {
                    BufferedImage raw = reader.read(i);
                    GifFrameMeta meta = readGifFrameMeta(reader.getImageMetadata(i));
                    durations[i] = meta.delayMs;

                    if ("restoreToPrevious".equals(meta.disposalMethod)) {
                        previousSnapshot = copyArgb(master);
                    }

                    masterG.setComposite(AlphaComposite.SrcOver);
                    masterG.drawImage(raw, meta.x, meta.y, null);

                    frames.add(normalizeSingleFrame(master, autoPadLegacy));

                    if ("restoreToBackgroundColor".equals(meta.disposalMethod)) {
                        masterG.setComposite(AlphaComposite.Clear);
                        masterG.fillRect(meta.x, meta.y, raw.getWidth(), raw.getHeight());
                    } else if ("restoreToPrevious".equals(meta.disposalMethod) && previousSnapshot != null) {
                        masterG.setComposite(AlphaComposite.Src);
                        masterG.drawImage(previousSnapshot, 0, 0, null);
                    }
                }
            } finally {
                masterG.dispose();
            }

            if (frames.isEmpty()) {
                throw new IOException("GIF decoding produced 0 frames");
            }
            return new DecodedFrames(
                frames,
                durations,
                frames.get(0).getWidth(),
                frames.get(0).getHeight(),
                frames.size() > 1 ? "GIF" : "GIF (1f)"
            );
        } finally {
            reader.dispose();
        }
    }

    private static BufferedImage normalizeSingleFrame(BufferedImage src, boolean autoPadLegacy) throws IOException {
        int w = src.getWidth();
        int h = src.getHeight();

        // Standard 2:1 cape sheet (64x32, 128x64, ..., 4096x2048)
        if (w >= 64 && w <= MAX_FRAME_WIDTH && w == h * 2) {
            return copyArgb(src);
        }

        if (!autoPadLegacy) {
            if (w > MAX_FRAME_WIDTH || h > MAX_FRAME_HEIGHT) {
                throw new IOException("Image exceeds 4K cape limit (" + w + "x" + h + ")");
            }
            throw new IOException("Expected 2:1 cape texture (e.g. 64x32, 128x64), got " + w + "x" + h);
        }

        // Raw 10:16 back face -> place cleanly at vanilla UV (1,1) inside scaled 64:32 sheet
        if (w * 16 == h * 10) {
            int unitW = Math.max(10, w);
            int scale = Math.max(1, (int) Math.ceil(unitW / 10.0));
            int outW = Math.min(MAX_FRAME_WIDTH, 64 * scale);
            int outH = outW / 2;
            BufferedImage canvas = new BufferedImage(outW, outH, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = canvas.createGraphics();
            g.drawImage(src, scale, scale, 10 * scale, 16 * scale, null);
            g.dispose();
            return canvas;
        }

        // Standard Mojang/OptiFine 22x17 or 46x22 or smaller top-left-aligned sheet
        if (w <= 64 && h <= 32) {
            BufferedImage canvas = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = canvas.createGraphics();
            g.drawImage(src, 0, 0, null);
            g.dispose();
            return canvas;
        }

        // Arbitrary HD image -> pad or fit cleanly into 2:1 canvas up to 4K
        int targetW = w <= MAX_FRAME_WIDTH ? Math.max(64, ((w + 63) / 64) * 64) : MAX_FRAME_WIDTH;
        int targetH = targetW / 2;
        if (h > targetH && w < h * 2) {
            int neededW = Math.min(MAX_FRAME_WIDTH, h * 2);
            targetW = Math.max(64, ((neededW + 63) / 64) * 64);
            targetH = targetW / 2;
        }
        BufferedImage canvas = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        int drawW = Math.min(w, targetW);
        int drawH = Math.min(h, targetH);
        g.drawImage(src, 0, 0, drawW, drawH, 0, 0, drawW, drawH, null);
        g.dispose();
        return canvas;
    }

    private static BufferedImage toArgb(BufferedImage src) {
        if (src.getType() == BufferedImage.TYPE_INT_ARGB && src.getRaster().getParent() == null) {
            return src;
        }
        return copyArgb(src);
    }

    private static BufferedImage copyArgb(BufferedImage src) {
        BufferedImage copy = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = copy.createGraphics();
        g.setComposite(AlphaComposite.Src);
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return copy;
    }

    private static void validateFrameBudget(int frameW, int frameH, int frameCount) throws IOException {
        if (frameW > MAX_FRAME_WIDTH || frameH > MAX_FRAME_HEIGHT) {
            throw new IOException("Frame dimensions " + frameW + "x" + frameH + " exceed 4096x2048 max");
        }
        if (frameCount > MAX_ANIMATION_FRAMES) {
            throw new IOException("Animation has " + frameCount + " frames (max " + MAX_ANIMATION_FRAMES + ")");
        }
        long pixels = (long) frameW * (long) frameH * (long) frameCount;
        if (pixels > MAX_TOTAL_PIXELS) {
            throw new IOException("Animated texture pixel budget exceeded (" + pixels + " pixels)");
        }
    }

    private static McmetaSequence parseMcmeta(String json, int rawCount, int defaultFrameTimeMs) {
        int[] defaultIndices = new int[rawCount];
        int[] defaultDurations = new int[rawCount];
        for (int i = 0; i < rawCount; i++) {
            defaultIndices[i] = i;
            defaultDurations[i] = Math.max(20, defaultFrameTimeMs);
        }
        if (json == null || json.trim().isEmpty()) {
            return new McmetaSequence(defaultIndices, defaultDurations);
        }
        try {
            JsonObject root = new JsonParser().parse(json).getAsJsonObject();
            if (!root.has("animation") || !root.get("animation").isJsonObject()) {
                return new McmetaSequence(defaultIndices, defaultDurations);
            }
            JsonObject anim = root.getAsJsonObject("animation");
            int frametimeTicks = anim.has("frametime") ? Math.max(1, anim.get("frametime").getAsInt()) : 2;
            int baseMs = frametimeTicks * 50;

            if (!anim.has("frames") || !anim.get("frames").isJsonArray()) {
                Arrays.fill(defaultDurations, baseMs);
                return new McmetaSequence(defaultIndices, defaultDurations);
            }

            JsonArray arr = anim.getAsJsonArray("frames");
            List<Integer> idxList = new ArrayList<Integer>(arr.size());
            List<Integer> durList = new ArrayList<Integer>(arr.size());
            for (JsonElement el : arr) {
                if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
                    int idx = el.getAsInt();
                    if (idx >= 0 && idx < rawCount) {
                        idxList.add(idx);
                        durList.add(baseMs);
                    }
                } else if (el.isJsonObject()) {
                    JsonObject obj = el.getAsJsonObject();
                    int idx = obj.has("index") ? obj.get("index").getAsInt() : 0;
                    int timeTicks = obj.has("time") ? Math.max(1, obj.get("time").getAsInt()) : frametimeTicks;
                    if (idx >= 0 && idx < rawCount) {
                        idxList.add(idx);
                        durList.add(timeTicks * 50);
                    }
                }
            }
            if (idxList.isEmpty()) {
                Arrays.fill(defaultDurations, baseMs);
                return new McmetaSequence(defaultIndices, defaultDurations);
            }
            int[] outIdx = new int[idxList.size()];
            int[] outDur = new int[durList.size()];
            for (int i = 0; i < idxList.size(); i++) {
                outIdx[i] = idxList.get(i);
                outDur[i] = durList.get(i);
            }
            return new McmetaSequence(outIdx, outDur);
        } catch (Exception ignored) {
            return new McmetaSequence(defaultIndices, defaultDurations);
        }
    }

    private static int[] readGifScreenSize(IIOMetadata meta) {
        try {
            Node root = meta.getAsTree("javax_imageio_gif_stream_1.0");
            NodeList children = root.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                Node node = children.item(i);
                if ("LogicalScreenDescriptor".equals(node.getNodeName())) {
                    NamedNodeMap attrs = node.getAttributes();
                    int w = Integer.parseInt(attrs.getNamedItem("logicalScreenWidth").getNodeValue());
                    int h = Integer.parseInt(attrs.getNamedItem("logicalScreenHeight").getNodeValue());
                    return new int[] { w, h };
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static GifFrameMeta readGifFrameMeta(IIOMetadata meta) {
        int x = 0;
        int y = 0;
        int delayMs = DEFAULT_FRAME_TIME_MS;
        String disposal = "none";
        if (meta == null) {
            return new GifFrameMeta(x, y, delayMs, disposal);
        }
        try {
            Node root = meta.getAsTree("javax_imageio_gif_image_1.0");
            NodeList children = root.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                Node node = children.item(i);
                if ("ImageDescriptor".equals(node.getNodeName())) {
                    NamedNodeMap attrs = node.getAttributes();
                    x = Integer.parseInt(attrs.getNamedItem("imageLeftPosition").getNodeValue());
                    y = Integer.parseInt(attrs.getNamedItem("imageTopPosition").getNodeValue());
                } else if ("GraphicControlExtension".equals(node.getNodeName())) {
                    NamedNodeMap attrs = node.getAttributes();
                    Node delayAttr = attrs.getNamedItem("delayTime");
                    if (delayAttr != null) {
                        int hundredths = Integer.parseInt(delayAttr.getNodeValue());
                        delayMs = hundredths > 0 ? Math.max(20, hundredths * 10) : DEFAULT_FRAME_TIME_MS;
                    }
                    Node dispAttr = attrs.getNamedItem("disposalMethod");
                    if (dispAttr != null) {
                        disposal = dispAttr.getNodeValue();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return new GifFrameMeta(x, y, delayMs, disposal);
    }

    private static final class McmetaSequence {
        final int[] indices;
        final int[] durationsMs;

        McmetaSequence(int[] indices, int[] durationsMs) {
            this.indices = indices;
            this.durationsMs = durationsMs;
        }
    }

    private static final class GifFrameMeta {
        final int x;
        final int y;
        final int delayMs;
        final String disposalMethod;

        GifFrameMeta(int x, int y, int delayMs, String disposalMethod) {
            this.x = x;
            this.y = y;
            this.delayMs = delayMs;
            this.disposalMethod = disposalMethod;
        }
    }
}
