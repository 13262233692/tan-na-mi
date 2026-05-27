package com.tannami.trajectory.jna;

import com.sun.jna.Pointer;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class TSNEContext implements AutoCloseable {

    @Getter
    private final Pointer pointer;

    private final int nSamples;
    private final int nFeatures;
    private final int nComponents;
    private final double perplexity;
    private final double learningRate;
    private final int maxIter;
    private volatile boolean closed = false;

    private TSNEContext(Pointer pointer, int nSamples, int nFeatures, int nComponents,
                        double perplexity, double learningRate, int maxIter) {
        this.pointer = pointer;
        this.nSamples = nSamples;
        this.nFeatures = nFeatures;
        this.nComponents = nComponents;
        this.perplexity = perplexity;
        this.learningRate = learningRate;
        this.maxIter = maxIter;
    }

    public static TSNEContext create(int nSamples, int nFeatures, int nComponents,
                                     double perplexity, double learningRate, int maxIter) {
        if (nSamples <= 0 || nFeatures <= 0 || nComponents <= 0) {
            throw new IllegalArgumentException(
                String.format("Invalid dimensions: %d x %d -> %d", nSamples, nFeatures, nComponents));
        }

        if (nSamples > 10000) {
            log.warn("t-SNE with {} samples may be very slow. Consider using PCA first.", nSamples);
        }

        Pointer pointer = PCALibrary.INSTANCE.tsne_create(
            nSamples, nFeatures, nComponents, perplexity, learningRate, maxIter);
        if (pointer == null || pointer == Pointer.NULL) {
            throw new RuntimeException(
                String.format("Failed to create t-SNE context for %d x %d -> %d",
                    nSamples, nFeatures, nComponents));
        }

        log.debug("Created t-SNE context: {} samples, {} features, {} components, " +
            "perplexity={}, learning_rate={}, max_iter={}",
            nSamples, nFeatures, nComponents, perplexity, learningRate, maxIter);

        return new TSNEContext(pointer, nSamples, nFeatures, nComponents,
            perplexity, learningRate, maxIter);
    }

    public static TSNEContext create(int nSamples, int nFeatures, int nComponents) {
        return create(nSamples, nFeatures, nComponents, 30.0, 200.0, 1000);
    }

    public int fitTransform(double[] data, double[] result) {
        ensureOpen();
        validateData(data);
        if (result == null || result.length != nSamples * nComponents) {
            throw new IllegalArgumentException(
                String.format("Result array must have length %d, got %d",
                    nSamples * nComponents, result != null ? result.length : 0));
        }
        return PCALibrary.INSTANCE.tsne_fit_transform(pointer, data, result);
    }

    public int getEmbedding(double[] result) {
        ensureOpen();
        if (result == null || result.length < nSamples * nComponents) {
            throw new IllegalArgumentException(
                String.format("Result array must have at least %d elements",
                    nSamples * nComponents));
        }
        return PCALibrary.INSTANCE.tsne_get_embedding(pointer, result);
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
            throw new IllegalStateException("TSNEContext has already been closed");
        }
    }

    public boolean isClosed() {
        return closed;
    }

    @Override
    public void close() {
        if (!closed && pointer != null && pointer != Pointer.NULL) {
            try {
                PCALibrary.INSTANCE.tsne_free(pointer);
                log.debug("Released t-SNE context: {} samples, {} features", nSamples, nFeatures);
            } catch (Exception e) {
                log.error("Error while freeing t-SNE context", e);
            } finally {
                closed = true;
            }
        }
    }

    @Override
    protected void finalize() throws Throwable {
        if (!closed) {
            log.warn("TSNEContext was not closed properly! Memory leak detected. " +
                "Dimensions: {} x {} -> {}", nSamples, nFeatures, nComponents);
            close();
        }
        super.finalize();
    }
}
