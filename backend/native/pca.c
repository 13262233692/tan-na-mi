#include "pca.h"

#define TRR_MAGIC 1993
#define TRR_VERSION "GMX_trr_file"
#define MAX_SVD_ITER 100
#define SVD_TOL 1e-10

static void* safe_malloc(size_t size) {
    void* ptr = malloc(size);
    if (!ptr) {
        fprintf(stderr, "PCA: Failed to allocate %zu bytes\n", size);
    }
    return ptr;
}

static void* safe_calloc(size_t count, size_t size) {
    void* ptr = calloc(count, size);
    if (!ptr) {
        fprintf(stderr, "PCA: Failed to allocate %zu bytes (calloc)\n", count * size);
    }
    return ptr;
}

PCA* pca_create(int n_samples, int n_features, int n_components) {
    if (n_samples <= 0 || n_features <= 0 || n_components <= 0) {
        fprintf(stderr, "PCA: Invalid dimensions: %d x %d -> %d\n",
                n_samples, n_features, n_components);
        return NULL;
    }

    PCA* pca = (PCA*)safe_malloc(sizeof(PCA));
    if (!pca) return NULL;

    memset(pca, 0, sizeof(PCA));
    pca->n_samples = n_samples;
    pca->n_features = n_features;
    pca->n_components = n_components;

    pca->mean = (double*)safe_calloc(n_features, sizeof(double));
    pca->components = (double*)safe_calloc(n_components * n_features, sizeof(double));
    pca->explained_variance_ratio = (double*)safe_calloc(n_components, sizeof(double));
    pca->singular_values = (double*)safe_calloc(n_components, sizeof(double));

    if (!pca->mean || !pca->components ||
        !pca->explained_variance_ratio || !pca->singular_values) {
        pca_free(pca);
        return NULL;
    }

    return pca;
}

void pca_free(PCA* pca) {
    if (pca) {
        SAFE_FREE(pca->mean);
        SAFE_FREE(pca->components);
        SAFE_FREE(pca->explained_variance_ratio);
        SAFE_FREE(pca->singular_values);
        SAFE_FREE(pca);
    }
}

static void calculate_mean(const double* data, double* mean, int n_samples, int n_features) {
    memset(mean, 0, n_features * sizeof(double));
    for (int i = 0; i < n_samples; i++) {
        for (int j = 0; j < n_features; j++) {
            mean[j] += data[i * n_features + j];
        }
    }
    for (int j = 0; j < n_features; j++) {
        mean[j] /= n_samples;
    }
}

static void center_data(double* data, const double* mean, int n_samples, int n_features) {
    for (int i = 0; i < n_samples; i++) {
        for (int j = 0; j < n_features; j++) {
            data[i * n_features + j] -= mean[j];
        }
    }
}

static void multiply_matrices(const double* A, const double* B, double* C,
                              int m, int k, int n) {
    memset(C, 0, m * n * sizeof(double));
    for (int i = 0; i < m; i++) {
        for (int p = 0; p < k; p++) {
            double a_ip = A[i * k + p];
            if (a_ip != 0.0) {
                for (int j = 0; j < n; j++) {
                    C[i * n + j] += a_ip * B[p * n + j];
                }
            }
        }
    }
}

static void transpose_matrix(const double* A, double* AT, int m, int n) {
    for (int i = 0; i < m; i++) {
        for (int j = 0; j < n; j++) {
            AT[j * m + i] = A[i * n + j];
        }
    }
}

static int jacobi_svd(double* A, double* S, double* V, int m, int n) {
    int k = (m < n) ? m : n;

    double* work = (double*)safe_malloc(m * n * sizeof(double));
    if (!work) return -1;

    memcpy(work, A, m * n * sizeof(double));

    for (int iter = 0; iter < MAX_SVD_ITER; iter++) {
        int converged = 1;

        for (int p = 0; p < n; p++) {
            for (int q = p + 1; q < n; q++) {
                double app = 0, aqq = 0, apq = 0;
                for (int i = 0; i < m; i++) {
                    double wip = work[i * n + p];
                    double wiq = work[i * n + q];
                    app += wip * wip;
                    aqq += wiq * wiq;
                    apq += wip * wiq;
                }

                if (fabs(apq) < SVD_TOL * sqrt(app * aqq)) continue;
                converged = 0;

                double theta = (aqq - app) / (2 * apq);
                double t = 1.0 / (fabs(theta) + sqrt(theta * theta + 1));
                if (theta < 0) t = -t;
                double c = 1.0 / sqrt(1 + t * t);
                double s = t * c;

                for (int i = 0; i < m; i++) {
                    double wip = work[i * n + p];
                    double wiq = work[i * n + q];
                    work[i * n + p] = c * wip - s * wiq;
                    work[i * n + q] = s * wip + c * wiq;
                }

                for (int i = 0; i < n; i++) {
                    double vip = V[i * n + p];
                    double viq = V[i * n + q];
                    V[i * n + p] = c * vip - s * viq;
                    V[i * n + q] = s * vip + c * viq;
                }
            }
        }

        if (converged) break;
    }

    for (int i = 0; i < k; i++) {
        double sum = 0;
        for (int j = 0; j < m; j++) {
            sum += work[j * n + i] * work[j * n + i];
        }
        S[i] = sqrt(sum);
    }

    SAFE_FREE(work);
    return 0;
}

int pca_fit(PCA* pca, const double* data) {
    if (!pca || !data) {
        fprintf(stderr, "PCA: Null pointer in pca_fit\n");
        return -1;
    }

    calculate_mean(data, pca->mean, pca->n_samples, pca->n_features);

    int m = pca->n_samples;
    int n = pca->n_features;
    int k = pca->n_components;

    double* centered = (double*)safe_malloc(m * n * sizeof(double));
    double* S = (double*)safe_calloc(n, sizeof(double));
    double* V = (double*)safe_calloc(n * n, sizeof(double));

    if (!centered || !S || !V) {
        SAFE_FREE(centered);
        SAFE_FREE(S);
        SAFE_FREE(V);
        return -1;
    }

    memcpy(centered, data, m * n * sizeof(double));
    center_data(centered, pca->mean, m, n);

    for (int i = 0; i < n; i++) {
        V[i * n + i] = 1.0;
    }

    int ret = jacobi_svd(centered, S, V, m, n);
    if (ret != 0) {
        SAFE_FREE(centered);
        SAFE_FREE(S);
        SAFE_FREE(V);
        return -1;
    }

    for (int i = 0; i < k; i++) {
        for (int j = 0; j < n; j++) {
            pca->components[i * n + j] = V[j * n + i];
        }
        pca->singular_values[i] = S[i];
    }

    double total_variance = 0;
    int min_mn = (m < n) ? m : n;
    for (int i = 0; i < min_mn; i++) {
        total_variance += S[i] * S[i];
    }

    if (total_variance > 0) {
        for (int i = 0; i < k; i++) {
            pca->explained_variance_ratio[i] = (S[i] * S[i]) / total_variance;
        }
    }

    SAFE_FREE(centered);
    SAFE_FREE(S);
    SAFE_FREE(V);
    return 0;
}

int pca_transform(const PCA* pca, const double* data, double* result) {
    if (!pca || !data || !result) {
        fprintf(stderr, "PCA: Null pointer in pca_transform\n");
        return -1;
    }

    int m = pca->n_samples;
    int n = pca->n_features;
    int k = pca->n_components;

    double* centered = (double*)safe_malloc(m * n * sizeof(double));
    double* components_T = (double*)safe_malloc(n * k * sizeof(double));

    if (!centered || !components_T) {
        SAFE_FREE(centered);
        SAFE_FREE(components_T);
        return -1;
    }

    memcpy(centered, data, m * n * sizeof(double));
    center_data(centered, pca->mean, m, n);

    transpose_matrix(pca->components, components_T, k, n);
    multiply_matrices(centered, components_T, result, m, n, k);

    SAFE_FREE(centered);
    SAFE_FREE(components_T);
    return 0;
}

int pca_fit_transform(PCA* pca, const double* data, double* result) {
    if (!pca || !data || !result) {
        fprintf(stderr, "PCA: Null pointer in pca_fit_transform\n");
        return -1;
    }

    int m = pca->n_samples;
    int n = pca->n_features;
    int k = pca->n_components;

    double* centered = (double*)safe_malloc(m * n * sizeof(double));
    double* S = (double*)safe_calloc(n, sizeof(double));
    double* V = (double*)safe_calloc(n * n, sizeof(double));
    double* components_T = (double*)safe_malloc(n * k * sizeof(double));

    if (!centered || !S || !V || !components_T) {
        SAFE_FREE(centered);
        SAFE_FREE(S);
        SAFE_FREE(V);
        SAFE_FREE(components_T);
        return -1;
    }

    calculate_mean(data, pca->mean, m, n);
    memcpy(centered, data, m * n * sizeof(double));
    center_data(centered, pca->mean, m, n);

    for (int i = 0; i < n; i++) {
        V[i * n + i] = 1.0;
    }

    int ret = jacobi_svd(centered, S, V, m, n);
    if (ret != 0) {
        SAFE_FREE(centered);
        SAFE_FREE(S);
        SAFE_FREE(V);
        SAFE_FREE(components_T);
        return -1;
    }

    for (int i = 0; i < k; i++) {
        for (int j = 0; j < n; j++) {
            pca->components[i * n + j] = V[j * n + i];
        }
        pca->singular_values[i] = S[i];
    }

    double total_variance = 0;
    int min_mn = (m < n) ? m : n;
    for (int i = 0; i < min_mn; i++) {
        total_variance += S[i] * S[i];
    }

    if (total_variance > 0) {
        for (int i = 0; i < k; i++) {
            pca->explained_variance_ratio[i] = (S[i] * S[i]) / total_variance;
        }
    }

    transpose_matrix(pca->components, components_T, k, n);
    multiply_matrices(centered, components_T, result, m, n, k);

    SAFE_FREE(centered);
    SAFE_FREE(S);
    SAFE_FREE(V);
    SAFE_FREE(components_T);
    return 0;
}

void pca_get_explained_variance_ratio(const PCA* pca, double* variance) {
    if (pca && variance) {
        memcpy(variance, pca->explained_variance_ratio,
               pca->n_components * sizeof(double));
    }
}

void pca_get_mean(const PCA* pca, double* mean) {
    if (pca && mean) {
        memcpy(mean, pca->mean, pca->n_features * sizeof(double));
    }
}

int pca_read_trr_header(const char* filename, int* n_frames, int* n_atoms) {
    if (!filename || !n_frames || !n_atoms) {
        fprintf(stderr, "PCA: Null pointer in pca_read_trr_header\n");
        return -1;
    }

    FILE* fp = fopen(filename, "rb");
    if (!fp) {
        fprintf(stderr, "PCA: Cannot open file: %s\n", filename);
        return -1;
    }

    char magic_str[16];
    if (fread(magic_str, 1, 16, fp) != 16) {
        fclose(fp);
        return -1;
    }

    if (strncmp(magic_str, TRR_VERSION, 12) != 0) {
        fclose(fp);
        return -1;
    }

    int32_t magic_num;
    if (fread(&magic_num, sizeof(int32_t), 1, fp) != 1) {
        fclose(fp);
        return -1;
    }

    if (magic_num != TRR_MAGIC) {
        fclose(fp);
        return -1;
    }

    int32_t natoms, size_real;
    if (fread(&natoms, sizeof(int32_t), 1, fp) != 1 ||
        fread(&size_real, sizeof(int32_t), 1, fp) != 1) {
        fclose(fp);
        return -1;
    }

    *n_atoms = (int)natoms;

    if (fseek(fp, 0, SEEK_END) != 0) {
        fclose(fp);
        return -1;
    }

    long file_size = ftell(fp);
    if (file_size < 0) {
        fclose(fp);
        return -1;
    }

    long header_size = 16 + sizeof(int32_t) * 4;
    long frame_size = sizeof(double) + sizeof(int32_t) + (long)natoms * 3 * size_real;

    if (frame_size <= 0 || file_size < header_size) {
        *n_frames = 0;
    } else {
        *n_frames = (int)((file_size - header_size) / frame_size);
    }

    fclose(fp);
    return 0;
}

int pca_read_trr_frames(const char* filename, double* coords, int start_frame, int end_frame) {
    if (!filename || !coords || start_frame < 0 || end_frame <= start_frame) {
        fprintf(stderr, "PCA: Invalid arguments in pca_read_trr_frames\n");
        return -1;
    }

    FILE* fp = fopen(filename, "rb");
    if (!fp) {
        fprintf(stderr, "PCA: Cannot open file: %s\n", filename);
        return -1;
    }

    if (fseek(fp, 16 + sizeof(int32_t) * 2, SEEK_SET) != 0) {
        fclose(fp);
        return -1;
    }

    int32_t natoms, size_real;
    if (fread(&natoms, sizeof(int32_t), 1, fp) != 1 ||
        fread(&size_real, sizeof(int32_t), 1, fp) != 1) {
        fclose(fp);
        return -1;
    }

    long frame_header_size = sizeof(double) + sizeof(int32_t);
    long frame_coord_size = (long)natoms * 3 * size_real;
    long frame_size = frame_header_size + frame_coord_size;

    if (frame_size <= 0) {
        fclose(fp);
        return -1;
    }

    long offset = start_frame * frame_size;
    if (fseek(fp, offset, SEEK_CUR) != 0) {
        fclose(fp);
        return -1;
    }

    int n_frames = end_frame - start_frame;
    int ret = 0;

    for (int f = 0; f < n_frames; f++) {
        double time;
        int32_t step;

        if (fread(&time, sizeof(double), 1, fp) != 1 ||
            fread(&step, sizeof(int32_t), 1, fp) != 1) {
            ret = -1;
            break;
        }

        double* dst = coords + (long)f * natoms * 3;

        if (size_real == 8) {
            if (fread(dst, sizeof(double), natoms * 3, fp) != (size_t)(natoms * 3)) {
                ret = -1;
                break;
            }
        } else {
            float* tmp = (float*)safe_malloc((size_t)natoms * 3 * sizeof(float));
            if (!tmp) {
                ret = -1;
                break;
            }

            if (fread(tmp, sizeof(float), natoms * 3, fp) != (size_t)(natoms * 3)) {
                SAFE_FREE(tmp);
                ret = -1;
                break;
            }

            for (int i = 0; i < natoms * 3; i++) {
                dst[i] = (double)tmp[i];
            }

            SAFE_FREE(tmp);
        }
    }

    fclose(fp);
    return ret;
}

TSNE* tsne_create(int n_samples, int n_features, int n_components,
                   double perplexity, double learning_rate, int max_iter) {
    if (n_samples <= 0 || n_features <= 0 || n_components <= 0) {
        fprintf(stderr, "TSNE: Invalid dimensions: %d x %d -> %d\n",
                n_samples, n_features, n_components);
        return NULL;
    }

    TSNE* tsne = (TSNE*)safe_malloc(sizeof(TSNE));
    if (!tsne) return NULL;

    memset(tsne, 0, sizeof(TSNE));
    tsne->n_samples = n_samples;
    tsne->n_features = n_features;
    tsne->n_components = n_components;
    tsne->perplexity = (perplexity > 0) ? perplexity : 30.0;
    tsne->learning_rate = (learning_rate > 0) ? learning_rate : 200.0;
    tsne->max_iter = (max_iter > 0) ? max_iter : 1000;
    tsne->exaggeration_factor = 12.0;
    tsne->early_exaggeration_iter = 250;
    tsne->momentum = 0.5;
    tsne->final_momentum = 0.8;

    tsne->Y = (double*)safe_malloc(n_samples * n_components * sizeof(double));
    tsne->dY = (double*)safe_calloc(n_samples * n_components, sizeof(double));
    tsne->iY = (double*)safe_calloc(n_samples * n_components, sizeof(double));
    tsne->gains = (double*)safe_malloc(n_samples * n_components * sizeof(double));

    if (!tsne->Y || !tsne->dY || !tsne->iY || !tsne->gains) {
        tsne_free(tsne);
        return NULL;
    }

    for (int i = 0; i < n_samples * n_components; i++) {
        tsne->gains[i] = 1.0;
    }

    return tsne;
}

void tsne_free(TSNE* tsne) {
    if (tsne) {
        SAFE_FREE(tsne->Y);
        SAFE_FREE(tsne->dY);
        SAFE_FREE(tsne->iY);
        SAFE_FREE(tsne->gains);
        SAFE_FREE(tsne);
    }
}

static void tsne_compute_distances(const double* X, double* dist, int n, int d) {
    for (int i = 0; i < n; i++) {
        for (int j = 0; j < n; j++) {
            double sum = 0.0;
            for (int k = 0; k < d; k++) {
                double diff = X[i * d + k] - X[j * d + k];
                sum += diff * diff;
            }
            dist[i * n + j] = sum;
        }
    }
}

static double tsne_entropy(const double* row, int n, int exclude, double beta, double* P) {
    double sum_P = 0.0;
    for (int j = 0; j < n; j++) {
        if (j == exclude) {
            P[j] = 0.0;
        } else {
            P[j] = exp(-row[j] * beta);
            sum_P += P[j];
        }
    }

    if (sum_P < 1e-10) {
        for (int j = 0; j < n; j++) {
            if (j != exclude) P[j] = 0.0;
        }
        return 0.0;
    }

    double entropy = 0.0;
    for (int j = 0; j < n; j++) {
        if (j != exclude) {
            P[j] /= sum_P;
            if (P[j] > 1e-10) {
                entropy -= P[j] * log(P[j]);
            }
        }
    }

    return entropy;
}

static void tsne_compute_P(const double* X, double* P, int n, int d, double perplexity) {
    double* dist = (double*)safe_malloc(n * n * sizeof(double));
    double* row_P = (double*)safe_malloc(n * sizeof(double));

    if (!dist || !row_P) {
        SAFE_FREE(dist);
        SAFE_FREE(row_P);
        return;
    }

    tsne_compute_distances(X, dist, n, d);

    double log_perp = log(perplexity);
    double tol = 1e-5;

    for (int i = 0; i < n; i++) {
        double beta_min = -INFINITY;
        double beta_max = INFINITY;
        double beta = 1.0;
        int max_tries = 50;

        for (int tries = 0; tries < max_tries; tries++) {
            double entropy = tsne_entropy(&dist[i * n], n, i, beta, row_P);

            double entropy_diff = entropy - log_perp;
            if (fabs(entropy_diff) < tol) break;

            if (entropy_diff > 0) {
                beta_min = beta;
                beta = (beta_max == INFINITY) ? beta * 2 : (beta + beta_max) / 2;
            } else {
                beta_max = beta;
                beta = (beta_min == -INFINITY) ? beta / 2 : (beta + beta_min) / 2;
            }
        }

        for (int j = 0; j < n; j++) {
            P[i * n + j] = row_P[j];
        }
    }

    for (int i = 0; i < n; i++) {
        for (int j = 0; j < n; j++) {
            if (i == j) {
                P[i * n + j] = 0.0;
            } else {
                double sym = (P[i * n + j] + P[j * n + i]) / (2.0 * n);
                P[i * n + j] = sym;
            }
        }
    }

    SAFE_FREE(dist);
    SAFE_FREE(row_P);
}

static void tsne_compute_Q(const double* Y, double* Q, int n, int d) {
    double* dist = (double*)safe_malloc(n * n * sizeof(double));
    if (!dist) return;

    for (int i = 0; i < n; i++) {
        for (int j = 0; j < n; j++) {
            double sum = 1.0;
            for (int k = 0; k < d; k++) {
                double diff = Y[i * d + k] - Y[j * d + k];
                sum += diff * diff;
            }
            dist[i * n + j] = 1.0 / sum;
        }
        dist[i * n + i] = 0.0;
    }

    double sum_Q = 0.0;
    for (int i = 0; i < n * n; i++) {
        sum_Q += dist[i];
    }

    if (sum_Q > 0) {
        for (int i = 0; i < n * n; i++) {
            Q[i] = dist[i] / sum_Q;
        }
    }

    SAFE_FREE(dist);
}

static void tsne_compute_gradient(const double* P, const double* Y, const double* Q,
                                  double* dY, int n, int d) {
    memset(dY, 0, n * d * sizeof(double));

    for (int i = 0; i < n; i++) {
        for (int j = 0; j < n; j++) {
            if (i == j) continue;

            double pq = P[i * n + j] - Q[i * n + j];
            double dist = 1.0;
            for (int k = 0; k < d; k++) {
                double diff = Y[i * d + k] - Y[j * d + k];
                dist += diff * diff;
            }

            double factor = pq / dist;
            for (int k = 0; k < d; k++) {
                dY[i * d + k] += 4.0 * (Y[i * d + k] - Y[j * d + k]) * factor;
            }
        }
    }
}

int tsne_fit_transform(TSNE* tsne, const double* data, double* result) {
    if (!tsne || !data || !result) {
        fprintf(stderr, "TSNE: Null pointer in tsne_fit_transform\n");
        return -1;
    }

    int n = tsne->n_samples;
    int d = tsne->n_features;
    int ndim = tsne->n_components;

    fprintf(stderr, "TSNE: Starting t-SNE with %d samples, %d features -> %d dimensions\n",
            n, d, ndim);

    double* P = (double*)safe_calloc(n * n, sizeof(double));
    double* Q = (double*)safe_calloc(n * n, sizeof(double));

    if (!P || !Q) {
        SAFE_FREE(P);
        SAFE_FREE(Q);
        return -1;
    }

    fprintf(stderr, "TSNE: Computing similarity matrix...\n");
    tsne_compute_P(data, P, n, d, tsne->perplexity);

    double sum_P = 0;
    for (int i = 0; i < n * n; i++) {
        sum_P += P[i];
    }
    fprintf(stderr, "TSNE: P sum = %.6f\n", sum_P);

    srand48(time(NULL));
    for (int i = 0; i < n * ndim; i++) {
        tsne->Y[i] = (drand48() - 0.5) * 0.0001;
    }

    fprintf(stderr, "TSNE: Starting optimization (%d iterations)...\n", tsne->max_iter);

    for (int iter = 0; iter < tsne->max_iter; iter++) {
        double exaggeration = (iter < tsne->early_exaggeration_iter) ?
                              tsne->exaggeration_factor : 1.0;
        double momentum = (iter < tsne->early_exaggeration_iter) ?
                         tsne->momentum : tsne->final_momentum;

        tsne_compute_Q(tsne->Y, Q, n, ndim);
        tsne_compute_gradient(P, tsne->Y, Q, tsne->dY, n, ndim);

        double grad_norm = 0;
        for (int i = 0; i < n * ndim; i++) {
            if (exaggeration > 1.0) {
                tsne->dY[i] *= exaggeration;
            }

            if ((tsne->dY[i] > 0) != (tsne->iY[i] > 0)) {
                tsne->gains[i] += 0.2;
            } else {
                tsne->gains[i] *= 0.8;
            }
            if (tsne->gains[i] < 0.01) tsne->gains[i] = 0.01;

            tsne->iY[i] = momentum * tsne->iY[i] -
                          tsne->learning_rate * tsne->gains[i] * tsne->dY[i];
            tsne->Y[i] += tsne->iY[i];

            grad_norm += tsne->dY[i] * tsne->dY[i];
        }

        if (iter % 100 == 0) {
            double KL = 0;
            for (int i = 0; i < n * n; i++) {
                if (P[i] > 1e-10 && Q[i] > 1e-10) {
                    KL += P[i] * log(P[i] / Q[i]);
                }
            }
            fprintf(stderr, "TSNE: Iteration %d, KL divergence = %.6f, grad_norm = %.6f\n",
                    iter, KL, sqrt(grad_norm));
        }
    }

    fprintf(stderr, "TSNE: Optimization completed\n");

    double mean[ndim];
    memset(mean, 0, ndim * sizeof(double));
    for (int i = 0; i < n; i++) {
        for (int k = 0; k < ndim; k++) {
            mean[k] += tsne->Y[i * ndim + k];
        }
    }
    for (int k = 0; k < ndim; k++) {
        mean[k] /= n;
    }

    double std[ndim];
    memset(std, 0, ndim * sizeof(double));
    for (int i = 0; i < n; i++) {
        for (int k = 0; k < ndim; k++) {
            double diff = tsne->Y[i * ndim + k] - mean[k];
            std[k] += diff * diff;
        }
    }
    for (int k = 0; k < ndim; k++) {
        std[k] = sqrt(std[k] / n);
        if (std[k] < 1e-10) std[k] = 1.0;
    }

    for (int i = 0; i < n; i++) {
        for (int k = 0; k < ndim; k++) {
            result[i * ndim + k] = (tsne->Y[i * ndim + k] - mean[k]) / std[k];
        }
    }

    SAFE_FREE(P);
    SAFE_FREE(Q);
    return 0;
}

int tsne_get_embedding(const TSNE* tsne, double* result) {
    if (!tsne || !result || !tsne->Y) {
        return -1;
    }
    memcpy(result, tsne->Y, tsne->n_samples * tsne->n_components * sizeof(double));
    return 0;
}
