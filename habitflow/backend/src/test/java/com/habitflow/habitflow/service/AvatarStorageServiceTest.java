package com.habitflow.habitflow.service;

import com.habitflow.habitflow.config.AvatarProperties;
import com.habitflow.habitflow.exception.InvalidFileException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AvatarStorageServiceTest {

    /** A real 1x1 PNG so ImageIO can decode it. */
    private static final byte[] PNG_BYTES = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR4XmP4z8DwHwAFAAH/NQZ7kgAAAABJRU5ErkJggg==");

    @TempDir
    private Path storageDir;

    private AvatarStorageService storage;

    @BeforeEach
    void setUp() {
        storage = new AvatarStorageService(new AvatarProperties(storageDir.toString(), 2_097_152L));
    }

    @Test
    void storesDecodablePngWithGeneratedFileName() {
        AvatarStorageService.StoredAvatar stored = storage.store(UUID.randomUUID(),
                new MockMultipartFile("file", "../../evil.png", "image/png", PNG_BYTES));

        assertThat(stored.fileName()).endsWith(".png").doesNotContain("..").doesNotContain("/");
        assertThat(stored.contentType()).isEqualTo("image/png");
        assertThat(storageDir.resolve(stored.fileName())).exists();
        assertThat(storage.read(stored.fileName())).isEqualTo(PNG_BYTES);
    }

    @Test
    void rejectsPngThatIsOnlyASignature() {
        byte[] truncated = Arrays.copyOf(PNG_BYTES, 12);

        assertThatThrownBy(() -> storage.store(UUID.randomUUID(),
                new MockMultipartFile("file", "broken.png", "image/png", truncated)))
                .isInstanceOf(InvalidFileException.class)
                .hasMessageContaining("do not match");
    }

    @Test
    void rejectsWebpWithMismatchedRiffSize() {
        byte[] broken = webpBytes(99L);

        assertThatThrownBy(() -> storage.store(UUID.randomUUID(),
                new MockMultipartFile("file", "broken.webp", "image/webp", broken)))
                .isInstanceOf(InvalidFileException.class);
    }

    @Test
    void acceptsWebpWithConsistentRiffSize() {
        byte[] valid = webpBytes(8L);

        AvatarStorageService.StoredAvatar stored = storage.store(UUID.randomUUID(),
                new MockMultipartFile("file", "avatar.webp", "image/webp", valid));

        assertThat(stored.fileName()).endsWith(".webp");
        assertThat(storage.read(stored.fileName())).isEqualTo(valid);
    }

    /** RIFF header (12 bytes) plus a minimal chunk header and padding. */
    private byte[] webpBytes(long declaredSize) {
        byte[] bytes = new byte[16];
        bytes[0] = 'R';
        bytes[1] = 'I';
        bytes[2] = 'F';
        bytes[3] = 'F';
        bytes[4] = (byte) declaredSize;
        bytes[5] = (byte) (declaredSize >> 8);
        bytes[6] = (byte) (declaredSize >> 16);
        bytes[7] = (byte) (declaredSize >> 24);
        bytes[8] = 'W';
        bytes[9] = 'E';
        bytes[10] = 'B';
        bytes[11] = 'P';
        bytes[12] = 'V';
        bytes[13] = 'P';
        bytes[14] = '8';
        bytes[15] = ' ';
        return bytes;
    }
}
