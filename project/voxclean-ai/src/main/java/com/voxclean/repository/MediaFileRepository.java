package com.voxclean.repository;

import com.voxclean.model.MediaFile;
import com.voxclean.model.MediaTypeCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MediaFileRepository extends JpaRepository<MediaFile, String> {
    List<MediaFile> findByFolderOrderByCreatedAtDesc(String folder);
    List<MediaFile> findByMediaTypeOrderByCreatedAtDesc(MediaTypeCategory mediaType);
    List<MediaFile> findAllByOrderByCreatedAtDesc();
    List<MediaFile> findBySha256(String sha256);
    Optional<MediaFile> findByFolderAndStoredFilename(String folder, String storedFilename);
    long countByFolder(String folder);

    @Query("SELECT COALESCE(SUM(m.fileSize), 0) FROM MediaFile m")
    long sumTotalFileSize();

    @Query("SELECT COALESCE(SUM(m.fileSize), 0) FROM MediaFile m WHERE m.folder = :folder")
    long sumFileSizeByFolder(String folder);
}
