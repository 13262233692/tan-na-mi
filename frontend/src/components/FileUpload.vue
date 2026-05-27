<template>
  <div class="file-upload">
    <div
      class="upload-area"
      :class="{ 'drag-over': isDragOver, 'uploading': isUploading }"
      @dragover.prevent="handleDragOver"
      @dragleave.prevent="handleDragLeave"
      @drop.prevent="handleDrop"
      @click="triggerFileInput"
    >
      <input
        ref="fileInput"
        type="file"
        accept=".trr"
        style="display: none"
        @change="handleFileSelect"
      />
      <div class="upload-icon">
        <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
          <polyline points="17 8 12 3 7 8"></polyline>
          <line x1="12" y1="3" x2="12" y2="15"></line>
        </svg>
      </div>
      <div class="upload-text">
        <p v-if="!isUploading">点击或拖拽 .trr 轨迹文件到此处</p>
        <p v-else>上传中...</p>
      </div>
      <div class="upload-progress" v-if="isUploading">
        <div class="progress-bar" :style="{ width: uploadProgress + '%' }"></div>
      </div>
    </div>

    <div class="file-info" v-if="fileInfo">
      <div class="info-header">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
          <polyline points="14 2 14 8 20 8"></polyline>
        </svg>
        <span class="file-name">{{ fileInfo.fileName }}</span>
        <button class="remove-btn" @click.stop="removeFile">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <line x1="18" y1="6" x2="6" y2="18"></line>
            <line x1="6" y1="6" x2="18" y2="18"></line>
          </svg>
        </button>
      </div>
      <div class="info-details" v-if="metadata">
        <div class="detail-item">
          <span class="detail-label">帧数</span>
          <span class="detail-value">{{ metadata.numFrames }}</span>
        </div>
        <div class="detail-item">
          <span class="detail-label">原子数</span>
          <span class="detail-value">{{ metadata.numAtoms }}</span>
        </div>
        <div class="detail-item">
          <span class="detail-label">总时间</span>
          <span class="detail-value">{{ metadata.totalTime.toFixed(3) }} ns</span>
        </div>
        <div class="detail-item">
          <span class="detail-label">文件大小</span>
          <span class="detail-value">{{ formatFileSize(metadata.fileSize) }}</span>
        </div>
      </div>
      <div class="analyze-section" v-if="metadata">
        <div class="algorithm-select">
          <label>降维算法</label>
          <select v-model="selectedAlgorithm" :disabled="isAnalyzing">
            <option
              v-for="algo in algorithms"
              :key="algo.id"
              :value="algo.id"
            >
              {{ algo.name }}
            </option>
          </select>
          <div class="algorithm-desc" v-if="selectedAlgorithmInfo">
            {{ selectedAlgorithmInfo.description }}
          </div>
        </div>
        <div class="frame-range">
          <label>起始帧</label>
          <input
            type="number"
            v-model.number="startFrame"
            :min="0"
            :max="metadata.numFrames - 1"
          />
          <label>结束帧</label>
          <input
            type="number"
            v-model.number="endFrame"
            :min="startFrame"
            :max="metadata.numFrames"
          />
        </div>
        <div class="sample-warning" v-if="showSampleWarning">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"></path>
            <line x1="12" y1="9" x2="12" y2="13"></line>
            <line x1="12" y1="17" x2="12.01" y2="17"></line>
          </svg>
          <span>样本数超过 {{ selectedAlgorithmInfo?.maxSamples }}，{{ selectedAlgorithmInfo?.id }} 可能运行缓慢</span>
        </div>
        <button
          class="analyze-btn"
          :disabled="isAnalyzing"
          @click.stop="startAnalysis"
        >
          <span v-if="!isAnalyzing">开始 {{ selectedAlgorithmInfo?.name?.split(' ')[0] }} 分析</span>
          <span v-else>分析中...</span>
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, watch, computed, onMounted } from 'vue'
import { uploadFile, getMetadata, analyzeTrajectory, deleteFile, getAlgorithms } from '../api/trajectory.js'

const emit = defineEmits(['analysis-complete', 'analysis-start'])

const fileInput = ref(null)
const isDragOver = ref(false)
const isUploading = ref(false)
const uploadProgress = ref(0)
const fileInfo = ref(null)
const metadata = ref(null)
const startFrame = ref(0)
const endFrame = ref(0)
const isAnalyzing = ref(false)
const algorithms = ref([])
const selectedAlgorithm = ref('PCA')

const selectedAlgorithmInfo = computed(() => {
  return algorithms.value.find(a => a.id === selectedAlgorithm.value)
})

const showSampleWarning = computed(() => {
  if (!metadata.value || !selectedAlgorithmInfo.value) return false
  const numSamples = endFrame.value - startFrame.value
  return numSamples > selectedAlgorithmInfo.value.maxSamples
})

onMounted(async () => {
  try {
    const response = await getAlgorithms()
    algorithms.value = response.data.data
    const defaultAlgo = algorithms.value.find(a => a.default)
    if (defaultAlgo) {
      selectedAlgorithm.value = defaultAlgo.id
    }
  } catch (e) {
    console.error('Failed to load algorithms:', e)
    algorithms.value = [
      {
        id: 'PCA',
        name: 'PCA (主成分分析)',
        description: '线性降维方法，速度快，适合大样本，保留全局结构',
        maxSamples: 100000,
        default: true
      },
      {
        id: 'TSNE',
        name: 't-SNE (t分布邻域嵌入)',
        description: '非线性降维方法，保留局部结构，聚类可视化效果更好，速度较慢',
        maxSamples: 5000,
        default: false
      }
    ]
  }
})

const formatFileSize = (bytes) => {
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(2) + ' KB'
  return (bytes / (1024 * 1024)).toFixed(2) + ' MB'
}

const triggerFileInput = () => {
  if (!isUploading.value) {
    fileInput.value.click()
  }
}

const handleDragOver = () => {
  isDragOver.value = true
}

const handleDragLeave = () => {
  isDragOver.value = false
}

const handleDrop = (e) => {
  isDragOver.value = false
  const files = e.dataTransfer.files
  if (files.length > 0) {
    processFile(files[0])
  }
}

const handleFileSelect = (e) => {
  const files = e.target.files
  if (files.length > 0) {
    processFile(files[0])
  }
}

const processFile = async (file) => {
  if (!file.name.endsWith('.trr')) {
    alert('请上传 .trr 格式的轨迹文件')
    return
  }

  isUploading.value = true
  uploadProgress.value = 0

  try {
    const response = await uploadFile(file, (progressEvent) => {
      uploadProgress.value = Math.round((progressEvent.loaded / progressEvent.total) * 100)
    })

    const filePath = response.data.data.filePath
    fileInfo.value = {
      fileName: file.name,
      filePath: filePath
    }

    const metaResponse = await getMetadata(filePath)
    metadata.value = metaResponse.data.data
    endFrame.value = metadata.value.numFrames

  } catch (error) {
    console.error('File upload failed:', error)
    alert('文件上传失败: ' + (error.response?.data?.message || error.message))
  } finally {
    isUploading.value = false
  }
}

const removeFile = async () => {
  if (fileInfo.value) {
    try {
      await deleteFile(fileInfo.value.filePath)
    } catch (e) {
      console.error('Failed to delete file:', e)
    }
  }
  fileInfo.value = null
  metadata.value = null
  startFrame.value = 0
  endFrame.value = 0
}

const startAnalysis = async () => {
  if (!fileInfo.value) return

  const numSamples = endFrame.value - startFrame.value
  if (showSampleWarning.value) {
    const confirmed = confirm(
      `当前样本数 (${numSamples}) 超过 ${selectedAlgorithmInfo.value.id} 推荐上限 (${selectedAlgorithmInfo.value.maxSamples})，可能运行缓慢。是否继续？`
    )
    if (!confirmed) return
  }

  isAnalyzing.value = true
  emit('analysis-start')

  try {
    const response = await analyzeTrajectory(
      fileInfo.value.filePath,
      startFrame.value,
      endFrame.value,
      selectedAlgorithm.value
    )
    emit('analysis-complete', response.data.data)
  } catch (error) {
    console.error('Analysis failed:', error)
    alert('分析失败: ' + (error.response?.data?.message || error.message))
  } finally {
    isAnalyzing.value = false
  }
}

watch(metadata, (val) => {
  if (val) {
    endFrame.value = val.numFrames
  }
})
</script>

<style scoped>
.file-upload {
  width: 100%;
}

.upload-area {
  border: 2px dashed #3a4557;
  border-radius: 12px;
  padding: 48px 24px;
  text-align: center;
  cursor: pointer;
  transition: all 0.3s ease;
  background: #141a28;
}

.upload-area:hover,
.upload-area.drag-over {
  border-color: #4a9eff;
  background: #1a2535;
}

.upload-area.uploading {
  cursor: progress;
}

.upload-icon {
  color: #4a9eff;
  margin-bottom: 16px;
}

.upload-text p {
  color: #a0a8b8;
  font-size: 14px;
  margin: 0;
}

.upload-progress {
  margin-top: 20px;
  height: 4px;
  background: #2a3444;
  border-radius: 2px;
  overflow: hidden;
}

.progress-bar {
  height: 100%;
  background: linear-gradient(90deg, #4a9eff, #7cb7ff);
  transition: width 0.3s ease;
}

.file-info {
  margin-top: 16px;
  background: #141a28;
  border: 1px solid #2a3444;
  border-radius: 8px;
  padding: 16px;
}

.info-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.info-header svg {
  color: #4a9eff;
  flex-shrink: 0;
}

.file-name {
  flex: 1;
  color: #e4e6eb;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.remove-btn {
  background: none;
  border: none;
  color: #707888;
  cursor: pointer;
  padding: 4px;
  border-radius: 4px;
  transition: all 0.2s;
}

.remove-btn:hover {
  color: #ff6b6b;
  background: #2a1a1a;
}

.info-details {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12px;
  padding: 12px;
  background: #0f141f;
  border-radius: 6px;
  margin-bottom: 16px;
}

.detail-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.detail-label {
  color: #707888;
  font-size: 12px;
}

.detail-value {
  color: #e4e6eb;
  font-size: 14px;
  font-family: monospace;
}

.analyze-section {
  border-top: 1px solid #2a3444;
  padding-top: 16px;
}

.algorithm-select {
  margin-bottom: 16px;
}

.algorithm-select label {
  display: block;
  color: #a0a8b8;
  font-size: 13px;
  margin-bottom: 8px;
}

.algorithm-select select {
  width: 100%;
  padding: 10px 12px;
  background: #0f141f;
  border: 1px solid #2a3444;
  border-radius: 6px;
  color: #e4e6eb;
  font-size: 14px;
  cursor: pointer;
  appearance: none;
  background-image: url("data:image/svg+xml;charset=UTF-8,%3csvg xmlns='http://www.w3.org/2000/svg' width='12' height='12' viewBox='0 0 12 12'%3e%3cpath fill='%23a0a8b8' d='M6 8L1 3h10z'/%3e%3c/svg%3e");
  background-repeat: no-repeat;
  background-position: right 12px center;
  padding-right: 36px;
}

.algorithm-select select:focus {
  outline: none;
  border-color: #4a9eff;
}

.algorithm-select select:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.algorithm-desc {
  margin-top: 8px;
  padding: 10px 12px;
  background: #0f141f;
  border-radius: 6px;
  color: #707888;
  font-size: 12px;
  line-height: 1.5;
}

.frame-range {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.frame-range label {
  color: #a0a8b8;
  font-size: 13px;
}

.frame-range input[type="number"] {
  width: 100px;
  padding: 8px 12px;
  background: #0f141f;
  border: 1px solid #2a3444;
  border-radius: 6px;
  color: #e4e6eb;
  font-size: 14px;
  font-family: monospace;
}

.frame-range input[type="number"]:focus {
  outline: none;
  border-color: #4a9eff;
}

.sample-warning {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 12px;
  background: rgba(255, 193, 7, 0.1);
  border: 1px solid rgba(255, 193, 7, 0.3);
  border-radius: 6px;
  margin-bottom: 16px;
}

.sample-warning svg {
  color: #ffc107;
  flex-shrink: 0;
  margin-top: 1px;
}

.sample-warning span {
  color: #ffc107;
  font-size: 12px;
  line-height: 1.5;
}

.analyze-btn {
  width: 100%;
  padding: 12px 24px;
  background: linear-gradient(135deg, #4a9eff, #3a7ecf);
  border: none;
  border-radius: 8px;
  color: white;
  font-size: 14px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.3s ease;
}

.analyze-btn:hover:not(:disabled) {
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(74, 158, 255, 0.3);
}

.analyze-btn:disabled {
  opacity: 0.6;
  cursor: progress;
}
</style>
