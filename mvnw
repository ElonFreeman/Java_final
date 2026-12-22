#!/usr/bin/env bash
# 项目自带 Maven 启动脚本。
# 本机默认的 java 是 25 的 JRE（没有 javac），直接用系统 mvn 编译会在 release=17 上报错，
# 因此这里固定用 JDK 27 作为 JAVA_HOME，再调用本机已解压的 Maven 3.9.9。
# 换机器时可用环境变量 LABRES_JAVA_HOME / LABRES_MAVEN_HOME 覆盖。
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

JAVA_HOME_DIR="${LABRES_JAVA_HOME:-/usr/lib/jvm/java-27}"
if [ ! -x "${JAVA_HOME_DIR}/bin/javac" ]; then
  echo "未找到可用的 JDK（需要 bin/javac）：${JAVA_HOME_DIR}" >&2
  echo "可通过环境变量 LABRES_JAVA_HOME 指定 JDK 17+ 的安装目录。" >&2
  exit 1
fi
export JAVA_HOME="${JAVA_HOME_DIR}"

MAVEN_HOME_DIR="${LABRES_MAVEN_HOME:-${HOME}/.local/opt/apache-maven-3.9.9}"
if [ -x "${MAVEN_HOME_DIR}/bin/mvn" ]; then
  exec "${MAVEN_HOME_DIR}/bin/mvn" "$@"
fi

# 备用：若已设置 LABRES_MAVEN_HOME 之外还想用 PATH 里的 mvn
if command -v mvn >/dev/null 2>&1; then
  exec mvn "$@"
fi

echo "未找到 Maven：${MAVEN_HOME_DIR}/bin/mvn" >&2
echo "请安装 Maven 3.8+，或通过环境变量 LABRES_MAVEN_HOME 指定其安装目录。" >&2
exit 1
