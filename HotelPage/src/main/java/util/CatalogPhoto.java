package util;

import jakarta.servlet.http.Part;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;

public final class CatalogPhoto {
    private CatalogPhoto() {}

    public static byte[] readJpeg(Part file) throws IOException {
        if (file == null || file.getSize() == 0) {
            return null;
        }
        try (var input = file.getInputStream(); var image = ImageIO.createImageInputStream(input)) {
            var readers = ImageIO.getImageReaders(image);
            if (!readers.hasNext()) {
                throw new IOException("Unrecognized image format");
            }
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!"PNG".equalsIgnoreCase(format) && !"JPEG".equalsIgnoreCase(format)) {
                    throw new IOException("Unsupported image format");
                }
                reader.setInput(image, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > 24_000_000L) {
                    throw new IOException("Photo dimensions are too large");
                }
                var params = reader.getDefaultReadParam();
                int sample = Math.max(1, (int) Math.ceil(Math.max(width, height) / 1800.0));
                params.setSourceSubsampling(sample, sample, 0, 0);
                BufferedImage source = reader.read(0, params);
                double scale = Math.min(1.0, 1200.0 / Math.max(source.getWidth(), source.getHeight()));
                BufferedImage normalized = new BufferedImage(Math.max(1, (int) (source.getWidth() * scale)),
                        Math.max(1, (int) (source.getHeight() * scale)), BufferedImage.TYPE_INT_RGB);
                var graphics = normalized.createGraphics();
                try {
                    graphics.setColor(new Color(248, 243, 235));
                    graphics.fillRect(0, 0, normalized.getWidth(), normalized.getHeight());
                    graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    graphics.drawImage(source, 0, 0, normalized.getWidth(), normalized.getHeight(), null);
                } finally {
                    graphics.dispose();
                }
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                if (!ImageIO.write(normalized, "JPEG", bytes)) {
                    throw new IOException("Unable to encode the photo");
                }
                return bytes.toByteArray();
            } finally {
                reader.dispose();
            }
        }
    }
}
