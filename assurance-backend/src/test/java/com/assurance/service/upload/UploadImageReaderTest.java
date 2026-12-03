package com.assurance.service.upload;

import com.assurance.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.zip.CRC32;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UploadImageReaderTest {
    @Test
    void rejectsHugeDeclaredDimensionsBeforePixelDecoding() throws Exception {
        byte[] content = png(32, 32);
        ByteBuffer.wrap(content).putInt(16, 20_000).putInt(20, 20_000);
        CRC32 crc = new CRC32();
        crc.update(content, 12, 17);
        ByteBuffer.wrap(content).putInt(29, (int) crc.getValue());
        var file = new MockMultipartFile("file", "huge.png", "image/png", content);
        assertThatThrownBy(() -> UploadImageReader.readForResize(file, 32, 32, 1600, 800))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("Image trop grande");
    }

    @Test
    void detectsRealFormatInsteadOfTrustingTheMimeHeader() throws Exception {
        var file = new MockMultipartFile("file", "fake.jpg", "image/jpeg", png(32, 32));
        assertThatThrownBy(() -> UploadImageReader.inspect(file))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("ne correspond pas");
    }

    @Test
    void subsamplesBeforeAllocatingPixelsForBranding() throws Exception {
        var file = new MockMultipartFile("file", "large.png", "image/png", png(6000, 1000));
        BufferedImage decoded = UploadImageReader.readForResize(file, 32, 32, 1600, 800);
        assertThat(decoded.getWidth()).isLessThan(6000).isLessThanOrEqualTo(3200);
        assertThat(decoded.getHeight()).isLessThanOrEqualTo(1600);
    }

    private byte[] png(int width, int height) throws Exception {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        image.flush();
        return bytes.toByteArray();
    }
}
