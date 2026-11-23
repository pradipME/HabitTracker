package com.habitflow.habitflow.service;

import com.habitflow.habitflow.config.AvatarProperties;
import com.habitflow.habitflow.exception.AvatarStorageException;
import com.habitflow.habitflow.exception.InvalidFileException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Validates and stores avatar bytes under a generated, never user-supplied filename. */
@Service
public class AvatarStorageService {

    public static final String AVATAR_URL = "/api/v1/users/me/avatar";

    /** Avatars never need more than a few thousand pixels per side. */
    private static final int MAX_IMAGE_DIMENSION = 4096;

    private static final Map<String, String> TYPES = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp"
    );

    private final Path storageRoot;
    private final long maxSizeBytes;

    public AvatarStorageService(AvatarProperties properties) {
        this.storageRoot = Path.of(properties.storageDir()).toAbsolutePath().normalize();
        this.maxSizeBytes = properties.maxSizeBytes();
        if (maxSizeBytes <= 0) {
            throw new IllegalStateException("app.avatar.max-size-bytes must be greater than zero.");
        }
    }

    public record StoredAvatar(String fileName, String contentType) {
    }

    public StoredAvatar store(UUID userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("Choose an image to upload.");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new InvalidFileException("Image must be " + (maxSizeBytes / 1024 / 1024) + " MB or smaller.");
        }

        String declaredType = file.getContentType() == null
                ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        String extension = TYPES.get(declaredType);
        if (extension == null) {
            throw new InvalidFileException("Only JPEG, PNG and WebP images are supported.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw new AvatarStorageException("Could not read the uploaded image.", exception);
        }
        if (!hasExpectedSignature(extension, bytes)) {
            throw new InvalidFileException("The file contents do not match a JPEG, PNG or WebP image.");
        }
        validateImageContents(extension, bytes);

        // The original filename is intentionally ignored: no traversal or overwrite is possible.
        String fileName = userId + "-" + UUID.randomUUID() + "." + extension;
        Path target = resolve(fileName);
        try {
            Files.createDirectories(storageRoot);
            Files.write(target, bytes,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        } catch (IOException exception) {
            throw new AvatarStorageException("Could not store the uploaded image.", exception);
        }
        return new StoredAvatar(fileName, declaredType);
    }

    public byte[] read(String fileName) {
        try {
            return Files.readAllBytes(resolve(fileName));
        } catch (IOException exception) {
            throw new AvatarStorageException("Could not read the stored image.", exception);
        }
    }

    public void delete(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(fileName));
        } catch (IOException exception) {
            // Best effort cleanup; the database record is the source of truth.
        }
    }

    private Path resolve(String fileName) {
        Path path = storageRoot.resolve(fileName).normalize();
        if (!path.startsWith(storageRoot)) {
            throw new InvalidFileException("Invalid image path.");
        }
        return path;
    }

    private boolean hasExpectedSignature(String extension, byte[] bytes) {
        return switch (extension) {
            case "jpg" -> bytes.length >= 3
                    && (bytes[0] & 0xFF) == 0xFF
                    && (bytes[1] & 0xFF) == 0xD8
                    && (bytes[2] & 0xFF) == 0xFF;
            case "png" -> bytes.length >= 8
                    && (bytes[0] & 0xFF) == 0x89
                    && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G'
                    && bytes[4] == 0x0D && bytes[5] == 0x0A && bytes[6] == 0x1A && bytes[7] == 0x0A;
            case "webp" -> bytes.length >= 12
                    && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
            default -> false;
        };
    }

    private void validateImageContents(String extension, byte[] bytes) {
        if ("webp".equals(extension)) {
            if (!hasValidWebpRiffSize(bytes)) {
                throw new InvalidFileException("The file contents do not match a JPEG, PNG or WebP image.");
            }
            return;
        }

        BufferedImage image;
        try (InputStream input = new ByteArrayInputStream(bytes)) {
            image = ImageIO.read(input);
        } catch (IOException | RuntimeException exception) {
            throw new InvalidFileException("The file contents do not match a JPEG, PNG or WebP image.");
        }
        if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
            throw new InvalidFileException("The file contents do not match a JPEG, PNG or WebP image.");
        }
        if (image.getWidth() > MAX_IMAGE_DIMENSION || image.getHeight() > MAX_IMAGE_DIMENSION) {
            throw new InvalidFileException("Image dimensions are too large.");
        }
    }

    /** RIFF stores the file length minus eight bytes as a little-endian 32-bit integer. */
    private boolean hasValidWebpRiffSize(byte[] bytes) {
        long declaredSize = (bytes[4] & 0xFFL)
                | ((bytes[5] & 0xFFL) << 8)
                | ((bytes[6] & 0xFFL) << 16)
                | ((bytes[7] & 0xFFL) << 24);
        return declaredSize == bytes.length - 8L;
    }
}
