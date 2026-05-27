import axios from 'axios'

const api = axios.create({
  baseURL: '/api',
  timeout: 300000
})

export const uploadFile = (file, onProgress) => {
  const formData = new FormData()
  formData.append('file', file)
  return api.post('/trajectory/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
    onUploadProgress: onProgress
  })
}

export const getMetadata = (filePath) => {
  return api.get('/trajectory/metadata', {
    params: { filePath }
  })
}

export const analyzeTrajectory = (filePath, startFrame = 0, endFrame = -1, algorithm = 'PCA') => {
  return api.post('/trajectory/analyze', null, {
    params: { filePath, startFrame, endFrame, algorithm }
  })
}

export const getAlgorithms = () => {
  return api.get('/trajectory/algorithms')
}

export const deleteFile = (filePath) => {
  return api.delete('/trajectory/file', {
    params: { filePath }
  })
}

export const checkHealth = () => {
  return api.get('/trajectory/health')
}

export default api
