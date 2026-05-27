package com.tannami.trajectory.controller;

import com.tannami.trajectory.dto.ApiResponse;
import com.tannami.trajectory.dto.PCAResult;
import com.tannami.trajectory.dto.TrajectoryMetadata;
import com.tannami.trajectory.service.TrajectoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/trajectory")
@RequiredArgsConstructor
public class TrajectoryController {

    private final TrajectoryService trajectoryService;

    @PostMapping("/upload")
    public ApiResponse<Map<String, String>> uploadFile(@RequestParam("file") MultipartFile file) {
        try {
            log.info("Received file upload: {}", file.getOriginalFilename());
            String filePath = trajectoryService.saveUploadedFile(file);
            return ApiResponse.success(Map.of("filePath", filePath));
        } catch (Exception e) {
            log.error("File upload failed", e);
            return ApiResponse.error("File upload failed: " + e.getMessage());
        }
    }

    @GetMapping("/metadata")
    public ApiResponse<TrajectoryMetadata> getMetadata(@RequestParam String filePath) {
        try {
            TrajectoryMetadata metadata = trajectoryService.getMetadata(filePath);
            return ApiResponse.success(metadata);
        } catch (Exception e) {
            log.error("Failed to get metadata", e);
            return ApiResponse.error("Failed to get metadata: " + e.getMessage());
        }
    }

    @PostMapping("/analyze")
    public ApiResponse<PCAResult> analyzeTrajectory(
            @RequestParam String filePath,
            @RequestParam(required = false, defaultValue = "0") int startFrame,
            @RequestParam(required = false, defaultValue = "-1") int endFrame,
            @RequestParam(required = false, defaultValue = "PCA") String algorithm) {
        try {
            log.info("Analyzing trajectory: {}, frames {}-{}, algorithm: {}",
                    filePath, startFrame, endFrame, algorithm);
            PCAResult result = trajectoryService.processTrajectory(
                    filePath, startFrame, endFrame, algorithm);
            return ApiResponse.success(result);
        } catch (Exception e) {
            log.error("Trajectory analysis failed", e);
            return ApiResponse.error("Trajectory analysis failed: " + e.getMessage());
        }
    }

    @GetMapping("/algorithms")
    public ApiResponse<java.util.List<Map<String, Object>>> getAvailableAlgorithms() {
        java.util.List<Map<String, Object>> algorithms = new java.util.ArrayList<>();

        algorithms.add(java.util.Map.of(
                "id", "PCA",
                "name", "PCA (主成分分析)",
                "description", "线性降维方法，速度快，适合大样本，保留全局结构",
                "maxSamples", 100000,
                "default", true
        ));

        algorithms.add(java.util.Map.of(
                "id", "TSNE",
                "name", "t-SNE (t分布邻域嵌入)",
                "description", "非线性降维方法，保留局部结构，聚类可视化效果更好，速度较慢",
                "maxSamples", 5000,
                "default", false
        ));

        return ApiResponse.success(algorithms);
    }

    @DeleteMapping("/file")
    public ApiResponse<Void> deleteFile(@RequestParam String filePath) {
        try {
            trajectoryService.cleanupFile(filePath);
            return ApiResponse.success("File deleted successfully", null);
        } catch (Exception e) {
            log.error("Failed to delete file", e);
            return ApiResponse.error("Failed to delete file: " + e.getMessage());
        }
    }

    @GetMapping("/health")
    public ApiResponse<String> health() {
        return ApiResponse.success("Service is running");
    }
}
