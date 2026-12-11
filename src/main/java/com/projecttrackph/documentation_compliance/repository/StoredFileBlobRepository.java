package com.projecttrackph.documentation_compliance.repository;

import com.projecttrackph.documentation_compliance.entity.StoredFileBlob;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoredFileBlobRepository extends JpaRepository<StoredFileBlob, String> {
}
