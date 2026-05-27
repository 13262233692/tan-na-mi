package com.tannami.trajectory.service;

import com.tannami.trajectory.dto.PCAResult;
import com.tannami.trajectory.dto.TrajectoryMetadata;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Slf4j
@Service
@RequiredArgsConstructor
public class TrajectoryService {

    private final PCAService pcaService;

    @Value("${trajectory.upload-dir:./uploads}")
    private String uploadDir;

    public String saveUploadedFile(MultipartFile file) throws IOException {
        Path uploadPath = Paths.get(uploadDir);
        if (!Files.exists(uploadPath)) {
            Files.createDirectories(uploadPath);
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || !originalFilename.endsWith(".trr")) {
            throw new IllegalArgumentException("Only .trr files are supported");
        }

        Path filePath = uploadPath.resolve(originalFilename);
        file.transferTo(filePath.toFile());

        log.info("File saved: {}", filePath);
        return filePath.toAbsolutePath().toString();
    }

    public TrajectoryMetadata getMetadata(String filePath) {
        File file = new File(filePath);
        if (!file.exists()) {
            throw new RuntimeException("File not found: " + filePath);
        }

        int[] header = pcaService.readTRRHeader(filePath);
        int nFrames = header[0];
        int nAtoms = header[1];

        TrajectoryMetadata metadata = new TrajectoryMetadata();
        metadata.setFileName(file.getName());
        metadata.setFileSize(file.length());
        metadata.setNumFrames(nFrames);
        metadata.setNumAtoms(nAtoms);
        metadata.setTotalTime(nFrames * 0.001);
        metadata.setTimeStep(0.001);

        return metadata;
    }

    public PCAResult processTrajectory(String filePath, int startFrame, int endFrame,
                                        String algorithm) {
        int[] header = pcaService.readTRRHeader(filePath);
        int totalFrames = header[0];
        int nAtoms = header[1];

        if (startFrame < 0) startFrame = 0;
        if (endFrame <= 0 || endFrame > totalFrames) endFrame = totalFrames;

        log.info("Processing trajectory: frames {}-{}, {} atoms, algorithm: {}",
                startFrame, endFrame, nAtoms, algorithm);

        double[] coords = pcaService.readTRRFrames(filePath, startFrame, endFrame, nAtoms);

        int nSamples = endFrame - startFrame;
        int nFeatures = nAtoms * 3;

        PCAService.Algorithm algo;
        try {
            algo = PCAService.Algorithm.valueOf(algorithm.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown algorithm: " + algorithm +
                    ". Supported: PCA, TSNE");
        }

        return pcaService.performDimensionalityReduction(coords, nSamples, nFeatures, algo);
    }

    public PCAResult processTrajectory(String filePath, int startFrame, int endFrame) {
        return processTrajectory(filePath, startFrame, endFrame, "PCA");
    }

    public PCAResult processTrajectory(String filePath) {
        return processTrajectory(filePath, 0, -1, "PCA");
    }

    public void cleanupFile(String filePath) {
        try {
            Files.deleteIfExists(Paths.get(filePath));
            log.info("File deleted: {}", filePath);
        } catch (IOException e) {
            log.warn("Failed to delete file: {}", filePath, e);
        }
    }
}
