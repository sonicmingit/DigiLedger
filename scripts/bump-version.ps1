<#
.SYNOPSIS
递增并同步 DigiLedger 版本号（根 VERSION + fronten2.0/package.json + package-lock.json）。

.EXAMPLE
.\scripts\bump-version.ps1 patch
.\scripts\bump-version.ps1 minor
.\scripts\bump-version.ps1 major
.\scripts\bump-version.ps1 2.1.0
#>
[CmdletBinding()]
param(
  [Parameter(Mandatory = $true, Position = 0)]
  [string]$Target,

  [switch]$Force
)

$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent $PSScriptRoot
$versionFile = Join-Path $repoRoot 'VERSION'
$pkgFile = Join-Path $repoRoot 'fronten2.0\package.json'
$lockFile = Join-Path $repoRoot 'fronten2.0\package-lock.json'

function Test-SemVer([string]$Value) {
  return $Value -match '^(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)$'
}

function Compare-SemVer([string]$A, [string]$B) {
  $pa = $A.Split('.') | ForEach-Object { [int]$_ }
  $pb = $B.Split('.') | ForEach-Object { [int]$_ }
  for ($i = 0; $i -lt 3; $i++) {
    if ($pa[$i] -gt $pb[$i]) { return 1 }
    if ($pa[$i] -lt $pb[$i]) { return -1 }
  }
  return 0
}

function Write-Utf8NoBom([string]$Path, [string]$Content) {
  $encoding = [System.Text.UTF8Encoding]::new($false)
  [System.IO.File]::WriteAllText($Path, $Content, $encoding)
}

if (-not (Test-Path -LiteralPath $versionFile)) {
  throw "未找到版本文件: $versionFile"
}

$current = (Get-Content -Raw -Encoding UTF8 -LiteralPath $versionFile).Trim()
if (-not (Test-SemVer $current)) {
  throw "当前 VERSION 文件内容不是合法的语义化版本号 (X.Y.Z): '$current'"
}

$parts = $current.Split('.') | ForEach-Object { [int]$_ }
switch ($Target.Trim().ToLowerInvariant()) {
  'patch' { $next = "$($parts[0]).$($parts[1]).$($parts[2] + 1)" }
  'minor' { $next = "$($parts[0]).$($parts[1] + 1).0" }
  'major' { $next = "$($parts[0] + 1).0.0" }
  default {
    $candidate = $Target.Trim().TrimStart('v', 'V')
    if (-not (Test-SemVer $candidate)) {
      throw "无效参数 '$Target'。请使用 patch | minor | major，或指定 X.Y.Z 格式的版本号。"
    }
    if (-not $Force -and (Compare-SemVer $candidate $current) -le 0) {
      throw "新版本号 ($candidate) 必须大于当前版本号 ($current)。如确需覆盖请追加 -Force。"
    }
    $next = $candidate
  }
}

# 1. 更新根目录 VERSION
Write-Utf8NoBom -Path $versionFile -Content "$next`n"

# 2. 更新 fronten2.0/package.json
if (Test-Path -LiteralPath $pkgFile) {
  $pkgContent = Get-Content -Raw -Encoding UTF8 -LiteralPath $pkgFile
  $pkgRegex = [regex]::new('("version"\s*:\s*")[^"]+(")')
  if (-not $pkgRegex.IsMatch($pkgContent)) {
    throw "无法在 $pkgFile 中定位 version 字段"
  }
  $pkgUpdated = $pkgRegex.Replace($pkgContent, "`${1}$next`${2}", 1)
  Write-Utf8NoBom -Path $pkgFile -Content $pkgUpdated
}

# 3. 更新 fronten2.0/package-lock.json（顶层与 packages[""] 两处）
if (Test-Path -LiteralPath $lockFile) {
  $lockContent = Get-Content -Raw -Encoding UTF8 -LiteralPath $lockFile
  $topRegex = [regex]::new('(\A\s*\{\s*\r?\n\s*"name"\s*:\s*"[^"]+"\s*,\s*\r?\n\s*"version"\s*:\s*")[^"]+(")')
  if ($topRegex.IsMatch($lockContent)) {
    $lockContent = $topRegex.Replace($lockContent, "`${1}$next`${2}", 1)
  }
  $rootPkgRegex = [regex]::new('(""\s*:\s*\{\s*\r?\n\s*"name"\s*:\s*"[^"]+"\s*,\s*\r?\n\s*"version"\s*:\s*")[^"]+(")')
  if ($rootPkgRegex.IsMatch($lockContent)) {
    $lockContent = $rootPkgRegex.Replace($lockContent, "`${1}$next`${2}", 1)
  }
  Write-Utf8NoBom -Path $lockFile -Content $lockContent
}

Write-Host "版本号已更新: v$current -> v$next" -ForegroundColor Green
Write-Host "已同步文件:"
Write-Host "  - VERSION"
Write-Host "  - fronten2.0/package.json"
if (Test-Path -LiteralPath $lockFile) {
  Write-Host "  - fronten2.0/package-lock.json"
}
Write-Host ""
Write-Host "下一步建议:"
Write-Host "  git add VERSION fronten2.0/package.json fronten2.0/package-lock.json"
Write-Host "  git commit -m `"chore(release): bump version to v$next`""
