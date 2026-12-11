#!/usr/bin/env bash

set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
FRONTEND_DIR="$ROOT_DIR/frontend"
RUN_DIR="$ROOT_DIR/target/run"
ENV_FILE="$ROOT_DIR/.env.startup"
BACKEND_LOG="$RUN_DIR/backend.log"
FRONTEND_LOG="$RUN_DIR/frontend.log"
BACKEND_PID_FILE="$RUN_DIR/backend.pid"
FRONTEND_PID_FILE="$RUN_DIR/frontend.pid"
BACKEND_PORT="${SERVER_PORT:-8081}"
FRONTEND_PORT="${VITE_PORT:-5173}"
STARTED_BACKEND=0

require_command() {
  if ! command -v "$1" >/dev/null 2>&1; then
    echo "缺少命令: $1"
    exit 1
  fi
}

check_port_free() {
  local port="$1"
  if command -v lsof >/dev/null 2>&1 && lsof -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
    echo "端口 $port 已被占用，请先释放后再启动。"
    exit 1
  fi
}

check_service_port() {
  local name="$1"
  local port="$2"
  if command -v nc >/dev/null 2>&1; then
    if nc -z localhost "$port" >/dev/null 2>&1; then
      echo "$name 已就绪: localhost:$port"
    else
      echo "警告: $name 未监听 localhost:$port，应用可能启动失败。"
    fi
  fi
}

cleanup_pid_file() {
  local pid_file="$1"
  if [ -f "$pid_file" ]; then
    local pid
    pid="$(cat "$pid_file")"
    if ! kill -0 "$pid" >/dev/null 2>&1; then
      rm -f "$pid_file"
    fi
  fi
}

start_backend() {
  nohup ./mvnw spring-boot:run >"$BACKEND_LOG" 2>&1 &
  echo $! >"$BACKEND_PID_FILE"
  sleep 5

  if ! kill -0 "$(cat "$BACKEND_PID_FILE")" >/dev/null 2>&1; then
    echo "后端启动失败，日志如下:"
    tail -n 40 "$BACKEND_LOG" || true
    exit 1
  fi

  STARTED_BACKEND=1
}

start_frontend() {
  nohup npm run dev -- --host 0.0.0.0 --port "$FRONTEND_PORT" >"$FRONTEND_LOG" 2>&1 &
  echo $! >"$FRONTEND_PID_FILE"
  sleep 5

  if ! kill -0 "$(cat "$FRONTEND_PID_FILE")" >/dev/null 2>&1; then
    echo "前端启动失败，日志如下:"
    tail -n 40 "$FRONTEND_LOG" || true
    exit 1
  fi
}

require_command java
require_command node
require_command npm

if [ -f "$ENV_FILE" ]; then
  set -a
  # shellcheck disable=SC1090
  source "$ENV_FILE"
  set +a
fi

if [ ! -x "$ROOT_DIR/mvnw" ]; then
  echo "缺少可执行的 Maven Wrapper: $ROOT_DIR/mvnw"
  exit 1
fi

mkdir -p "$RUN_DIR"

cleanup_pid_file "$BACKEND_PID_FILE"
cleanup_pid_file "$FRONTEND_PID_FILE"

if [ -f "$BACKEND_PID_FILE" ] || [ -f "$FRONTEND_PID_FILE" ]; then
  echo "检测到已有启动中的进程，请先停止现有实例。"
  echo "PID 文件目录: $RUN_DIR"
  exit 1
fi

check_port_free "$BACKEND_PORT"
check_port_free "$FRONTEND_PORT"

check_service_port "MySQL" 3306
check_service_port "Redis" 6379

if [ ! -d "$FRONTEND_DIR/node_modules" ]; then
  echo "首次启动，正在安装前端依赖..."
  (
    cd "$FRONTEND_DIR"
    if [ -f package-lock.json ]; then
      npm ci
    else
      npm install
    fi
  )
fi

echo "启动后端..."
cd "$ROOT_DIR"
start_backend

echo "启动前端..."
cd "$FRONTEND_DIR"
if ! start_frontend; then
  if [ "$STARTED_BACKEND" -eq 1 ] && [ -f "$BACKEND_PID_FILE" ]; then
    kill "$(cat "$BACKEND_PID_FILE")" >/dev/null 2>&1 || true
    rm -f "$BACKEND_PID_FILE"
  fi
  exit 1
fi

echo "启动完成。"
if [ -f "$ENV_FILE" ]; then
  echo "环境文件: $ENV_FILE"
fi
echo "后端: http://localhost:$BACKEND_PORT"
echo "前端: http://localhost:$FRONTEND_PORT"
echo "后端日志: $BACKEND_LOG"
echo "前端日志: $FRONTEND_LOG"
echo "后端 PID: $(cat "$BACKEND_PID_FILE")"
echo "前端 PID: $(cat "$FRONTEND_PID_FILE")"
