#ifndef PCA_H
#define PCA_H

#ifdef __cplusplus
extern "C" {
#endif

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <math.h>
#include <stdint.h>
#include <time.h>

#define SAFE_FREE(ptr) do { if (ptr) { free(ptr); ptr = NULL; } } while(0)

typedef struct {
    int n_samples;
    int n_features;
    int n_components;
    double* mean;
    double* components;
    double* explained_variance_ratio;
    double* singular_values;
} PCA;

typedef struct {
    int n_samples;
    int n_features;
    int n_components;
    double perplexity;
    double learning_rate;
    int max_iter;
    double exaggeration_factor;
    int early_exaggeration_iter;
    double momentum;
    double final_momentum;
    double* Y;
    double* dY;
    double* iY;
    double* gains;
} TSNE;

PCA* pca_create(int n_samples, int n_features, int n_components);
void pca_free(PCA* pca);
int pca_fit(PCA* pca, const double* data);
int pca_transform(const PCA* pca, const double* data, double* result);
int pca_fit_transform(PCA* pca, const double* data, double* result);
void pca_get_explained_variance_ratio(const PCA* pca, double* variance);
void pca_get_mean(const PCA* pca, double* mean);

TSNE* tsne_create(int n_samples, int n_features, int n_components,
                   double perplexity, double learning_rate, int max_iter);
void tsne_free(TSNE* tsne);
int tsne_fit_transform(TSNE* tsne, const double* data, double* result);
int tsne_get_embedding(const TSNE* tsne, double* result);

int pca_read_trr_header(const char* filename, int* n_frames, int* n_atoms);
int pca_read_trr_frames(const char* filename, double* coords, int start_frame, int end_frame);

#ifdef __cplusplus
}
#endif

#endif
