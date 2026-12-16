<#
.SYNOPSIS
启用仓库内置的 Git Hooks（合并/推送 main 时强制校验版本号递增）。
#>
$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent $PSScriptRoot
Push-Location $repoRoot
try {
  git config core.hooksPath .githooks
  Write-Host "已启用本地 Git Hooks (core.hooksPath = .githooks)" -ForegroundColor Green
  Write-Host "现在向 main 合并或推送 main 时，会自动检查根目录 VERSION 是否按语义化版本号递增。"
} finally {
  Pop-Location
}
