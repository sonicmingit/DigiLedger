$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot
$packageJsonPath = Join-Path $projectRoot "package.json"
$package = Get-Content -Raw -Encoding UTF8 -LiteralPath $packageJsonPath | ConvertFrom-Json
$parts = $package.version -split "\."
if ($package.version -notmatch '^\d+\.\d+\.\d+$') {
  throw "package.json version must use major.minor.patch format."
}

$nextPatch = [int]$parts[2] + 1
$nextVersion = "$($parts[0]).$($parts[1]).$nextPatch"
$builder = Join-Path $PSScriptRoot "build-apk.ps1"
& powershell -ExecutionPolicy Bypass -File $builder -Version $nextVersion -Notes "移动端图片代理与导航修复"
if ($LASTEXITCODE -ne 0) {
  exit $LASTEXITCODE
}
