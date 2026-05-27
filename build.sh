#!/bin/bash

set -e

echo "=== 构建轨迹分析可视化系统 ==="

echo ""
echo "1. 构建 C 语言原生库..."
cd backend/native
make clean
make
cd ../..

echo ""
echo "2. 构建 Spring Boot 后端..."
cd backend
mvn clean package -DskipTests
cd ..

echo ""
echo "3. 安装前端依赖..."
cd frontend
npm install
npm run build
cd ..

echo ""
echo "=== 构建完成 ==="
echo ""
echo "运行方式:"
echo "  后端: cd backend && java -Djava.library.path=./native -jar target/trajectory-analysis-1.0.0.jar"
echo "  前端: cd frontend && npm run dev"
