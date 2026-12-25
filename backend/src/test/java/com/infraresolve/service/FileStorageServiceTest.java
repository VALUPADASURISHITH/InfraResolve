package com.infraresolve.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.infraresolve.exception.BadRequestException;
import com.infraresolve.exception.FileStorageException;
import com.infraresolve.exception.ResourceNotFoundException;
import com.infraresolve.exception.UnsupportedMediaTypeException;
import com.infraresolve.service.FileStorageService.StoredPhoto;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    private byte[] createImageBytes(String format, int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(Color.BLUE);
            g.fillRect(0, 0, width, height);
        } finally {
            g.dispose();
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, format, baos);
        return baos.toByteArray();
    }

    @Test
    void shouldStoreAndLoadValidJpegAndPngWithUuidRelativePath() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());

        MockMultipartFile jpeg = new MockMultipartFile(
                "photo", "../../evil-name.jpg", "image/jpeg", createImageBytes("jpg", 20, 20));
        String jpegRel = service.storeBeforePhoto(jpeg);

        assertThat(jpegRel).startsWith("complaints/before/").endsWith(".jpg");
        assertThat(jpegRel).doesNotContain("evil-name");
        assertThat(Files.exists(tempDir.resolve(jpegRel))).isTrue();

        StoredPhoto loadedJpeg = service.loadPhoto(jpegRel);
        assertThat(loadedJpeg.mediaType().toString()).isEqualTo("image/jpeg");
        assertThat(loadedJpeg.resource().contentLength()).isGreaterThan(0);

        MockMultipartFile png = new MockMultipartFile(
                "photo", "sample.png", "image/png", createImageBytes("png", 16, 16));
        String pngRel = service.storeBeforePhoto(png);

        assertThat(pngRel).startsWith("complaints/before/").endsWith(".png");
        StoredPhoto loadedPng = service.loadPhoto(pngRel);
        assertThat(loadedPng.mediaType().toString()).isEqualTo("image/png");

        MockMultipartFile afterJpeg = new MockMultipartFile(
                "photo", "repaired.jpg", "image/jpeg", createImageBytes("jpg", 14, 14));
        String afterJpegRel = service.storeAfterPhoto(afterJpeg);
        assertThat(afterJpegRel).startsWith("complaints/after/").endsWith(".jpg");
        assertThat(Files.exists(tempDir.resolve(afterJpegRel))).isTrue();
        assertThat(service.loadPhoto(afterJpegRel).mediaType().toString()).isEqualTo("image/jpeg");

        MockMultipartFile afterPng = new MockMultipartFile(
                "photo", "repaired.png", "image/png", createImageBytes("png", 14, 14));
        String afterPngRel = service.storeAfterPhoto(afterPng);
        assertThat(afterPngRel).startsWith("complaints/after/").endsWith(".png");
        assertThat(service.loadPhoto(afterPngRel).mediaType().toString()).isEqualTo("image/png");
    }

    @Test
    void shouldRejectEmptyOversizedFakeCorruptedAndUnsupportedFiles() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());

        MockMultipartFile empty = new MockMultipartFile("photo", "empty.jpg", "image/jpeg", new byte[0]);
        assertThatThrownBy(() -> service.storeBeforePhoto(empty))
                .isInstanceOf(BadRequestException.class);

        byte[] oversized = new byte[(5 * 1024 * 1024) + 1];
        MockMultipartFile tooBig = new MockMultipartFile("photo", "big.jpg", "image/jpeg", oversized);
        assertThatThrownBy(() -> service.storeBeforePhoto(tooBig))
                .isInstanceOf(MaxUploadSizeExceededException.class);

        MockMultipartFile fakeJpg = new MockMultipartFile(
                "photo", "fake.jpg", "image/jpeg", "hello this is plain text".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> service.storeBeforePhoto(fakeJpg))
                .isInstanceOf(UnsupportedMediaTypeException.class);

        MockMultipartFile fakePngHtml = new MockMultipartFile(
                "photo", "fake.png", "image/png", "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> service.storeBeforePhoto(fakePngHtml))
                .isInstanceOf(UnsupportedMediaTypeException.class);

        MockMultipartFile gif = new MockMultipartFile(
                "photo", "anim.gif", "image/gif", createImageBytes("gif", 10, 10));
        assertThatThrownBy(() -> service.storeBeforePhoto(gif))
                .isInstanceOf(UnsupportedMediaTypeException.class);

        // Truncated/corrupted JPEG header
        byte[] validJpg = createImageBytes("jpg", 10, 10);
        byte[] corrupted = new byte[12];
        System.arraycopy(validJpg, 0, corrupted, 0, Math.min(12, validJpg.length));
        MockMultipartFile corruptedFile = new MockMultipartFile("photo", "bad.jpg", "image/jpeg", corrupted);
        assertThatThrownBy(() -> service.storeBeforePhoto(corruptedFile))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void shouldRejectExcessiveDimensionsAndTotalPixels() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());

        MockMultipartFile tooWide = new MockMultipartFile(
                "photo", "wide.png", "image/png", createImageBytes("png", 4097, 2));
        assertThatThrownBy(() -> service.storeBeforePhoto(tooWide))
                .isInstanceOf(BadRequestException.class);

        // 3500 x 3500 = 12,250,000 pixels > 12,000,000 limit
        MockMultipartFile tooManyPixels = new MockMultipartFile(
                "photo", "dense.png", "image/png", createImageBytes("png", 3500, 3500));
        assertThatThrownBy(() -> service.storeBeforePhoto(tooManyPixels))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldRejectTraversalAbsolutePathsAndMissingFilesAndDeleteSafely() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());

        assertThatThrownBy(() -> service.loadPhoto("../outside.jpg"))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> service.loadPhoto("/etc/passwd"))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> service.loadPhoto(tempDir.toAbsolutePath().resolve("x.jpg").toString()))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> service.loadPhoto("complaints/before/missing.jpg"))
                .isInstanceOf(ResourceNotFoundException.class);

        MockMultipartFile valid = new MockMultipartFile(
                "photo", "ok.jpg", "image/jpeg", createImageBytes("jpg", 12, 12));
        String rel = service.storeBeforePhoto(valid);
        assertThat(Files.exists(tempDir.resolve(rel))).isTrue();
        service.deletePhoto(rel);
        assertThat(Files.exists(tempDir.resolve(rel))).isFalse();
    }

    @Test
    void shouldPreservePreExistingFileWhenCreateNewCollides() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());
        byte[] originalBytes = "ORIGINAL_COMMITTED_BYTES".getBytes(StandardCharsets.UTF_8);
        String existingRel = service.writeBytesToBeforeDir(originalBytes, "collision-test.jpg");

        byte[] newBytes = "NEW_UPLOAD_BYTES".getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> service.writeBytesToBeforeDir(newBytes, "collision-test.jpg"))
                .isInstanceOf(FileStorageException.class);

        Path existingPath = tempDir.resolve(existingRel);
        assertThat(Files.exists(existingPath)).isTrue();
        assertThat(Files.readAllBytes(existingPath)).isEqualTo(originalBytes);

        // Also verify after-photo directory collision protection
        String afterExistingRel = service.writeBytesToDir(originalBytes, "after-collision.jpg", "complaints/after");
        assertThatThrownBy(() -> service.writeBytesToDir(newBytes, "after-collision.jpg", "complaints/after"))
                .isInstanceOf(FileStorageException.class);
        Path afterExistingPath = tempDir.resolve(afterExistingRel);
        assertThat(Files.exists(afterExistingPath)).isTrue();
        assertThat(Files.readAllBytes(afterExistingPath)).isEqualTo(originalBytes);
    }

    @Test
    void shouldPreventSymlinkEscapeOutsideUploadRoot() throws Exception {
        FileStorageService service = new FileStorageService(tempDir.toString());
        Path outsideFile = Files.createTempFile("infraresolve-outside-", ".jpg");
        Files.write(outsideFile, createImageBytes("jpg", 8, 8));

        Path beforeDir = tempDir.resolve("complaints").resolve("before");
        Files.createDirectories(beforeDir);
        Path symlinkPath = beforeDir.resolve("escape.jpg");

        try {
            Files.createSymbolicLink(symlinkPath, outsideFile);
        } catch (Exception ex) {
            Files.deleteIfExists(outsideFile);
            Assumptions.assumeTrue(false, "Symlink creation requires elevated privileges on this Windows host");
            return;
        }

        try {
            assertThatThrownBy(() -> service.loadPhoto("complaints/before/escape.jpg"))
                    .isInstanceOf(ResourceNotFoundException.class);
        } finally {
            Files.deleteIfExists(symlinkPath);
            Files.deleteIfExists(outsideFile);
        }
    }
}
