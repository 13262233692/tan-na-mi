package com.tannami.trajectory.jna;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;

public interface PCALibrary extends Library {
    PCALibrary INSTANCE = Native.load("pca", PCALibrary.class);

    Pointer pca_create(int n_samples, int n_features, int n_components);
    int pca_fit(Pointer pca, double[] data);
    int pca_transform(Pointer pca, double[] data, double[] result);
    int pca_fit_transform(Pointer pca, double[] data, double[] result);
    void pca_get_explained_variance_ratio(Pointer pca, double[] variance);
    void pca_get_mean(Pointer pca, double[] mean);
    void pca_free(Pointer pca);

    Pointer tsne_create(int n_samples, int n_features, int n_components,
                        double perplexity, double learning_rate, int max_iter);
    void tsne_free(Pointer tsne);
    int tsne_fit_transform(Pointer tsne, double[] data, double[] result);
    int tsne_get_embedding(Pointer tsne, double[] result);

    int pca_read_trr_header(String filename, IntByReference n_frames, IntByReference n_atoms);
    int pca_read_trr_frames(String filename, double[] coords, int start_frame, int end_frame);
}
