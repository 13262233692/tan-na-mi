#!/bin/bash

echo "=== 启动轨迹分析可视化系统 ==="

echo ""
echo "检查原生库..."
if [ ! -f "backend/native/libpca.dylib" ] && [ ! -f "backend/native/libpca.so" ]; then
    echo "原生库不存在，开始构建..."
    cd backend/native
    make
    cd ../..
fi

echo ""
echo "启动后端服务 (端口 8080)..."
cd backend
mvn spring-boot:run -Dspring-boot.run.jvmArguments="-Djava.library.path=./native" &
BACKEND_PID=$!
echo "后端 PID: $BACKEND_PID"

cd ..

echo ""
echo "等待后端启动..."
sleep 10

echo ""
echo "启动前端服务 (端口 5173)..."
cd frontend
npm run dev &
FRONTEND_PID=$!
echo "前端 PID: $FRONTEND_PID"

echo ""
echo "=== 服务已启动 ==="
echo "后端 API: http://localhost:8080/api"
echo "前端界面: http://localhost:5173"
echo ""
echo "按 Ctrl+C 停止所有服务"

trap "kill $BACKEND_PID $FRONTEND_PID; exit" INT

wait
