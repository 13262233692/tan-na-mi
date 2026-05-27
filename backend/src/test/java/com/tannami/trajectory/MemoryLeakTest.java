package com.tannami.trajectory;

import com.tannami.trajectory.jna.PCAContext;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;

@Slf4j
class MemoryLeakTest {

    @Test
    void testPCAContextAutoCloseable() {
        int nSamples = 1000;
        int nFeatures = 100;
        int nComponents = 3;

        log.info("Testing PCAContext AutoCloseable with {} iterations", 100);

        for (int i = 0; i < 100; i++) {
            try (PCAContext pca = PCAContext.create(nSamples, nFeatures, nComponents)) {
                double[] data = generateRandomData(nSamples, nFeatures);
                double[] result = new double[nSamples * nComponents];

                int ret = pca.fitTransform(data, result);
                if (ret != 0) {
                    log.error("PCA failed at iteration {}", i);
                    break;
                }

                if (i % 10 == 0) {
                    log.info("Completed iteration {}", i);
                    logMemory();
                }
            }
        }

        log.info("Test completed. Check for memory leaks.");
        logMemory();
    }

    private double[] generateRandomData(int nSamples, int nFeatures) {
        double[] data = new double[nSamples * nFeatures];
        for (int i = 0; i < data.length; i++) {
            data[i] = Math.random() * 10;
        }
        return data;
    }

    private void logMemory() {
        Runtime runtime = Runtime.getRuntime();
        long totalMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = totalMemory - freeMemory;

        log.info("Memory: used={} MB, total={} MB, free={} MB",
                usedMemory / (1024 * 1024),
                totalMemory / (1024 * 1024),
                freeMemory / (1024 * 1024));
    }
}
