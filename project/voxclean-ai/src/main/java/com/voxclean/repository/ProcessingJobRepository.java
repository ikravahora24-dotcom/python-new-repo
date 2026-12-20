package com.voxclean.repository;

import com.voxclean.model.JobStatus;
import com.voxclean.model.ProcessingJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProcessingJobRepository extends JpaRepository<ProcessingJob, String> {
    List<ProcessingJob> findAllByOrderByCreatedAtDesc();
    List<ProcessingJob> findTop20ByOrderByCreatedAtDesc();
    List<ProcessingJob> findByStatusOrderByCreatedAtDesc(JobStatus status);
}
