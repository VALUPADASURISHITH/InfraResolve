package com.infraresolve.service;

import com.infraresolve.exception.BadRequestException;
import com.infraresolve.exception.FileStorageException;
import com.infraresolve.exception.ResourceNotFoundException;
import com.infraresolve.exception.UnsupportedMediaTypeException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileStorageService {

    public static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024;
    public static final int MAX_WIDTH = 4096;
    public static final int MAX_HEIGHT = 4096;
    public static final long MAX_TOTAL_PIXELS = 12_000_000L;

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);
    private static final String BEFORE_SUBDIR = "complaints/before";
    private static final String AFTER_SUBDIR = "complaints/after";

    private final Path uploadRoot;

    public FileStorageService(@Value("${app.upload.dir:uploads}") String uploadDir) {
        if (uploadDir == null || uploadDir.trim().isEmpty()) {
            throw new IllegalStateException("Upload directory configuration must not be empty");
        }
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public String storeBeforePhoto(MultipartFile photo) {
        return storePhoto(photo, BEFORE_SUBDIR);
    }

    public String storeAfterPhoto(MultipartFile photo) {
        return storePhoto(photo, AFTER_SUBDIR);
    }

    private String storePhoto(MultipartFile photo, String subdir) {
        if (photo == null || photo.isEmpty()) {
            throw new BadRequestException("Complaint photo is required");
        }
        if (photo.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new MaxUploadSizeExceededException(MAX_FILE_SIZE_BYTES);
        }

        ValidatedImage validated = validateAndReencode(photo);
        String filename = UUID.randomUUID() + validated.extension();
        return writeBytesToDir(validated.bytes(), filename, subdir);
    }

    String writeBytesToBeforeDir(byte[] bytes, String filename) {
        return writeBytesToDir(bytes, filename, BEFORE_SUBDIR);
    }

    String writeBytesToDir(byte[] bytes, String filename, String subdir) {
        String relativePath = subdir + "/" + filename;

        try {
            Path targetDir = uploadRoot.resolve(subdir).normalize();
            if (!targetDir.startsWith(uploadRoot)) {
                throw new BadRequestException("Invalid storage path");
            }
            Files.createDirectories(targetDir);

            Path realRoot = uploadRoot.toRealPath();
            Path realDir = targetDir.toRealPath();
            if (!realDir.startsWith(realRoot)) {
                throw new BadRequestException("Invalid storage directory");
            }

            Path targetFile = realDir.resolve(filename).normalize();
            if (!targetFile.startsWith(realDir)) {
                throw new BadRequestException("Invalid target filename");
            }

            try {
                Files.write(targetFile, bytes, StandardOpenOption.CREATE_NEW);
            } catch (FileAlreadyExistsException existsEx) {
                throw existsEx;
            } catch (IOException writeEx) {
                try {
                    Files.deleteIfExists(targetFile);
                } catch (IOException cleanupEx) {
                    log.warn("Failed to delete partial photo after write failure: {}", cleanupEx.getMessage());
                }
                throw writeEx;
            }
            return relativePath;
        } catch (BadRequestException | UnsupportedMediaTypeException | MaxUploadSizeExceededException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new FileStorageException("Could not store uploaded photo", ex);
        }
    }

    public StoredPhoto loadPhoto(String relativePath) {
        Path resolved = resolveSafeRelativePath(relativePath);
        if (!Files.exists(resolved)) {
            throw new ResourceNotFoundException("Photo not found");
        }

        try {
            Path realRoot = uploadRoot.toRealPath();
            Path realFile = resolved.toRealPath();
            if (!realFile.startsWith(realRoot) || !Files.isRegularFile(realFile)) {
                throw new ResourceNotFoundException("Photo not found");
            }

            String filename = realFile.getFileName().toString();
            MediaType mediaType = resolveMediaType(filename);
            Resource resource = new PathResource(realFile);
            return new StoredPhoto(resource, mediaType, filename);
        } catch (ResourceNotFoundException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new FileStorageException("Could not read stored photo", ex);
        }
    }

    public void deletePhoto(String relativePath) {
        if (relativePath == null || relativePath.trim().isEmpty()) {
            return;
        }
        try {
            Path resolved = resolveSafeRelativePath(relativePath);
            if (!Files.exists(resolved)) {
                return;
            }
            Path realRoot = uploadRoot.toRealPath();
            Path realFile = resolved.toRealPath();
            if (realFile.startsWith(realRoot) && Files.isRegularFile(realFile)) {
                Files.deleteIfExists(realFile);
            }
        } catch (Exception ex) {
            log.warn("Failed to clean up temporary uploaded photo: {}", ex.getMessage());
        }
    }

    private Path resolveSafeRelativePath(String relativePath) {
        if (relativePath == null || relativePath.trim().isEmpty()) {
            throw new BadRequestException("Invalid photo path");
        }
        String trimmed = relativePath.trim();
        if (trimmed.startsWith("/") || trimmed.startsWith("\\")) {
            throw new BadRequestException("Absolute photo paths are not allowed");
        }
        Path candidate = Paths.get(trimmed);
        if (candidate.isAbsolute()) {
            throw new BadRequestException("Absolute photo paths are not allowed");
        }
        Path resolved = uploadRoot.resolve(candidate).normalize();
        if (!resolved.startsWith(uploadRoot)) {
            throw new BadRequestException("Invalid photo path traversal");
        }
        return resolved;
    }

    private ValidatedImage validateAndReencode(MultipartFile photo) {
        try (InputStream rawStream = photo.getInputStream();
             ImageInputStream iis = ImageIO.createImageInputStream(rawStream)) {

            if (iis == null) {
                throw new UnsupportedMediaTypeException("Unsupported or invalid image format");
            }

            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                throw new UnsupportedMediaTypeException("Unsupported or invalid image format");
            }

            ImageReader reader = readers.next();
            try {
                String detectedFormat = reader.getFormatName().toLowerCase(Locale.ROOT);
                String outputFormat;
                String extension;
                if ("jpeg".equals(detectedFormat) || "jpg".equals(detectedFormat)) {
                    outputFormat = "jpg";
                    extension = ".jpg";
                } else if ("png".equals(detectedFormat)) {
                    outputFormat = "png";
                    extension = ".png";
                } else {
                    throw new UnsupportedMediaTypeException("Only JPEG and PNG images are supported");
                }

                reader.setInput(iis, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > MAX_WIDTH || height > MAX_HEIGHT) {
                    throw new BadRequestException("Image dimensions must be between 1x1 and 4096x4096 pixels");
                }
                long totalPixels = (long) width * height;
                if (totalPixels > MAX_TOTAL_PIXELS) {
                    throw new BadRequestException("Image exceeds maximum allowed pixel count of 12,000,000");
                }

                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw new BadRequestException("Corrupted image file");
                }

                BufferedImage imageToWrite = decoded;
                if ("jpg".equals(outputFormat) && decoded.getColorModel().hasAlpha()) {
                    BufferedImage rgbImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = rgbImage.createGraphics();
                    try {
                        g.setColor(Color.WHITE);
                        g.fillRect(0, 0, width, height);
                        g.drawImage(decoded, 0, 0, null);
                    } finally {
                        g.dispose();
                    }
                    imageToWrite = rgbImage;
                }

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                boolean written = ImageIO.write(imageToWrite, outputFormat, baos);
                if (!written) {
                    throw new BadRequestException("Could not process image file");
                }

                byte[] reencodedBytes = baos.toByteArray();
                if (reencodedBytes.length == 0) {
                    throw new BadRequestException("Processed image is empty");
                }
                if (reencodedBytes.length > MAX_FILE_SIZE_BYTES) {
                    throw new MaxUploadSizeExceededException(MAX_FILE_SIZE_BYTES);
                }

                return new ValidatedImage(reencodedBytes, extension);
            } finally {
                reader.dispose();
            }
        } catch (BadRequestException | UnsupportedMediaTypeException | MaxUploadSizeExceededException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BadRequestException("Invalid or corrupted image file");
        }
    }

    private MediaType resolveMediaType(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return MediaType.IMAGE_JPEG;
        }
        if (lower.endsWith(".png")) {
            return MediaType.IMAGE_PNG;
        }
        throw new UnsupportedMediaTypeException("Unsupported stored image format");
    }

    private record ValidatedImage(byte[] bytes, String extension) {}

    public record StoredPhoto(Resource resource, MediaType mediaType, String filename) {}
}
