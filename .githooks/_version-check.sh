#!/usr/bin/env sh
# 公共版本校验函数，供 pre-merge-commit 与 pre-push 钩子复用。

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

read_git_version() {
  # 参数为 git cat-file / show 的对象表达式，如 HEAD:VERSION 或 :VERSION
  git show "$1" 2>/dev/null | tr -d '\r\n ' || true
}

read_git_pkg_version() {
  git show "$1" 2>/dev/null \
    | sed -n 's/^[[:space:]]*"version"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p' \
    | head -n 1 \
    | tr -d '\r\n ' || true
}

print_bump_hint() {
  echo "" >&2
  echo "请先更新版本号后再合并/推送 main：" >&2
  echo "  Windows: .\\scripts\\bump-version.ps1 patch   (或 minor / major)" >&2
  echo "  Linux/Mac: ./scripts/bump-version.sh patch   (或 minor / major)" >&2
  echo "  然后执行: git add VERSION fronten2.0/package.json fronten2.0/package-lock.json" >&2
}

check_version_bump() {
  old_ver="$1"
  new_ver="$2"
  pkg_ver="$3"
  context_label="$4"

  if [ -z "$new_ver" ]; then
    echo "[版本校验失败 - $context_label] 根目录 VERSION 文件不存在或为空。" >&2
    print_bump_hint
    return 1
  fi

  if ! is_semver "$new_ver"; then
    echo "[版本校验失败 - $context_label] VERSION 内容 '$new_ver' 不是合法的语义化版本号 (X.Y.Z)。" >&2
    print_bump_hint
    return 1
  fi

  if [ -n "$old_ver" ] && is_semver "$old_ver"; then
    if ! semver_gt "$new_ver" "$old_ver"; then
      echo "[版本校验失败 - $context_label] 合并/推送 main 必须递增版本号：当前 main 为 v$old_ver，待提交为 v$new_ver。" >&2
      print_bump_hint
      return 1
    fi
  fi

  if [ -n "$pkg_ver" ] && [ "$pkg_ver" != "$new_ver" ]; then
    echo "[版本校验失败 - $context_label] fronten2.0/package.json 版本 (v$pkg_ver) 与根目录 VERSION (v$new_ver) 不一致。" >&2
    print_bump_hint
    return 1
  fi

  return 0
}
