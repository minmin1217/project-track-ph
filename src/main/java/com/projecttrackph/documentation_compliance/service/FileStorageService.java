package com.projecttrackph.documentation_compliance.service;

import com.projecttrackph.documentation_compliance.entity.StoredFileBlob;
import com.projecttrackph.documentation_compliance.repository.StoredFileBlobRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class FileStorageService {
    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);
    private static final String[] ALLOWED_EXTENSIONS = {".pdf", ".doc", ".docx", ".xls", ".xlsx", ".csv", ".png", ".jpg", ".jpeg", ".gif", ".webp", ".txt"};
    private static final String[] IMAGE_EXTENSIONS = {".png", ".jpg", ".jpeg", ".gif", ".webp"};
    private final Path root;
    private final StoredFileBlobRepository blobs;
    private final boolean databaseBackup;

    public FileStorageService(@Value("${app.storage.location:./data/documents}") String location,
                              @Value("${app.storage.database-backup:true}") boolean databaseBackup,
                              StoredFileBlobRepository blobs) {
        this.blobs = blobs;
        this.databaseBackup = databaseBackup;
        try {
            this.root = Paths.get(location).toAbsolutePath().normalize();
            Files.createDirectories(root);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to initialize secure document storage", ex);
        }
    }

    public StoredFile store(MultipartFile file) {
        return storeWithAllowed(file, ALLOWED_EXTENSIONS,
                "Unsupported file type. Allowed: PDF, DOC/DOCX, XLS/XLSX, CSV, PNG/JPG/JPEG/GIF/WEBP, TXT.");
    }

    public StoredFile storeImage(MultipartFile file) {
        return storeWithAllowed(file, IMAGE_EXTENSIONS,
                "Unsupported image type. Allowed: PNG, JPG, JPEG, GIF, WEBP.");
    }

    public boolean isImageFilename(String filename) {
        if (filename == null) return false;
        String lower = filename.toLowerCase(java.util.Locale.ROOT);
        return java.util.Arrays.stream(IMAGE_EXTENSIONS).anyMatch(lower::endsWith);
    }

    private StoredFile storeWithAllowed(MultipartFile file, String[] allowed, String unsupportedMessage) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Please select a file.");
        String original = StringUtils.cleanPath(file.getOriginalFilename() == null ? "document" : file.getOriginalFilename());
        if (original.contains("..")) throw new IllegalArgumentException("Invalid file name.");
        int slashIdx = Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\'));
        if (slashIdx >= 0) original = original.substring(slashIdx + 1);
        if (original.length() > 200) original = original.substring(original.length() - 200);
        String lower = original.toLowerCase(java.util.Locale.ROOT);
        boolean supported = java.util.Arrays.stream(allowed).anyMatch(lower::endsWith);
        if (!supported) throw new IllegalArgumentException(unsupportedMessage);
        String safeSuffix = original.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (safeSuffix.length() > 200) safeSuffix = safeSuffix.substring(safeSuffix.length() - 200);
        String stored = UUID.randomUUID() + "-" + safeSuffix;
        Path target = root.resolve(stored).normalize();
        if (!target.startsWith(root)) throw new IllegalArgumentException("Invalid storage path.");

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = file.getInputStream(); java.io.OutputStream out = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    digest.update(buffer, 0, read);
                    out.write(buffer, 0, read);
                }
            }
            if (databaseBackup) {
                try {
                    blobs.save(new StoredFileBlob(stored, Files.readAllBytes(target)));
                } catch (RuntimeException ex) {
                    Files.deleteIfExists(target);
                    throw new IllegalStateException("Could not save the document to the database", ex);
                }
            }
            String contentType = file.getContentType() == null || file.getContentType().isBlank()
                    ? "application/octet-stream" : file.getContentType();
            if (contentType.length() > 100) contentType = contentType.substring(0, 100);
            return new StoredFile(original, stored, contentType,
                    file.getSize(), HexFormat.of().formatHex(digest.digest()));
        } catch (NoSuchAlgorithmException | IOException ex) {
            throw new IllegalStateException("Could not store document", ex);
        }
    }

    public Resource load(String storedFilename) {
        try {
            Path file = root.resolve(storedFilename).normalize();
            if (!file.startsWith(root)) throw new IllegalArgumentException("Invalid file path.");
            if (!Files.exists(file)) restoreFromDatabase(storedFilename, file);
            Resource resource = new UrlResource(file.toUri());
            if (!resource.exists() || !resource.isReadable()) throw new IllegalArgumentException("Document not found.");
            return resource;
        } catch (IOException ex) { throw new IllegalArgumentException("Document not found.", ex); }
    }

    /** Copies a file back to disk from its database copy (e.g. after the host's disk was wiped). */
    private void restoreFromDatabase(String storedFilename, Path target) {
        if (!databaseBackup) return;
        try {
            blobs.findById(storedFilename).ifPresent(blob -> {
                try {
                    Files.createDirectories(target.getParent());
                    Files.write(target, blob.getData());
                    log.info("Restored a stored document from the database copy.");
                } catch (IOException ex) {
                    log.warn("Could not restore a stored document from the database copy.", ex);
                }
            });
        } catch (RuntimeException ex) {
            log.warn("Could not read the database copy of a stored document.", ex);
        }
    }

    public void deleteStoredFile(String storedFilename) {
        if (storedFilename == null || storedFilename.isBlank()) return;
        if (databaseBackup) {
            try {
                blobs.deleteById(storedFilename);
            } catch (RuntimeException ex) {
                log.warn("Could not remove the database copy of a stored document.", ex);
            }
        }
        Path file = root.resolve(storedFilename).normalize();
        if (!file.startsWith(root) || file.equals(root)) {
            log.warn("Refused an invalid stored-document deletion path.");
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException ex) {
            log.warn("A stored project document could not be removed after its record was deleted.", ex);
        }
    }

    public record StoredFile(String originalFilename, String storedFilename, String contentType, long size, String sha256) {}
}
