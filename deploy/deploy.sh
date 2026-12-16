#!/usr/bin/env bash
# ==============================================================================
# DigiLedger 一键部署脚本（Linux / macOS）
#
# 用途：
#   拉取当前分支最新代码，按 deploy/ 模板准备本地 config.env 与
#   docker-compose.yml，并通过 Docker Compose 构建并启动后端与前端容器。
#
# 用法：
#   ./deploy/deploy.sh [--force]
#
# 参数：
#   --force  无条件重建并重启服务（跳过交互式确认；首次部署或自动化场景推荐使用）
#
# 默认行为：
#   1. 校验本地无未提交的已跟踪修改，并执行 git pull --ff-only。
#   2. 若 deploy/config.env 不存在：
#      - 优先检测旧版遗留的 deploy/v2/config.env，若存在则自动复制到
#        deploy/config.env（保留原有凭据与配置，不删除原文件）；
#      - 否则从 deploy/config.env.template 生成新配置。
#   3. 每次部署都会按 deploy/docker-compose.template.yml 刷新本地
#      deploy/docker-compose.yml，保证编排变更自动生效。
# ==============================================================================
set -euo pipefail

FORCE=false
if [[ "${1:-}" == "--force" ]]; then
  FORCE=true
  shift
fi

if [[ $# -gt 0 ]]; then
  echo "Usage: $0 [--force]" >&2
  exit 2
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
DEPLOY_DIR="$SCRIPT_DIR"
CONFIG_FILE="$DEPLOY_DIR/config.env"
CONFIG_TEMPLATE="$DEPLOY_DIR/config.env.template"
LEGACY_V2_CONFIG="$DEPLOY_DIR/v2/config.env"
COMPOSE_FILE="$DEPLOY_DIR/docker-compose.yml"
COMPOSE_TEMPLATE="$DEPLOY_DIR/docker-compose.template.yml"

if [[ ! -f "$CONFIG_TEMPLATE" || ! -f "$COMPOSE_TEMPLATE" ]]; then
  echo "Deployment templates in $DEPLOY_DIR were not found." >&2
  exit 1
fi

if ! command -v docker >/dev/null 2>&1 || ! docker compose version >/dev/null 2>&1; then
  echo "Docker Compose v2 is required." >&2
  exit 1
fi

ensure_local_files() {
  if [[ ! -f "$CONFIG_FILE" ]]; then
    if [[ -f "$LEGACY_V2_CONFIG" ]]; then
      cp "$LEGACY_V2_CONFIG" "$CONFIG_FILE"
      echo "Detected legacy $LEGACY_V2_CONFIG; copied it to $CONFIG_FILE to preserve existing settings."
      echo "Original $LEGACY_V2_CONFIG was kept untouched; remove it manually after verifying the new deployment."
    else
      cp "$CONFIG_TEMPLATE" "$CONFIG_FILE"
      echo "Created $CONFIG_FILE. Review its passwords and public URLs before exposing the service."
    fi
  fi
  if [[ ! -f "$COMPOSE_FILE" ]]; then
    cp "$COMPOSE_TEMPLATE" "$COMPOSE_FILE"
    echo "Created $COMPOSE_FILE from its committed template."
  elif ! cmp -s "$COMPOSE_TEMPLATE" "$COMPOSE_FILE"; then
    cp "$COMPOSE_TEMPLATE" "$COMPOSE_FILE"
    echo "Refreshed $COMPOSE_FILE from its committed template."
  fi
}

deploy() {
  ensure_local_files
  docker compose --env-file "$CONFIG_FILE" -f "$COMPOSE_FILE" up --build --detach --remove-orphans
  echo "Deployment complete. Open the URL configured by APP_PORT in $CONFIG_FILE."
}

cd "$ROOT_DIR"
if [[ -n "$(git status --porcelain --untracked-files=no)" ]]; then
  echo "Tracked local changes are present; commit or stash them before running deployment." >&2
  exit 1
fi

BEFORE="$(git rev-parse HEAD)"
echo "Updating source code..."
git pull --ff-only
AFTER="$(git rev-parse HEAD)"

if [[ "$FORCE" == true ]]; then
  deploy
else
  if [[ "$BEFORE" != "$AFTER" ]]; then
    echo "Source code was updated ($(git rev-list --count "$BEFORE..$AFTER") commit(s))."
  else
    echo "Already up to date; no Git updates were found."
  fi
  read -r -p "Redeploy now? [Y/n] " REPLY
  if [[ ! "$REPLY" =~ ^[Nn]$ ]]; then
    deploy
  else
    echo "Redeployment skipped. Run $0 --force when ready."
  fi
fi
