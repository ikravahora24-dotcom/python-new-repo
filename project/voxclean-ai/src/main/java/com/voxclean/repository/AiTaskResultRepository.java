package com.voxclean.repository;

import com.voxclean.model.AiTaskResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AiTaskResultRepository extends JpaRepository<AiTaskResult, String> {
    List<AiTaskResult> findAllByOrderByCreatedAtDesc();
    List<AiTaskResult> findBySourceFileIdOrderByCreatedAtDesc(String sourceFileId);
}
