package com.tannami.trajectory.service;

import com.sun.jna.ptr.IntByReference;
import com.tannami.trajectory.dto.PCAResult;
import com.tannami.trajectory.jna.PCAContext;
import com.tannami.trajectory.jna.PCALibrary;
import com.tannami.trajectory.jna.TSNEContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class PCAService {

    @Value("${trajectory.pca.target-dimensions:3}")
    private int targetDimensions;

    @Value("${trajectory.pca.max-samples:100000}")
    private int maxSamples;

    @Value("${trajectory.pca.max-features:100000}")
    private int maxFeatures;

    @Value("${trajectory.pca.max-memory-mb:4096}")
    private long maxMemoryMb;

    @Value("${trajectory.tsne.perplexity:30.0}")
    private double tsnePerplexity;

    @Value("${trajectory.tsne.learning-rate:200.0}")
    private double tsneLearningRate;

    @Value("${trajectory.tsne.max-iter:1000}")
    private int tsneMaxIter;

    @Value("${trajectory.tsne.max-samples:5000}")
    private int tsneMaxSamples;

    public enum Algorithm {
        PCA,
        TSNE
    }

    public PCAResult performDimensionalityReduction(double[] data, int nSamples, int nFeatures,
                                                    Algorithm algorithm) {
        switch (algorithm) {
            case PCA:
                return performPCA(data, nSamples, nFeatures);
            case TSNE:
                return performTSNE(data, nSamples, nFeatures);
            default:
                throw new IllegalArgumentException("Unknown algorithm: " + algorithm);
        }
    }

    public PCAResult performPCA(double[] data, int nSamples, int nFeatures) {
        validateInput(nSamples, nFeatures, Algorithm.PCA);

        long startTime = System.currentTimeMillis();
        long estimatedMemory = (long) nSamples * nFeatures * 8;

        log.info("Starting PCA: {} samples, {} features, target {} dimensions",
                nSamples, nFeatures, targetDimensions);
        log.info("Estimated memory for input data: {} MB", estimatedMemory / (1024 * 1024));
        logMemoryUsage("Before PCA");

        try (PCAContext pca = PCAContext.create(nSamples, nFeatures, targetDimensions)) {

            double[] result = new double[nSamples * targetDimensions];

            int ret = pca.fitTransform(data, result);
            if (ret != 0) {
                throw new RuntimeException("PCA fit_transform failed with error code: " + ret);
            }

            double[] variance = new double[targetDimensions];
            pca.getExplainedVarianceRatio(variance);

            double[] mean = new double[nFeatures];
            pca.getMean(mean);

            List<double[]> reducedData = new ArrayList<>(nSamples);
            for (int i = 0; i < nSamples; i++) {
                double[] point = new double[targetDimensions];
                System.arraycopy(result, i * targetDimensions, point, 0, targetDimensions);
                reducedData.add(point);
            }

            List<Double> explainedVariance = new ArrayList<>(targetDimensions);
            for (double v : variance) {
                explainedVariance.add(v);
            }

            PCAResult pcaResult = new PCAResult();
            pcaResult.setNumFrames(nSamples);
            pcaResult.setNumAtoms(nFeatures / 3);
            pcaResult.setTargetDimensions(targetDimensions);
            pcaResult.setReducedData(reducedData);
            pcaResult.setExplainedVariance(explainedVariance);
            pcaResult.setMean(mean);
            pcaResult.setAlgorithm("PCA");

            long duration = System.currentTimeMillis() - startTime;
            log.info("PCA completed in {} ms. Explained variance: {}", duration, explainedVariance);

            return pcaResult;

        } catch (Exception e) {
            log.error("PCA computation failed", e);
            throw new RuntimeException("PCA computation failed: " + e.getMessage(), e);
        }
    }

    public PCAResult performTSNE(double[] data, int nSamples, int nFeatures) {
        validateInput(nSamples, nFeatures, Algorithm.TSNE);

        long startTime = System.currentTimeMillis();
        long estimatedMemory = (long) nSamples * nSamples * 8 * 2;

        log.info("Starting t-SNE: {} samples, {} features, target {} dimensions",
                nSamples, nFeatures, targetDimensions);
        log.info("t-SNE parameters: perplexity={}, learning_rate={}, max_iter={}",
                tsnePerplexity, tsneLearningRate, tsneMaxIter);
        log.info("Estimated memory for P and Q matrices: {} MB", estimatedMemory / (1024 * 1024));
        logMemoryUsage("Before t-SNE");

        try (TSNEContext tsne = TSNEContext.create(
                nSamples, nFeatures, targetDimensions,
                tsnePerplexity, tsneLearningRate, tsneMaxIter)) {

            double[] result = new double[nSamples * targetDimensions];

            int ret = tsne.fitTransform(data, result);
            if (ret != 0) {
                throw new RuntimeException("t-SNE fit_transform failed with error code: " + ret);
            }

            List<double[]> reducedData = new ArrayList<>(nSamples);
            for (int i = 0; i < nSamples; i++) {
                double[] point = new double[targetDimensions];
                System.arraycopy(result, i * targetDimensions, point, 0, targetDimensions);
                reducedData.add(point);
            }

            List<Double> explainedVariance = new ArrayList<>(targetDimensions);
            for (int i = 0; i < targetDimensions; i++) {
                explainedVariance.add(0.0);
            }

            double[] mean = new double[nFeatures];

            PCAResult pcaResult = new PCAResult();
            pcaResult.setNumFrames(nSamples);
            pcaResult.setNumAtoms(nFeatures / 3);
            pcaResult.setTargetDimensions(targetDimensions);
            pcaResult.setReducedData(reducedData);
            pcaResult.setExplainedVariance(explainedVariance);
            pcaResult.setMean(mean);
            pcaResult.setAlgorithm("t-SNE");

            long duration = System.currentTimeMillis() - startTime;
            log.info("t-SNE completed in {} ms", duration);

            return pcaResult;

        } catch (Exception e) {
            log.error("t-SNE computation failed", e);
            throw new RuntimeException("t-SNE computation failed: " + e.getMessage(), e);
        }
    }

    public int[] readTRRHeader(String filename) {
        IntByReference nFrames = new IntByReference(0);
        IntByReference nAtoms = new IntByReference(0);

        int ret = PCALibrary.INSTANCE.pca_read_trr_header(filename, nFrames, nAtoms);
        if (ret != 0) {
            throw new RuntimeException("Failed to read TRR header, error code: " + ret);
        }

        int frames = nFrames.getValue();
        int atoms = nAtoms.getValue();

        log.info("TRR header: {} frames, {} atoms", frames, atoms);

        if (frames <= 0 || atoms <= 0) {
            throw new RuntimeException(
                String.format("Invalid TRR file: %d frames, %d atoms", frames, atoms));
        }

        return new int[]{frames, atoms};
    }

    public double[] readTRRFrames(String filename, int startFrame, int endFrame, int nAtoms) {
        if (startFrame < 0) {
            throw new IllegalArgumentException("startFrame must be >= 0");
        }
        if (endFrame <= startFrame) {
            throw new IllegalArgumentException("endFrame must be > startFrame");
        }
        if (nAtoms <= 0) {
            throw new IllegalArgumentException("nAtoms must be > 0");
        }

        int nFrames = endFrame - startFrame;
        int coordsLength = nFrames * nAtoms * 3;
        long estimatedMemory = (long) coordsLength * 8;

        log.info("Reading TRR frames: {}-{}, {} atoms, estimated {} MB",
                startFrame, endFrame, nAtoms, estimatedMemory / (1024 * 1024));

        double[] coords = new double[coordsLength];

        int ret = PCALibrary.INSTANCE.pca_read_trr_frames(filename, coords, startFrame, endFrame);
        if (ret != 0) {
            throw new RuntimeException("Failed to read TRR frames, error code: " + ret);
        }

        log.info("Successfully read {} frames", nFrames);
        return coords;
    }

    private void validateInput(int nSamples, int nFeatures, Algorithm algorithm) {
        if (nSamples <= 0) {
            throw new IllegalArgumentException("Number of samples must be positive: " + nSamples);
        }
        if (nFeatures <= 0) {
            throw new IllegalArgumentException("Number of features must be positive: " + nFeatures);
        }

        int currentMaxSamples = (algorithm == Algorithm.TSNE) ? tsneMaxSamples : maxSamples;
        if (nSamples > currentMaxSamples) {
            throw new IllegalArgumentException(
                String.format("Number of samples (%d) exceeds maximum allowed for %s (%d)",
                    nSamples, algorithm, currentMaxSamples));
        }

        if (nFeatures > maxFeatures) {
            throw new IllegalArgumentException(
                String.format("Number of features (%d) exceeds maximum allowed (%d)",
                    nFeatures, maxFeatures));
        }

        long requiredMemoryBytes;
        if (algorithm == Algorithm.TSNE) {
            requiredMemoryBytes = (long) nSamples * nFeatures * 8 + (long) nSamples * nSamples * 8 * 2;
        } else {
            requiredMemoryBytes = (long) nSamples * nFeatures * 8 * 4;
        }

        long requiredMemoryMb = requiredMemoryBytes / (1024 * 1024);
        if (requiredMemoryMb > maxMemoryMb) {
            throw new IllegalArgumentException(
                String.format("Estimated memory requirement (%d MB) exceeds maximum allowed (%d MB)",
                    requiredMemoryMb, maxMemoryMb));
        }
    }

    private void logMemoryUsage(String tag) {
        Runtime runtime = Runtime.getRuntime();
        long totalMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = totalMemory - freeMemory;
        long maxMemory = runtime.maxMemory();

        log.debug("Memory usage [{}]: used={} MB, total={} MB, max={} MB",
                tag,
                usedMemory / (1024 * 1024),
                totalMemory / (1024 * 1024),
                maxMemory / (1024 * 1024));
    }
}
