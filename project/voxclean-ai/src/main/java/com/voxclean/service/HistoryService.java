package com.voxclean.service;

import com.voxclean.exception.ResourceNotFoundException;
import com.voxclean.model.ProcessingJob;
import com.voxclean.repository.ProcessingJobRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class HistoryService {

    private final ProcessingJobRepository jobRepo;

    public HistoryService(ProcessingJobRepository jobRepo) {
        this.jobRepo = jobRepo;
    }

    public List<ProcessingJob> listAllJobs() {
        return jobRepo.findAllByOrderByCreatedAtDesc();
    }

    public List<ProcessingJob> listRecentJobs() {
        return jobRepo.findTop20ByOrderByCreatedAtDesc();
    }

    public ProcessingJob getJob(String id) {
        return jobRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Processing job not found: " + id));
    }

    public void deleteJob(String id) {
        if (!jobRepo.existsById(id)) {
            throw new ResourceNotFoundException("Processing job not found: " + id);
        }
        jobRepo.deleteById(id);
    }
}
