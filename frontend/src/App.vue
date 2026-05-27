<template>
  <div class="app">
    <header class="app-header">
      <div class="header-content">
        <h1 class="app-title">
          <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <circle cx="12" cy="12" r="10"></circle>
            <circle cx="12" cy="12" r="3"></circle>
            <line x1="21.17" y1="8" x2="12" y2="8"></line>
            <line x1="3.95" y1="6.06" x2="8.54" y2="14"></line>
            <line x1="10.88" y1="21.94" x2="15.46" y2="14"></line>
          </svg>
          轨迹分析可视化系统
        </h1>
        <p class="app-subtitle">基于 PCA / t-SNE 降维的分子轨迹三维可视化平台</p>
      </div>
    </header>

    <main class="app-main">
      <div class="content-wrapper">
        <aside class="sidebar">
          <FileUpload
            @analysis-start="handleAnalysisStart"
            @analysis-complete="handleAnalysisComplete"
          />

          <div class="analysis-results" v-if="pcaResult">
            <h3>分析结果</h3>
            <div class="result-item algorithm-badge">
              <span class="result-label">使用算法</span>
              <span class="result-value algorithm-tag">
                {{ pcaResult.algorithm || 'PCA' }}
              </span>
            </div>
            <div class="result-item">
              <span class="result-label">帧数</span>
              <span class="result-value">{{ pcaResult.numFrames }}</span>
            </div>
            <div class="result-item">
              <span class="result-label">原子数</span>
              <span class="result-value">{{ pcaResult.numAtoms }}</span>
            </div>
            <div class="result-item">
              <span class="result-label">降维维度</span>
              <span class="result-value">{{ pcaResult.targetDimensions }}</span>
            </div>
            <div class="result-item variance" v-if="pcaResult.algorithm === 'PCA' && pcaResult.explainedVariance">
              <span class="result-label">方差解释率</span>
              <div class="variance-list">
                <div
                  v-for="(v, i) in pcaResult.explainedVariance"
                  :key="i"
                  class="variance-item"
                >
                  <span class="variance-label">PC{{ i + 1 }}</span>
                  <div class="variance-bar">
                    <div
                      class="variance-fill"
                      :style="{ width: (v * 100) + '%' }"
                    ></div>
                  </div>
                  <span class="variance-value">{{ (v * 100).toFixed(2) }}%</span>
                </div>
              </div>
            </div>
            <div class="result-item" v-if="pcaResult.algorithm === 'PCA'">
              <span class="result-label">累计方差</span>
              <span class="result-value highlight">
                {{ (totalVariance * 100).toFixed(2) }}%
              </span>
            </div>
            <div class="result-item" v-if="pcaResult.algorithm === 't-SNE'">
              <span class="result-label">算法说明</span>
              <span class="result-value tsne-note">
                t-SNE 保留局部结构，更适合发现聚类
              </span>
            </div>
          </div>
        </aside>

        <section class="viewer-section">
          <div class="viewer-header">
            <h2>三维散点图</h2>
            <div class="viewer-tip" v-if="!pcaResult">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <circle cx="12" cy="12" r="10"></circle>
                <line x1="12" y1="16" x2="12" y2="12"></line>
                <line x1="12" y1="8" x2="12.01" y2="8"></line>
              </svg>
              上传 .trr 文件并开始分析以查看结果
            </div>
            <div class="viewer-tip loading" v-if="isAnalyzing">
              <svg class="spinner" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <circle cx="12" cy="12" r="10"></circle>
                <path d="M12 2a10 10 0 0 1 10 10"></path>
              </svg>
              正在进行 PCA 分析...
            </div>
          </div>
          <div class="viewer-container">
            <Scatter3D v-if="pcaResult" :data="pcaResult.reducedData" />
            <div v-else class="empty-viewer">
              <svg width="64" height="64" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
                <circle cx="12" cy="12" r="2"></circle>
                <circle cx="5" cy="5" r="1.5"></circle>
                <circle cx="19" cy="5" r="1.5"></circle>
                <circle cx="5" cy="19" r="1.5"></circle>
                <circle cx="19" cy="19" r="1.5"></circle>
                <line x1="6.5" y1="6.5" x2="10.5" y2="10.5"></line>
                <line x1="17.5" y1="6.5" x2="13.5" y2="10.5"></line>
                <line x1="6.5" y1="17.5" x2="10.5" y2="13.5"></line>
                <line x1="17.5" y1="17.5" x2="13.5" y2="13.5"></line>
              </svg>
              <p v-if="!isAnalyzing">暂无数据，请上传轨迹文件</p>
              <p v-else>正在分析数据，请稍候...</p>
            </div>
          </div>
        </section>
      </div>
    </main>

    <footer class="app-footer">
      <p>Spring Boot + Vue3 + WebGL + JNI | Trajectory Analysis System</p>
    </footer>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import FileUpload from './components/FileUpload.vue'
import Scatter3D from './components/Scatter3D.vue'

const pcaResult = ref(null)
const isAnalyzing = ref(false)

const totalVariance = computed(() => {
  if (!pcaResult.value?.explainedVariance) return 0
  return pcaResult.value.explainedVariance.reduce((a, b) => a + b, 0)
})

const handleAnalysisStart = () => {
  isAnalyzing.value = true
}

const handleAnalysisComplete = (data) => {
  pcaResult.value = data
  isAnalyzing.value = false
}
</script>

<style scoped>
.app {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.app-header {
  background: linear-gradient(135deg, #1a2535 0%, #0f141f 100%);
  border-bottom: 1px solid #2a3444;
  padding: 24px 32px;
}

.header-content {
  max-width: 1600px;
  margin: 0 auto;
}

.app-title {
  display: flex;
  align-items: center;
  gap: 12px;
  color: #4a9eff;
  font-size: 24px;
  font-weight: 600;
  margin: 0 0 8px 0;
}

.app-title svg {
  color: #4a9eff;
}

.app-subtitle {
  color: #707888;
  font-size: 14px;
  margin: 0;
}

.app-main {
  flex: 1;
  padding: 32px;
}

.content-wrapper {
  max-width: 1600px;
  margin: 0 auto;
  display: grid;
  grid-template-columns: 380px 1fr;
  gap: 24px;
  height: calc(100vh - 200px);
  min-height: 600px;
}

.sidebar {
  display: flex;
  flex-direction: column;
  gap: 24px;
  overflow-y: auto;
}

.analysis-results {
  background: #141a28;
  border: 1px solid #2a3444;
  border-radius: 8px;
  padding: 20px;
}

.analysis-results h3 {
  color: #e4e6eb;
  font-size: 16px;
  font-weight: 600;
  margin: 0 0 16px 0;
  padding-bottom: 12px;
  border-bottom: 1px solid #2a3444;
}

.result-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.result-item.variance {
  flex-direction: column;
  align-items: flex-start;
  gap: 12px;
}

.result-label {
  color: #707888;
  font-size: 13px;
}

.result-value {
  color: #e4e6eb;
  font-size: 14px;
  font-weight: 500;
  font-family: monospace;
}

.result-value.highlight {
  color: #4ade80;
}

.algorithm-badge {
  padding-bottom: 12px;
  border-bottom: 1px solid #2a3444;
  margin-bottom: 16px;
}

.algorithm-tag {
  display: inline-block;
  padding: 4px 12px;
  background: linear-gradient(135deg, #4a9eff, #3a7ecf);
  border-radius: 12px;
  font-size: 12px !important;
  font-weight: 500;
  color: white !important;
}

.tsne-note {
  font-size: 12px !important;
  color: #a78bfa !important;
  font-family: system-ui, -apple-system, sans-serif !important;
}

.variance-list {
  width: 100%;
}

.variance-item {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}

.variance-item:last-child {
  margin-bottom: 0;
}

.variance-label {
  width: 40px;
  color: #a0a8b8;
  font-size: 12px;
  font-family: monospace;
}

.variance-bar {
  flex: 1;
  height: 6px;
  background: #0f141f;
  border-radius: 3px;
  overflow: hidden;
}

.variance-fill {
  height: 100%;
  background: linear-gradient(90deg, #4a9eff, #7cb7ff);
  border-radius: 3px;
  transition: width 0.5s ease;
}

.variance-value {
  width: 60px;
  text-align: right;
  color: #a0a8b8;
  font-size: 12px;
  font-family: monospace;
}

.viewer-section {
  display: flex;
  flex-direction: column;
  gap: 16px;
  height: 100%;
}

.viewer-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.viewer-header h2 {
  color: #e4e6eb;
  font-size: 18px;
  font-weight: 600;
  margin: 0;
}

.viewer-tip {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #707888;
  font-size: 13px;
}

.viewer-tip.loading {
  color: #4a9eff;
}

.spinner {
  animation: spin 1s linear infinite;
}

@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

.viewer-container {
  flex: 1;
  background: #141a28;
  border: 1px solid #2a3444;
  border-radius: 8px;
  overflow: hidden;
  min-height: 500px;
}

.empty-viewer {
  height: 100%;
  min-height: 500px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  color: #3a4557;
}

.empty-viewer svg {
  opacity: 0.5;
}

.empty-viewer p {
  margin: 0;
  font-size: 14px;
}

.app-footer {
  background: #0f141f;
  border-top: 1px solid #2a3444;
  padding: 16px 32px;
  text-align: center;
}

.app-footer p {
  color: #505868;
  font-size: 12px;
  margin: 0;
}

@media (max-width: 1200px) {
  .content-wrapper {
    grid-template-columns: 1fr;
    height: auto;
  }

  .sidebar {
    overflow-y: visible;
  }

  .viewer-container {
    min-height: 600px;
  }
}
</style>
