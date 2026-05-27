# 轨迹分析可视化系统

基于 Spring Boot + Vue3 + WebGL + JNI 的分子轨迹分析三维可视化平台。

## 系统架构

```
┌─────────────────┐     HTTP/REST     ┌─────────────────┐     JNA     ┌─────────────────┐
│   Vue3 前端     │ ────────────────▶ │ Spring Boot 后端│ ───────────▶ │  C 语言 PCA 库  │
│  (WebGL 绘图)   │ ◀──────────────── │  (REST API)     │ ◀─────────── │  (TRR 读取)     │
└─────────────────┘                    └─────────────────┘             └─────────────────┘
```

## 功能特性

- **TRR 文件上传**: 支持 GROMACS .trr 格式轨迹文件上传
- **元数据解析**: 自动解析帧数、原子数、时间步长等信息
- **PCA 降维计算**: 通过 JNI 调用高性能 C 语言实现的 PCA 算法
- **三维可视化**: 使用 Three.js WebGL 绘制三维散点分布图
- **交互控制**: 支持旋转、缩放、平移等三维交互操作

## 目录结构

```
tan-na-mi/
├── backend/                    # Spring Boot 后端
│   ├── pom.xml                # Maven 配置
│   ├── native/                # C 语言原生库
│   │   ├── pca.h             # PCA 库头文件
│   │   ├── pca.c             # PCA 库实现
│   │   └── Makefile          # 构建脚本
│   └── src/main/java/
│       └── com/tannami/trajectory/
│           ├── TrajectoryAnalysisApplication.java
│           ├── config/       # 配置类
│           ├── controller/   # REST API 控制器
│           ├── dto/          # 数据传输对象
│           ├── exception/    # 异常处理
│           ├── jna/          # JNA 接口
│           └── service/      # 业务逻辑服务
└── frontend/                  # Vue3 前端
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── components/       # Vue 组件
        ├── api/              # API 调用
        └── App.vue           # 主应用组件
```

## 快速开始

### 1. 构建 C 语言原生库

```bash
cd backend/native
make
```

这将生成 `libpca.so` (Linux) 或 `libpca.dylib` (macOS)。

### 2. 启动后端服务

```bash
cd backend
mvn spring-boot:run
```

后端服务将在 `http://localhost:8080/api` 启动。

### 3. 启动前端开发服务器

```bash
cd frontend
npm install
npm run dev
```

前端服务将在 `http://localhost:5173` 启动。

## API 接口

### 上传文件

```
POST /api/trajectory/upload
Content-Type: multipart/form-data

参数: file (TRR 文件)
返回: { success, data: { filePath } }
```

### 获取元数据

```
GET /api/trajectory/metadata?filePath={path}
返回: { success, data: TrajectoryMetadata }
```

### 执行 PCA 分析

```
POST /api/trajectory/analyze?filePath={path}&startFrame=0&endFrame=-1
返回: { success, data: PCAResult }
```

### 删除文件

```
DELETE /api/trajectory/file?filePath={path}
返回: { success, message }
```

### 健康检查

```
GET /api/trajectory/health
返回: { success, message }
```

## 数据格式

### TrajectoryMetadata

```json
{
  "fileName": "trajectory.trr",
  "fileSize": 1048576,
  "numFrames": 1000,
  "numAtoms": 100,
  "totalTime": 1.0,
  "timeStep": 0.001
}
```

### PCAResult

```json
{
  "numFrames": 1000,
  "numAtoms": 100,
  "targetDimensions": 3,
  "reducedData": [[x1, y1, z1], [x2, y2, z2], ...],
  "explainedVariance": [0.6, 0.25, 0.1],
  "mean": [mean1, mean2, ...]
}
```

## 技术栈

### 后端
- Spring Boot 3.2.0
- Java 17
- JNA (Java Native Access) 5.14.0
- Lombok

### 前端
- Vue 3.4
- Vite 5.0
- Three.js 0.160
- Axios 1.6

### 原生库
- C99
- BLAS/LAPACK (可选，用于高性能 SVD)

## 性能优化

- 使用 JNA 而非传统 JNI，简化原生库调用
- C 语言实现的 PCA 使用 Jacobi 迭代法进行 SVD 分解
- 支持分帧读取大型 TRR 文件，避免内存溢出
- WebGL 使用 BufferGeometry 进行高效点渲染

## 注意事项

1. 确保原生库路径正确，可通过 `java.library.path` 指定
2. 大型 TRR 文件建议使用分帧处理
3. 上传文件大小限制默认为 200MB，可在配置中调整
4. 首次运行需要编译 C 语言原生库

## 开发计划

- [ ] 支持更多轨迹格式 (XTC, DCD, etc.)
- [ ] 添加更多降维算法 (t-SNE, UMAP)
- [ ] 支持轨迹动画播放
- [ ] 添加数据导出功能
- [ ] 支持并行计算加速
