<template>
  <div class="scatter-3d-container">
    <div ref="canvasContainer" class="canvas-wrapper"></div>
    <div class="controls-overlay">
      <div class="control-group">
        <label>
          <input type="checkbox" v-model="showAxes" />
          显示坐标轴
        </label>
        <label>
          <input type="checkbox" v-model="showGrid" />
          显示网格
        </label>
      </div>
      <div class="control-group">
        <label>点大小: {{ pointSize.toFixed(1) }}</label>
        <input
          type="range"
          v-model.number="pointSize"
          min="0.1"
          max="3"
          step="0.1"
        />
      </div>
      <div class="control-group">
        <label>透明度: {{ (opacity * 100).toFixed(0) }}%</label>
        <input
          type="range"
          v-model.number="opacity"
          min="0.1"
          max="1"
          step="0.05"
        />
      </div>
      <div class="control-group">
        <label>
          <input type="checkbox" v-model="autoRotate" />
          自动旋转
        </label>
      </div>
    </div>
    <div class="stats-overlay" v-if="stats">
      <div class="stat-item">
        <span class="stat-label">点数</span>
        <span class="stat-value">{{ stats.pointCount }}</span>
      </div>
      <div class="stat-item">
        <span class="stat-label">X 范围</span>
        <span class="stat-value">{{ formatRange(stats.xRange) }}</span>
      </div>
      <div class="stat-item">
        <span class="stat-label">Y 范围</span>
        <span class="stat-value">{{ formatRange(stats.yRange) }}</span>
      </div>
      <div class="stat-item">
        <span class="stat-label">Z 范围</span>
        <span class="stat-value">{{ formatRange(stats.zRange) }}</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, watch, computed } from 'vue'
import * as THREE from 'three'
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js'

const props = defineProps({
  data: {
    type: Array,
    default: () => []
  },
  colorByIndex: {
    type: Boolean,
    default: true
  }
})

const canvasContainer = ref(null)
const showAxes = ref(true)
const showGrid = ref(true)
const pointSize = ref(0.5)
const opacity = ref(0.8)
const autoRotate = ref(false)

let scene, camera, renderer, controls
let points, axesHelper, gridHelper
let animationId = null

const stats = computed(() => {
  if (!props.data || props.data.length === 0) return null
  const xs = props.data.map(p => p[0])
  const ys = props.data.map(p => p[1])
  const zs = props.data.map(p => p[2])
  return {
    pointCount: props.data.length,
    xRange: [Math.min(...xs), Math.max(...xs)],
    yRange: [Math.min(...ys), Math.max(...ys)],
    zRange: [Math.min(...zs), Math.max(...zs)]
  }
})

const formatRange = (range) => {
  return `[${range[0].toFixed(2)}, ${range[1].toFixed(2)}]`
}

const initScene = () => {
  if (!canvasContainer.value) return

  const width = canvasContainer.value.clientWidth
  const height = canvasContainer.value.clientHeight

  scene = new THREE.Scene()
  scene.background = new THREE.Color(0x0a0e17)
  scene.fog = new THREE.Fog(0x0a0e17, 100, 500)

  camera = new THREE.PerspectiveCamera(60, width / height, 0.1, 10000)
  camera.position.set(30, 20, 30)

  renderer = new THREE.WebGLRenderer({ antialias: true })
  renderer.setSize(width, height)
  renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2))
  renderer.shadowMap.enabled = true
  canvasContainer.value.appendChild(renderer.domElement)

  controls = new OrbitControls(camera, renderer.domElement)
  controls.enableDamping = true
  controls.dampingFactor = 0.05
  controls.minDistance = 1
  controls.maxDistance = 1000

  const ambientLight = new THREE.AmbientLight(0x404040, 0.5)
  scene.add(ambientLight)

  const directionalLight = new THREE.DirectionalLight(0xffffff, 1)
  directionalLight.position.set(50, 50, 50)
  directionalLight.castShadow = true
  scene.add(directionalLight)

  const pointLight = new THREE.PointLight(0x4a9eff, 0.5)
  pointLight.position.set(-30, 30, -30)
  scene.add(pointLight)

  axesHelper = new THREE.AxesHelper(20)
  scene.add(axesHelper)

  gridHelper = new THREE.GridHelper(50, 20, 0x2a3a50, 0x1a2535)
  scene.add(gridHelper)

  window.addEventListener('resize', onResize)
}

const getColor = (index, total) => {
  const hue = (index / total) * 0.7 + 0.5
  return new THREE.Color().setHSL(hue % 1, 0.8, 0.6)
}

const updatePoints = () => {
  if (!scene || !props.data || props.data.length === 0) return

  if (points) {
    scene.remove(points)
  }

  const geometry = new THREE.BufferGeometry()
  const positions = new Float32Array(props.data.length * 3)
  const colors = new Float32Array(props.data.length * 3)

  props.data.forEach((point, i) => {
    positions[i * 3] = point[0]
    positions[i * 3 + 1] = point[1]
    positions[i * 3 + 2] = point[2]

    const color = props.colorByIndex ? getColor(i, props.data.length) : new THREE.Color(0x4a9eff)
    colors[i * 3] = color.r
    colors[i * 3 + 1] = color.g
    colors[i * 3 + 2] = color.b
  })

  geometry.setAttribute('position', new THREE.BufferAttribute(positions, 3))
  geometry.setAttribute('color', new THREE.BufferAttribute(colors, 3))

  const material = new THREE.PointsMaterial({
    size: pointSize.value,
    vertexColors: true,
    transparent: true,
    opacity: opacity.value,
    sizeAttenuation: true
  })

  points = new THREE.Points(geometry, material)
  scene.add(points)

  const xs = props.data.map(p => p[0])
  const ys = props.data.map(p => p[1])
  const zs = props.data.map(p => p[2])
  const centerX = (Math.min(...xs) + Math.max(...xs)) / 2
  const centerY = (Math.min(...ys) + Math.max(...ys)) / 2
  const centerZ = (Math.min(...zs) + Math.max(...zs)) / 2
  const maxRange = Math.max(
    Math.max(...xs) - Math.min(...xs),
    Math.max(...ys) - Math.min(...ys),
    Math.max(...zs) - Math.min(...zs)
  )
  const distance = maxRange * 1.5

  camera.position.set(centerX + distance, centerY + distance, centerZ + distance)
  camera.lookAt(centerX, centerY, centerZ)
  controls.target.set(centerX, centerY, centerZ)
  controls.update()
}

const onResize = () => {
  if (!canvasContainer.value || !camera || !renderer) return
  const width = canvasContainer.value.clientWidth
  const height = canvasContainer.value.clientHeight
  camera.aspect = width / height
  camera.updateProjectionMatrix()
  renderer.setSize(width, height)
}

const animate = () => {
  animationId = requestAnimationFrame(animate)
  if (autoRotate.value && points) {
    points.rotation.y += 0.002
  }
  controls.update()
  renderer.render(scene, camera)
}

watch(showAxes, (val) => {
  if (axesHelper) axesHelper.visible = val
})

watch(showGrid, (val) => {
  if (gridHelper) gridHelper.visible = val
})

watch(pointSize, (val) => {
  if (points) points.material.size = val
})

watch(opacity, (val) => {
  if (points) points.material.opacity = val
})

watch(() => props.data, () => {
  updatePoints()
}, { deep: true })

onMounted(() => {
  initScene()
  updatePoints()
  animate()
})

onUnmounted(() => {
  window.removeEventListener('resize', onResize)
  if (animationId) {
    cancelAnimationFrame(animationId)
  }
  if (renderer) {
    renderer.dispose()
    if (canvasContainer.value && renderer.domElement) {
      canvasContainer.value.removeChild(renderer.domElement)
    }
  }
})
</script>

<style scoped>
.scatter-3d-container {
  position: relative;
  width: 100%;
  height: 100%;
  min-height: 500px;
  background: #0a0e17;
  border-radius: 8px;
  overflow: hidden;
}

.canvas-wrapper {
  width: 100%;
  height: 100%;
  min-height: 500px;
}

.controls-overlay {
  position: absolute;
  top: 16px;
  left: 16px;
  background: rgba(26, 31, 46, 0.95);
  padding: 16px;
  border-radius: 8px;
  backdrop-filter: blur(10px);
  border: 1px solid #2a3444;
  min-width: 200px;
}

.control-group {
  margin-bottom: 12px;
}

.control-group:last-child {
  margin-bottom: 0;
}

.control-group label {
  display: block;
  color: #a0a8b8;
  font-size: 12px;
  margin-bottom: 6px;
}

.control-group input[type="range"] {
  width: 100%;
  height: 4px;
  background: #2a3444;
  border-radius: 2px;
  outline: none;
  -webkit-appearance: none;
}

.control-group input[type="range"]::-webkit-slider-thumb {
  -webkit-appearance: none;
  width: 14px;
  height: 14px;
  background: #4a9eff;
  border-radius: 50%;
  cursor: pointer;
}

.control-group input[type="checkbox"] {
  margin-right: 8px;
  vertical-align: middle;
}

.stats-overlay {
  position: absolute;
  bottom: 16px;
  right: 16px;
  background: rgba(26, 31, 46, 0.95);
  padding: 12px 16px;
  border-radius: 8px;
  backdrop-filter: blur(10px);
  border: 1px solid #2a3444;
}

.stat-item {
  display: flex;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 6px;
}

.stat-item:last-child {
  margin-bottom: 0;
}

.stat-label {
  color: #707888;
  font-size: 12px;
}

.stat-value {
  color: #e4e6eb;
  font-size: 12px;
  font-family: monospace;
}
</style>
