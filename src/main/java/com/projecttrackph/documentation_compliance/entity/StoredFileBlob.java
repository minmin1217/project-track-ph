package com.projecttrackph.documentation_compliance.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Database copy of an uploaded file. Cloud hosts such as Render have a temporary disk that is
 * wiped on every restart, so the bytes are also kept here and restored to disk when needed.
 */
@Entity
@Table(name = "stored_file_blobs")
public class StoredFileBlob {
    @Id
    @Column(name = "stored_filename", length = 255)
    private String storedFilename;

    // A large length makes Hibernate pick LONGBLOB on MySQL and BYTEA on PostgreSQL.
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "data", nullable = false, length = 209715200)
    private byte[] data;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected StoredFileBlob() {}

    public StoredFileBlob(String storedFilename, byte[] data) {
        this.storedFilename = storedFilename;
        this.data = data;
    }

    @PrePersist void prePersist() { createdAt = LocalDateTime.now(); }

    public String getStoredFilename() { return storedFilename; }
    public byte[] getData() { return data; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
