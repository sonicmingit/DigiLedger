#!/usr/bin/env sh
# 递增并同步 DigiLedger 版本号（根 VERSION + fronten2.0/package.json + package-lock.json）
# 用法: ./scripts/bump-version.sh patch|minor|major|X.Y.Z [--force]
set -eu

if [ "$#" -lt 1 ]; then
  echo "用法: $0 <patch|minor|major|X.Y.Z> [--force]" >&2
  exit 1
fi

TARGET="$1"
FORCE="0"
if [ "${2:-}" = "--force" ]; then
  FORCE="1"
fi

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
REPO_ROOT=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
VERSION_FILE="$REPO_ROOT/VERSION"
PKG_FILE="$REPO_ROOT/fronten2.0/package.json"
LOCK_FILE="$REPO_ROOT/fronten2.0/package-lock.json"

is_semver() {
  printf '%s' "$1" | grep -Eq '^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$'
}

semver_gt() {
  awk -v a="$1" -v b="$2" 'BEGIN {
    split(a, pa, "."); split(b, pb, ".");
    for (i = 1; i <= 3; i++) {
      if (pa[i] + 0 > pb[i] + 0) exit 0;
      if (pa[i] + 0 < pb[i] + 0) exit 1;
    }
    exit 1;
  }'
}

if [ ! -f "$VERSION_FILE" ]; then
  echo "错误: 未找到版本文件 $VERSION_FILE" >&2
  exit 1
fi

CURRENT=$(tr -d '\r\n ' < "$VERSION_FILE")
if ! is_semver "$CURRENT"; then
  echo "错误: 当前 VERSION 不是合法的语义化版本号 (X.Y.Z): '$CURRENT'" >&2
  exit 1
fi

MAJOR=$(printf '%s' "$CURRENT" | cut -d. -f1)
MINOR=$(printf '%s' "$CURRENT" | cut -d. -f2)
PATCH=$(printf '%s' "$CURRENT" | cut -d. -f3)

case "$TARGET" in
  patch) NEXT="$MAJOR.$MINOR.$((PATCH + 1))" ;;
  minor) NEXT="$MAJOR.$((MINOR + 1)).0" ;;
  major) NEXT="$((MAJOR + 1)).0.0" ;;
  *)
    CANDIDATE=$(printf '%s' "$TARGET" | sed 's/^[vV]//')
    if ! is_semver "$CANDIDATE"; then
      echo "错误: 无效参数 '$TARGET'，请使用 patch | minor | major 或 X.Y.Z。" >&2
      exit 1
    fi
    if [ "$FORCE" != "1" ] && ! semver_gt "$CANDIDATE" "$CURRENT"; then
      echo "错误: 新版本号 ($CANDIDATE) 必须大于当前版本号 ($CURRENT)。" >&2
      exit 1
    fi
    NEXT="$CANDIDATE"
    ;;
esac

printf '%s\n' "$NEXT" > "$VERSION_FILE"

if command -v node >/dev/null 2>&1; then
  node -e '
const fs = require("fs");
const [pkgFile, lockFile, next] = process.argv.slice(1);
if (fs.existsSync(pkgFile)) {
  const s = fs.readFileSync(pkgFile, "utf8");
  const u = s.replace(/("version"\s*:\s*")[^"]+(")/, `$1${next}$2`);
  fs.writeFileSync(pkgFile, u, "utf8");
}
if (fs.existsSync(lockFile)) {
  let s = fs.readFileSync(lockFile, "utf8");
  s = s.replace(/^(\s*\{\s*\r?\n\s*"name"\s*:\s*"[^"]+"\s*,\s*\r?\n\s*"version"\s*:\s*")[^"]+(")/, `$1${next}$2`);
  s = s.replace(/(""\s*:\s*\{\s*\r?\n\s*"name"\s*:\s*"[^"]+"\s*,\s*\r?\n\s*"version"\s*:\s*")[^"]+(")/, `$1${next}$2`);
  fs.writeFileSync(lockFile, s, "utf8");
}
' "$PKG_FILE" "$LOCK_FILE" "$NEXT"
else
  echo "提示: 未检测到 node，请手动同步 fronten2.0/package.json 中的 version 字段。" >&2
fi

echo "版本号已更新: v$CURRENT -> v$NEXT"
echo "下一步建议:"
echo "  git add VERSION fronten2.0/package.json fronten2.0/package-lock.json"
echo "  git commit -m \"chore(release): bump version to v$NEXT\""
