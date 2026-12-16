#!/usr/bin/env sh
# 启用仓库内置的 Git Hooks（合并/推送 main 时强制校验版本号递增）
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
REPO_ROOT=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)

cd "$REPO_ROOT"
chmod +x .githooks/_version-check.sh .githooks/pre-merge-commit .githooks/pre-push scripts/bump-version.sh scripts/setup-hooks.sh
git config core.hooksPath .githooks

echo "已启用本地 Git Hooks (core.hooksPath = .githooks)"
echo "现在向 main 合并或推送 main 时，会自动检查根目录 VERSION 是否按语义化版本号递增。"
