#!/usr/bin/env bash
# 启动 TCP 服务端；可选参数：端口（默认读取 app.properties / 环境变量 LABRES_SERVER_PORT）
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
JAR="${ROOT_DIR}/target/lab-reservation.jar"
if [ ! -f "${JAR}" ]; then
  echo "未找到 ${JAR}，请先在项目根目录执行：mvn clean package"
  exit 1
fi
exec java -cp "${JAR}" edu.cjsy.labres.server.ServerMain "$@"
