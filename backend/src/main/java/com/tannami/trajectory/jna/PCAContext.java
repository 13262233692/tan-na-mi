package com.tannami.trajectory.jna;

import com.sun.jna.Pointer;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class PCAContext implements AutoCloseable {

    @Getter
    private final Pointer pointer;

    private final int nSamples;
    private final int nFeatures;
    private final int nComponents;
    private volatile boolean closed = false;

    private PCAContext(Pointer pointer, int nSamples, int nFeatures, int nComponents) {
        this.pointer = pointer;
        this.nSamples = nSamples;
        this.nFeatures = nFeatures;
        this.nComponents = nComponents;
    }

    public static PCAContext create(int nSamples, int nFeatures, int nComponents) {
        if (nSamples <= 0 || nFeatures <= 0 || nComponents <= 0) {
            throw new IllegalArgumentException(
                String.format("Invalid dimensions: %d x %d -> %d", nSamples, nFeatures, nComponents));
        }

        Pointer pointer = PCALibrary.INSTANCE.pca_create(nSamples, nFeatures, nComponents);
        if (pointer == null || pointer == Pointer.NULL) {
            throw new RuntimeException(
                String.format("Failed to create PCA context for %d x %d -> %d",
                    nSamples, nFeatures, nComponents));
        }

        log.debug("Created PCA context: {} samples, {} features, {} components",
            nSamples, nFeatures, nComponents);

        return new PCAContext(pointer, nSamples, nFeatures, nComponents);
    }

    public int fit(double[] data) {
        ensureOpen();
        validateData(data);
        return PCALibrary.INSTANCE.pca_fit(pointer, data);
    }

    public int transform(double[] data, double[] result) {
        ensureOpen();
        validateData(data);
        if (result == null || result.length != nSamples * nComponents) {
            throw new IllegalArgumentException(
                String.format("Result array must have length %d, got %d",
                    nSamples * nComponents, result != null ? result.length : 0));
        }
        return PCALibrary.INSTANCE.pca_transform(pointer, data, result);
    }

    public int fitTransform(double[] data, double[] result) {
        ensureOpen();
        validateData(data);
        if (result == null || result.length != nSamples * nComponents) {
            throw new IllegalArgumentException(
                String.format("Result array must have length %d, got %d",
                    nSamples * nComponents, result != null ? result.length : 0));
        }
        return PCALibrary.INSTANCE.pca_fit_transform(pointer, data, result);
    }

    public void getExplainedVarianceRatio(double[] variance) {
        ensureOpen();
        if (variance == null || variance.length < nComponents) {
            throw new IllegalArgumentException(
                String.format("Variance array must have at least %d elements", nComponents));
        }
        PCALibrary.INSTANCE.pca_get_explained_variance_ratio(pointer, variance);
    }

    public void getMean(double[] mean) {
        ensureOpen();
        if (mean == null || mean.length < nFeatures) {
            throw new IllegalArgumentException(
                String.format("Mean array must have at least %d elements", nFeatures));
        }
        PCALibrary.INSTANCE.pca_get_mean(pointer, mean);
    }

    private void validateData(double[] data) {
        if (data == null) {
            throw new IllegalArgumentException("Data array cannot be null");
        }
        int expectedLength = nSamples * nFeatures;
        if (data.length != expectedLength) {
            throw new IllegalArgumentException(
                String.format("Data array must have length %d (%d samples x %d features), got %d",
                    expectedLength, nSamples, nFeatures, data.length));
        }
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("PCAContext has already been closed");
        }
    }

    public boolean isClosed() {
        return closed;
    }

    @Override
    public void close() {
        if (!closed && pointer != null && pointer != Pointer.NULL) {
            try {
                PCALibrary.INSTANCE.pca_free(pointer);
                log.debug("Released PCA context: {} samples, {} features", nSamples, nFeatures);
            } catch (Exception e) {
                log.error("Error while freeing PCA context", e);
            } finally {
                closed = true;
            }
        }
    }

    @Override
    protected void finalize() throws Throwable {
        if (!closed) {
            log.warn("PCAContext was not closed properly! Memory leak detected. " +
                "Dimensions: {} x {} -> {}", nSamples, nFeatures, nComponents);
            close();
        }
        super.finalize();
    }
}
