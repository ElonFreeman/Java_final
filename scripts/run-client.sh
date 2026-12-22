#!/usr/bin/env bash
# 启动命令行客户端；可选参数：服务端主机 端口（默认 127.0.0.1 9527）
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
JAR="${ROOT_DIR}/target/lab-reservation.jar"
if [ ! -f "${JAR}" ]; then
  echo "未找到 ${JAR}，请先在项目根目录执行：mvn clean package"
  exit 1
fi
exec java -cp "${JAR}" edu.cjsy.labres.client.ClientMain "$@"
