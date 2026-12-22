package com.carmart.media;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** Validates uploads and produces the two JPEG renditions we serve (card thumb, gallery large). */
@Service
public class ImageService {
    public static final int THUMB_WIDTH = 640;
    public static final int LARGE_WIDTH = 1600;
    private static final int MAX_PIXELS = 40_000_000; // decompression-bomb guard

    public record Renditions(byte[] thumb, byte[] large) {}

    public Renditions process(byte[] upload) {
        if (!looksLikeImage(upload)) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only JPEG or PNG images are accepted");
        }
        BufferedImage src = decode(upload);
        return new Renditions(toJpeg(scale(src, THUMB_WIDTH), 0.8f), toJpeg(scale(src, LARGE_WIDTH), 0.85f));
    }

    public Renditions process(BufferedImage src) {
        return new Renditions(toJpeg(scale(src, THUMB_WIDTH), 0.8f), toJpeg(scale(src, LARGE_WIDTH), 0.85f));
    }

    /** Magic-byte sniffing: the extension and Content-Type header are client-controlled. */
    static boolean looksLikeImage(byte[] b) {
        if (b == null || b.length < 12) return false;
        boolean jpeg = (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
        boolean png = (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
        return jpeg || png;
    }

    private static BufferedImage decode(byte[] bytes) {
        try (var in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw unreadable();
            var reader = readers.next();
            try {
                reader.setInput(in, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Image dimensions are too large");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw unreadable();
        }
    }

    private static ResponseStatusException unreadable() {
        return new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "The image could not be read");
    }

    static BufferedImage scale(BufferedImage src, int maxWidth) {
        int w = Math.min(maxWidth, src.getWidth());
        int h = Math.max(1, (int) Math.round(src.getHeight() * (w / (double) src.getWidth())));
        var out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setColor(Color.WHITE); // flatten PNG transparency
        g.fillRect(0, 0, w, h);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    private static byte[] toJpeg(BufferedImage img, float quality) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        var bytes = new ByteArrayOutputStream();
        try (var out = new MemoryCacheImageOutputStream(bytes)) {
            writer.setOutput(out);
            ImageWriteParam p = writer.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(quality);
            writer.write(null, new IIOImage(img, null, null), p);
        } catch (IOException e) {
            throw new IllegalStateException("JPEG encoding failed", e);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }
}
