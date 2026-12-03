package com.assurance.service.upload;

import com.assurance.exception.BadRequestException;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Locale;

public final class UploadImageReader {
    public static final long MAX_PIXELS = 40_000_000L;
    private static final int MAX_DIMENSION = 16_000;

    private UploadImageReader() {
    }

    public static Dimensions inspect(MultipartFile file) {
        try (var raw = file.getInputStream(); ImageInputStream input = ImageIO.createImageInputStream(raw)) {
            ImageReader reader = reader(input);
            try {
                return dimensions(reader, file.getContentType());
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException error) {
            throw new BadRequestException("Image illisible ou invalide");
        }
    }

    public static BufferedImage readForResize(MultipartFile file, int minWidth, int minHeight, int targetWidth, int targetHeight) {
        try (var raw = file.getInputStream(); ImageInputStream input = ImageIO.createImageInputStream(raw)) {
            ImageReader reader = reader(input);
            try {
                Dimensions dimensions = dimensions(reader, file.getContentType());
                if (dimensions.width() < minWidth || dimensions.height() < minHeight) {
                    throw new BadRequestException("Le fichier image est trop petit");
                }
                int sampling = Math.max(1, (int) Math.floor(Math.max(
                        (double) dimensions.width() / targetWidth, (double) dimensions.height() / targetHeight)));
                var parameters = reader.getDefaultReadParam();
                parameters.setSourceSubsampling(sampling, sampling, 0, 0);
                BufferedImage decoded = reader.read(0, parameters);
                if (decoded == null) throw new BadRequestException("Image illisible");
                return decoded;
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException error) {
            throw new BadRequestException("Image illisible ou invalide");
        }
    }

    private static ImageReader reader(ImageInputStream input) throws IOException {
        if (input == null) throw new BadRequestException("Image illisible");
        var readers = ImageIO.getImageReaders(input);
        if (!readers.hasNext()) throw new BadRequestException("Formats image acceptes : PNG et JPEG");
        ImageReader reader = readers.next();
        reader.setInput(input, true, true);
        return reader;
    }

    private static Dimensions dimensions(ImageReader reader, String contentType) throws IOException {
        String format = reader.getFormatName().toLowerCase(Locale.ROOT);
        if (!("png".equals(format) && "image/png".equals(contentType))
                && !("jpeg".equals(format) && "image/jpeg".equals(contentType))) {
            throw new BadRequestException("Le contenu de l'image ne correspond pas au format PNG ou JPEG annonce");
        }
        int width = reader.getWidth(0);
        int height = reader.getHeight(0);
        if (width <= 0 || height <= 0 || width > MAX_DIMENSION || height > MAX_DIMENSION
                || (long) width * height > MAX_PIXELS) {
            throw new BadRequestException("Image trop grande : 16 000 pixels par dimension et 40 megapixels maximum");
        }
        return new Dimensions(width, height);
    }

    public record Dimensions(int width, int height) {
        public long pixels() {
            return (long) width * height;
        }
    }
}
